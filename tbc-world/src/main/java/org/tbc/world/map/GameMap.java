package org.tbc.world.map;

import org.tbc.world.ai.DbScriptEngine;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * One copy of a map: the continent, or one instance of a dungeon. Knows who and what is on it, and who is near whom.
 * It also keeps what scripts remember about this copy.
 *
 * <p>Changes when: the way presence or proximity on a map is tracked changes.
 * <p>Works with: {@link CellIndex} (finds neighbours by cell), {@code World} (creates one per map and instance),
 * {@link DbScriptEngine} (the scripts that run on this copy).
 */
public final class GameMap {
    public final int mapId;
    public final int instanceId;
    /** True after creature and gameobject rows for this instance have been copied in. */
    public boolean spawnsPlaced;
    /** 0 normal, 1 heroic; picks the spawn rows. Set before they are placed. */
    public int difficulty;
    /** Encounters and doors of a dungeon; null without a script. */
    public org.tbc.world.instance.InstanceScript instance;
    public final Map<Long, Player> players = new ConcurrentHashMap<>();
    public final Map<Long, Creature> creatures = new ConcurrentHashMap<>();
    public final Map<Long, GameObject> gameObjects = new ConcurrentHashMap<>();
    /** Objects that WorldTraps has not looked at yet, and the traps it found among the others. */
    public final Queue<GameObject> newObjects = new ConcurrentLinkedQueue<>();
    public final List<ArmedTrap> traps = new ArrayList<>();
    /** Creatures that were pets / player-controlled when added (PartyAreaAuraService, not a full scan). */
    private final Map<Long, Creature> controlledPets = new ConcurrentHashMap<>();
    private final Map<Long, Creature> activeCreatures = new ConcurrentHashMap<>();
    /** Who moved and is not at its spawn. Only the dead among them matter: see {@link #creaturesNearPlayers(double)}. */
    private final Map<Long, Creature> awayFromSpawn = new ConcurrentHashMap<>();

    /** Pet / player-controlled creatures on this map (a live view; check the flags when iterating). */
    public java.util.Collection<Creature> controlledPets() {
        return controlledPets.values();
    }
    public final DbScriptEngine dbScripts = new DbScriptEngine();
    public final org.tbc.world.dbscript.ScriptStage scriptStage = new org.tbc.world.dbscript.ScriptStage();
    public final org.tbc.world.escort.Escorts escorts = new org.tbc.world.escort.Escorts();
    /** WorldStateVariableManager: numbers that scripts set and conditions read. */
    public final Map<Integer, Integer> worldVariables = new ConcurrentHashMap<>();
    /** Spawn groups whose world state condition does not hold: their members stay away. */
    public final java.util.Set<Integer> closedSpawnGroups = ConcurrentHashMap.newKeySet();
    public final Map<Integer, org.tbc.world.dbscript.Formation> formations = new ConcurrentHashMap<>();
    public static final double VISIBILITY = 90.0;
    private static final double AT_SPAWN = 5.0;
    private final CellIndex<Creature> creatureCells = new CellIndex<>();
    private final CellIndex<Player> playerCells = new CellIndex<>();
    private final CellIndex<GameObject> goCells = new CellIndex<>();
    private long nearSnapshotAt = Long.MIN_VALUE;
    private double nearSnapshotRange = Double.NaN;
    private List<Creature> nearSnapshot;

    /** Any map but the continents. */
    public boolean dungeon() {
        return mapId != 0 && mapId != 1 && mapId != 530;
    }

    public GameMap(int mapId, int instanceId) {
        this.mapId = mapId;
        this.instanceId = instanceId;
    }

    public void add(Player p) {
        players.put(p.guid, p);
        playerCells.put(p);
    }

    public void remove(Player p) {
        players.remove(p.guid);
        playerCells.remove(p.guid);
    }

    public void add(Creature c) {
        creatures.put(c.guid, c);
        if (c.playerControlledPet || c.pet) {
            controlledPets.put(c.guid, c);
        }
        creatureCells.put(c);
        if (c.active) {
            activeCreatures.put(c.guid, c);
        }
        // Unit::SendMessageToSet for spline root/unroot when not player-controlled.
        c.messageToSet = (opcode, payload) -> {
            for (Player pl : nearbyPlayers(c, VISIBILITY)) {
                if (pl.session != null) {
                    pl.session.send(opcode, payload);
                }
            }
        };
    }

    /** Someone took control of {@code c}, or lost it. */
    public void controls(Creature c) {
        if (c.playerControlledPet) {
            controlledPets.put(c.guid, c);
        } else {
            controlledPets.remove(c.guid);
        }
    }

    public void add(GameObject go) {
        gameObjects.put(go.guid, go);
        newObjects.add(go);
        goCells.put(go);
    }

    public void remove(GameObject go) {
        gameObjects.remove(go.guid);
        goCells.remove(go.guid);
    }

    public List<GameObject> nearbyGameObjects(Unit u, double range) {
        List<GameObject> out = new ArrayList<>();
        goCells.around(u.x, u.y, range, go -> {
            if (u.distance2d(go) <= range) {
                out.add(go);
            }
        });
        return out;
    }

    /** After every move. The index knows the old cell itself, so the old position is only for the reader. */
    public void reindex(Creature c, float oldX, float oldY) {
        if (c == null) {
            return;
        }
        creatureCells.moved(c);
        if (c.pet || c.spawnDistance2d(c.x, c.y) <= AT_SPAWN || creatures.get(c.guid) != c) {
            awayFromSpawn.remove(c.guid);
        } else {
            awayFromSpawn.put(c.guid, c);
        }
    }

    public void reindex(Player p, float oldX, float oldY) {
        playerCells.moved(p);
    }

    public void remove(Creature c) {
        creatures.remove(c.guid);
        controlledPets.remove(c.guid);
        creatureCells.remove(c.guid);
        activeCreatures.remove(c.guid);
        awayFromSpawn.remove(c.guid);
    }

    public List<Player> nearbyPlayers(Unit u, double range) {
        List<Player> out = new ArrayList<>();
        playerCells.around(u.x, u.y, range, p -> {
            if (p.guid != u.guid && u.inSamePhase(p) && p.distance2d(u) <= range) {
                out.add(p);
            }
        });
        return out;
    }

    /**
     * CMaNGOS Map::VisitNearbyCellsOf: creatures in cells around online players.
     * Includes corpses so a due respawn runs when a player is in range,
     * and on a map with players the active creatures at any distance.
     * So are the dead that fell away from their spawn and are due to respawn: nobody may come near the corpse again, and
     * a player at the spawn waits for them (D-123). CMaNGOS brings them home when it unloads the grid
     * (ObjectGridRespawnMover).
     */
    public List<Creature> creaturesNearPlayers(double range) {
        if (players.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, Creature> out = new HashMap<>(activeCreatures);
        for (Creature c : awayFromSpawn.values()) {
            if (!c.alive() && c.respawnAtMs > 0) {
                out.put(c.guid, c);
            }
        }
        for (Player p : players.values()) {
            creatureCells.around(p.x, p.y, range, c -> {
                if (p.inSamePhase(c) && p.distance2d(c) <= range) {
                    out.put(c.guid, c);
                }
            });
        }
        return new ArrayList<>(out.values());
    }

    /** Same timestamp reuses the list so one world tick does not rebuild it. */
    public List<Creature> creaturesNearPlayers(double range, long nowMs) {
        if (nearSnapshot != null && nearSnapshotAt == nowMs && nearSnapshotRange == range) {
            return nearSnapshot;
        }
        nearSnapshot = creaturesNearPlayers(range);
        nearSnapshotAt = nowMs;
        nearSnapshotRange = range;
        return nearSnapshot;
    }

    /** Drop the tick snapshot so the next call rebuilds. World.tick calls this once per tick. */
    public void invalidateCreaturesNearPlayers() {
        nearSnapshot = null;
    }

    public List<Creature> nearbyCreatures(Unit u, double range) {
        List<Creature> out = creaturesNear(u, range);
        out.removeIf(c -> !c.alive());
        return out;
    }

    /** Includes corpses. Area loot cannot use {@link #nearbyCreatures}, which skips the dead. */
    public List<Creature> creaturesNear(Unit u, double range) {
        List<Creature> out = new ArrayList<>();
        creatureCells.around(u.x, u.y, range, c -> {
            if (u.inSamePhase(c) && c.distance2d(u) <= range) {
                out.add(c);
            }
        });
        return out;
    }

    public Collection<Player> players() {
        return players.values();
    }
}
