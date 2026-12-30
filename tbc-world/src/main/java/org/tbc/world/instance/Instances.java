package org.tbc.world.instance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.GraveyardManager;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.AuraEndings;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Which copy of a dungeon a player gets (MapManager::CreateInstance): the bound one of the group or the player,
 * else a new one. Binds live in memory and end with a reset, half an hour without anyone inside, or a restart.
 *
 * <p>Changes when: it changes which copy a player gets, or when it ends.
 * <p>Works with: {@link World} (makes the map of a copy), {@link Group} (the bond that members share),
 * {@link InstanceScript} (the script of a copy), {@link DeathHandler} (a ghost that comes back in stands up at the
 * entrance).
 */
public final class Instances {
    private static final Logger log = LoggerFactory.getLogger(Instances.class);
    /** Map.dbc InstanceType 1 and 2. */
    private static final Set<Integer> DUNGEONS = Set.of(33, 34, 36, 43, 47, 48, 70, 90, 109, 129, 189, 209, 229, 230,
            269, 289, 329, 349, 389, 429, 540, 542, 543, 545, 546, 547, 552, 553, 554, 555, 556, 557, 558, 560, 585);
    private static final Set<Integer> RAIDS = Set.of(249, 309, 409, 469, 509, 531, 532, 533, 534, 544, 548, 550, 564,
            565, 568, 580);
    private static final Map<Integer, BiFunction<World, GameMap, InstanceScript>> SCRIPTS =
            Map.of(DeadminesInstance.MAP, DeadminesInstance::new,
                    ShadowfangKeepInstance.MAP, ShadowfangKeepInstance::new,
                    ScarletMonasteryInstance.MAP, ScarletMonasteryInstance::new);
    private static final int BLACK_MORASS = 269;
    private static final int FIRST_OUTLAND_DUNGEON = 540;
    /** NORMAL_INSTANCE_RESET_TIME. */
    static final long EMPTY_RESET_MS = 30 * 60 * 1000L;
    /** Map.dbc m_corpseMapID, m_corpseX, m_corpseY. */
    private static final int DBC_CORPSE_MAP = 117;

    public record Reset(int mapId, boolean done) {}

    private record Slot(int mapId, int difficulty) {}

    private static final class Copy {
        final int id;
        final Slot slot;
        long emptySinceMs;

        Copy(int id, Slot slot) {
            this.id = id;
            this.slot = slot;
        }

        /** Raids and heroics wait for their own lockout. */
        boolean resettable() {
            return slot.difficulty == 0 && !RAIDS.contains(slot.mapId);
        }
    }

    private final World world;
    private final Map<Integer, Copy> copies = new HashMap<>();
    private final Map<Long, Map<Slot, Copy>> binds = new HashMap<>();
    private final Map<Integer, GraveyardManager.Loc> entrances = new HashMap<>();

    public Instances(World world) {
        this.world = world;
    }

    public boolean isDungeon(int mapId) {
        return DUNGEONS.contains(mapId) || RAIDS.contains(mapId);
    }

    public static boolean isRaid(int mapId) {
        return RAIDS.contains(mapId);
    }

    /** The copy that is waiting for this player, or 0 when the next visit makes a new one. */
    public int idFor(Player p, int mapId) {
        Copy c = bound(p, mapId);
        return c == null ? 0 : c.id;
    }

    /** @return the instance id of the map the player is about to be on; 0 outside dungeons */
    public int enter(Player p, int mapId) {
        if (!isDungeon(mapId)) {
            return 0;
        }
        Copy c = bound(p, mapId);
        if (c == null) {
            c = new Copy(world.maps.allocInstance(), slot(p, mapId));
            copies.put(c.id, c);
        }
        if (p.group != null) {
            p.group.bindMap = mapId;
            p.group.instanceId = c.id;
        } else {
            binds.computeIfAbsent(p.guid, k -> new HashMap<>()).put(c.slot, c);
        }
        c.emptySinceMs = 0;
        p.addNewInstanceId(c.id);
        GameMap map = world.map(mapId, c.id);
        if (!map.spawnsPlaced) {
            map.difficulty = c.slot.difficulty;
            world.ensureMapSpawns(mapId, c.id);
            var script = SCRIPTS.get(mapId);
            map.instance = script == null ? null : script.apply(world, map);
        }
        return c.id;
    }

    /** The client has loaded the map. */
    public void arrived(Player p) {
        world.spells.rules.endings.end(world.spells, p, AuraEndings.CHANGES_MAP);
        world.spells.rules.mounts.arrived(world.spells, p);
        if (!isDungeon(p.mapId)) {
            return;
        }
        if (p.session != null) {
            DeathHandler.reviveAtEntrance(p.session, world);
        }
        GameMap map = world.map(p.mapId, p.instanceId);
        if (map.instance != null) {
            map.instance.onPlayerEnter(p);
        }
    }

    /** Reset all dungeons: of the group for its leader, else of the player. A copy with someone inside stays. */
    public List<Reset> reset(Player p) {
        List<Copy> mine = new ArrayList<>();
        Group g = p.group;
        if (g == null) {
            mine.addAll(binds.getOrDefault(p.guid, Map.of()).values());
        } else if (g.leaderGuid == p.guid && copies.containsKey(g.instanceId)) {
            mine.add(copies.get(g.instanceId));
        }
        List<Reset> out = new ArrayList<>();
        for (Copy c : mine) {
            if (c.resettable()) {
                boolean empty = players(c) == 0;
                if (empty) {
                    drop(c);
                    copies.remove(c.id);
                }
                out.add(new Reset(c.slot.mapId, empty));
            }
        }
        return out;
    }

    public void tick() {
        for (Iterator<Copy> it = copies.values().iterator(); it.hasNext();) {
            Copy c = it.next();
            if (players(c) > 0) {
                c.emptySinceMs = 0;
            } else if (c.emptySinceMs == 0) {
                c.emptySinceMs = world.nowMs();
            } else if (c.resettable() && world.nowMs() - c.emptySinceMs >= EMPTY_RESET_MS) {
                drop(c);
                it.remove();
            }
        }
    }

    /** Where a ghost has to go for a corpse on this map, or null when the client's own answer is right. */
    public GraveyardManager.Loc entrance(int mapId) {
        GraveyardManager.Loc at = entrances.get(mapId);
        return at == null ? null : new GraveyardManager.Loc(0, at.map(), at.x(), at.y(),
                world.terrain.asHeight().at(at.map(), at.x(), at.y(), at.z()), 0f);
    }

    public void entrance(int mapId, GraveyardManager.Loc at) {
        entrances.put(mapId, at);
    }

    public void loadEntrances(Path dataDir) {
        Path file = dataDir == null ? null : dataDir.resolve("dbc").resolve("Map.dbc");
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        try {
            for (int[] row : DbcFile.load(file).records) {
                if (isDungeon(row[0]) && row[DBC_CORPSE_MAP] >= 0) {
                    entrance(row[0], new GraveyardManager.Loc(0, row[DBC_CORPSE_MAP],
                            Float.intBitsToFloat(row[DBC_CORPSE_MAP + 1]),
                            Float.intBitsToFloat(row[DBC_CORPSE_MAP + 2]), 0f, 0f));
                }
            }
            log.info("Map.dbc: {} dungeon entrances", entrances.size());
        } catch (Exception e) {
            log.warn("Map.dbc load failed: {}", e.getMessage());
        }
    }

    private static Slot slot(Player p, int mapId) {
        int chosen = p.group != null ? p.group.difficulty : p.difficulty;
        return new Slot(mapId, hasHeroic(mapId) ? chosen : 0);
    }

    /** Map.dbc: the five-man dungeons of the expansion. The others have one difficulty, whatever the player chose. */
    private static boolean hasHeroic(int mapId) {
        return DUNGEONS.contains(mapId) && (mapId == BLACK_MORASS || mapId >= FIRST_OUTLAND_DUNGEON);
    }

    private Copy bound(Player p, int mapId) {
        Slot slot = slot(p, mapId);
        Group g = p.group;
        if (g == null) {
            return binds.getOrDefault(p.guid, Map.of()).get(slot);
        }
        Copy shared = g.bindMap == mapId ? copies.get(g.instanceId) : null;
        return shared != null ? shared : binds.getOrDefault(g.leaderGuid, Map.of()).get(slot);
    }

    private int players(Copy c) {
        return world.map(c.slot.mapId, c.id).players.size();
    }

    private void drop(Copy c) {
        for (Map<Slot, Copy> of : binds.values()) {
            of.values().remove(c);
        }
        world.maps.dropMap(c.slot.mapId, c.id);
    }
}
