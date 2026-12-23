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
import java.util.concurrent.ConcurrentHashMap;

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
    /** Creatures that were pets / player-controlled when added (PartyAreaAuraService, not a full scan). */
    private final Map<Long, Creature> controlledPets = new ConcurrentHashMap<>();

    /** Pet / player-controlled creatures on this map (a live view; check the flags when iterating). */
    public java.util.Collection<Creature> controlledPets() {
        return controlledPets.values();
    }
    public final DbScriptEngine dbScripts = new DbScriptEngine();
    public final org.tbc.world.dbscript.ScriptStage scriptStage = new org.tbc.world.dbscript.ScriptStage();
    /** WorldStateVariableManager: numbers that scripts set and conditions read. */
    public final Map<Integer, Integer> worldVariables = new ConcurrentHashMap<>();
    /** Spawn groups whose world state condition does not hold: their members stay away. */
    public final java.util.Set<Integer> closedSpawnGroups = ConcurrentHashMap.newKeySet();
    public final Map<Integer, org.tbc.world.dbscript.Formation> formations = new ConcurrentHashMap<>();
    public static final double VISIBILITY = 90.0;
    private static final float CELL = 100f;
    private final Map<Long, Map<Long, Creature>> cells = new ConcurrentHashMap<>();
    private final Map<Long, Map<Long, Player>> playerCells = new ConcurrentHashMap<>();
    private final Map<Long, Map<Long, GameObject>> goCells = new ConcurrentHashMap<>();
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
        playerCells.computeIfAbsent(cellKey(p.x, p.y), k -> new ConcurrentHashMap<>()).put(p.guid, p);
    }

    public void remove(Player p) {
        players.remove(p.guid);
        Map<Long, Player> cell = playerCells.get(cellKey(p.x, p.y));
        if (cell != null) {
            cell.remove(p.guid);
        }
    }

    public void add(Creature c) {
        creatures.put(c.guid, c);
        if (c.playerControlledPet || c.pet) {
            controlledPets.put(c.guid, c);
        }
        cells.computeIfAbsent(cellKey(c.x, c.y), k -> new ConcurrentHashMap<>()).put(c.guid, c);
        // Unit::SendMessageToSet for spline root/unroot when not player-controlled.
        c.messageToSet = (opcode, payload) -> {
            for (Player pl : nearbyPlayers(c, VISIBILITY)) {
                if (pl.session != null) {
                    pl.session.send(opcode, payload);
                }
            }
        };
    }

    public void add(GameObject go) {
        gameObjects.put(go.guid, go);
        goCells.computeIfAbsent(cellKey(go.x, go.y), k -> new ConcurrentHashMap<>()).put(go.guid, go);
    }

    public void remove(GameObject go) {
        gameObjects.remove(go.guid);
        Map<Long, GameObject> cell = goCells.get(cellKey(go.x, go.y));
        if (cell != null) {
            cell.remove(go.guid);
        }
    }

    public List<GameObject> nearbyGameObjects(Unit u, double range) {
        List<GameObject> out = new ArrayList<>();
        int span = cellSpan(range);
        int cx = (int) Math.floor(u.x / CELL);
        int cy = (int) Math.floor(u.y / CELL);
        for (int dx = -span; dx <= span; dx++) {
            for (int dy = -span; dy <= span; dy++) {
                Map<Long, GameObject> cell = goCells.get(cellKeyIndex(cx + dx, cy + dy));
                if (cell == null) {
                    continue;
                }
                for (GameObject go : cell.values()) {
                    if (u.distance2d(go) <= range) {
                        out.add(go);
                    }
                }
            }
        }
        return out;
    }

    public void reindex(Creature c, float oldX, float oldY) {
        if (c == null) {
            return;
        }
        long from = cellKey(oldX, oldY);
        long to = cellKey(c.x, c.y);
        if (from == to) {
            return;
        }
        Map<Long, Creature> oldCell = cells.get(from);
        if (oldCell != null) {
            oldCell.remove(c.guid);
        }
        cells.computeIfAbsent(to, k -> new ConcurrentHashMap<>()).put(c.guid, c);
    }

    public void reindex(Player p, float oldX, float oldY) {
        if (p == null) {
            return;
        }
        long from = cellKey(oldX, oldY);
        long to = cellKey(p.x, p.y);
        if (from == to) {
            return;
        }
        Map<Long, Player> oldCell = playerCells.get(from);
        if (oldCell != null) {
            oldCell.remove(p.guid);
        }
        playerCells.computeIfAbsent(to, k -> new ConcurrentHashMap<>()).put(p.guid, p);
    }

    public void remove(Creature c) {
        creatures.remove(c.guid);
        controlledPets.remove(c.guid);
        Map<Long, Creature> cell = cells.get(cellKey(c.x, c.y));
        if (cell != null) {
            cell.remove(c.guid);
        }
    }

    public List<Player> nearbyPlayers(Unit u, double range) {
        List<Player> out = new ArrayList<>();
        int span = cellSpan(range);
        int cx = (int) Math.floor(u.x / CELL);
        int cy = (int) Math.floor(u.y / CELL);
        for (int dx = -span; dx <= span; dx++) {
            for (int dy = -span; dy <= span; dy++) {
                Map<Long, Player> cell = playerCells.get(cellKeyIndex(cx + dx, cy + dy));
                if (cell == null) {
                    continue;
                }
                for (Player p : cell.values()) {
                    if (p.guid != u.guid && u.inSamePhase(p) && p.distance2d(u) <= range) {
                        out.add(p);
                    }
                }
            }
        }
        return out;
    }

    /**
     * CMaNGOS Map::VisitNearbyCellsOf: creatures in cells around online players.
     * Includes corpses so a due respawn runs when a player is in range.
     */
    public List<Creature> creaturesNearPlayers(double range) {
        if (players.isEmpty()) {
            return List.of();
        }
        Map<Long, Creature> out = new HashMap<>();
        int span = cellSpan(range);
        for (Player p : players.values()) {
            int cx = (int) Math.floor(p.x / CELL);
            int cy = (int) Math.floor(p.y / CELL);
            for (int dx = -span; dx <= span; dx++) {
                for (int dy = -span; dy <= span; dy++) {
                    Map<Long, Creature> cell = cells.get(cellKeyIndex(cx + dx, cy + dy));
                    if (cell == null) {
                        continue;
                    }
                    for (Creature c : cell.values()) {
                        if (p.inSamePhase(c) && p.distance2d(c) <= range) {
                            out.put(c.guid, c);
                        }
                    }
                }
            }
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
        int span = cellSpan(range);
        int cx = (int) Math.floor(u.x / CELL);
        int cy = (int) Math.floor(u.y / CELL);
        for (int dx = -span; dx <= span; dx++) {
            for (int dy = -span; dy <= span; dy++) {
                Map<Long, Creature> cell = cells.get(cellKeyIndex(cx + dx, cy + dy));
                if (cell == null) {
                    continue;
                }
                for (Creature c : cell.values()) {
                    if (u.inSamePhase(c) && c.distance2d(u) <= range) {
                        out.add(c);
                    }
                }
            }
        }
        return out;
    }

    public Collection<Player> players() {
        return players.values();
    }

    private static int cellSpan(double range) {
        return (int) Math.ceil(range / CELL) + 1;
    }

    static long cellKey(float x, float y) {
        return cellKeyIndex((int) Math.floor(x / CELL), (int) Math.floor(y / CELL));
    }

    private static long cellKeyIndex(int cx, int cy) {
        return ((long) cx << 32) | (cy & 0xFFFFFFFFL);
    }
}
