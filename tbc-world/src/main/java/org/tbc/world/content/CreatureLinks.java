package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * creature_linking and creature_linking_template (CMaNGOS CreatureLinkingMgr): what a creature does when its master
 * starts a fight, goes home, dies or comes back. A row for the spawn wins from a row for its entry.
 *
 * <p>Changes when: the tables get another kind of tie between creatures.
 * <p>Works with: {@link SpawnGroups} (holds it), {@code Allies} (carries out what a tie says).
 */
public final class CreatureLinks {
    public static final int AGGRO_WITH_MASTER = 0x0001;
    public static final int MASTER_AGGRO_TOO = 0x0002;
    public static final int RESPAWN_ON_EVADE = 0x0004;
    public static final int MASTER_RESPAWN_ON_EVADE = 0x0008;
    public static final int DESPAWN_ON_DEATH = 0x0010;
    public static final int DIE_ON_DEATH = 0x0020;
    public static final int RESPAWN_ON_DEATH = 0x0040;
    public static final int RESPAWN_ON_RESPAWN = 0x0080;
    public static final int DESPAWN_ON_RESPAWN = 0x0100;
    public static final int FOLLOWS = 0x0200;
    public static final int ONLY_WITH_LIVING_MASTER = 0x0400;
    public static final int ONLY_WITH_DEAD_MASTER = 0x0800;
    public static final int DESPAWN_ON_EVADE = 0x1000;
    public static final int DESPAWN_ON_DESPAWN = 0x2000;
    public static final int EVADE_ON_EVADE = 0x4000;

    private static final Logger log = LoggerFactory.getLogger(CreatureLinks.class);

    /** {@code master} is a spawn, or an entry when {@code byEntry}; {@code range} in yards between the spawns, 0 = any. */
    public record Link(int master, int flags, int range, boolean byEntry) {
        public boolean has(int flag) {
            return (flags & flag) != 0;
        }

        /** Whether {@code c}, standing on the same map as the linked creature {@code slave}, is its master. */
        public boolean leads(Creature c, Creature slave) {
            if (!byEntry) {
                return c.spawnId == master;
            }
            return c.entry == master && c != slave && (range == 0
                    || Math.hypot(c.spawnX - slave.spawnX, c.spawnY - slave.spawnY) < range);
        }
    }

    private record EntryOnMap(int entry, int map) {
    }

    private final Map<Integer, Link> bySpawn = new HashMap<>();
    private final Map<EntryOnMap, Link> byEntry = new HashMap<>();
    private final Set<Integer> masterSpawns = new HashSet<>();
    private final Set<EntryOnMap> masterEntries = new HashSet<>();
    private final Map<Integer, Float> callRange = new HashMap<>();

    public void linkSpawn(int spawn, int master, int flags) {
        bySpawn.put(spawn, new Link(master, flags, 0, false));
        masterSpawns.add(master);
    }

    public void linkEntry(int entry, int map, int master, int flags, int range) {
        byEntry.put(new EntryOnMap(entry, map), new Link(master, flags, range, true));
        masterEntries.add(new EntryOnMap(master, map));
    }

    /** creature_template.CallForHelp: how many yards away its friends hear it when it is attacked. */
    public void callRange(int entry, float yards) {
        callRange.put(entry, yards);
    }

    public float heardWithin(int entry, float otherwise) {
        return callRange.getOrDefault(entry, otherwise);
    }

    /** What {@code c} is told to do by its master; null when it has none. */
    public Link of(Creature c) {
        Link own = c.spawnId == 0 ? null : bySpawn.get(c.spawnId);
        return own != null ? own : byEntry.get(new EntryOnMap(c.entry, c.mapId));
    }

    public boolean isMaster(Creature c) {
        return masterSpawns.contains(c.spawnId) || masterEntries.contains(new EntryOnMap(c.entry, c.mapId));
    }

    void load(Connection c) {
        read(c, "SELECT guid, master_guid, flag FROM creature_linking",
                rs -> linkSpawn(rs.getInt(1), rs.getInt(2), rs.getInt(3)));
        read(c, "SELECT entry, map, master_entry, flag, search_range FROM creature_linking_template",
                rs -> linkEntry(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5)));
        read(c, "SELECT Entry, CallForHelp FROM creature_template WHERE CallForHelp > 0",
                rs -> callRange(rs.getInt(1), rs.getFloat(2)));
        log.info("loaded {} linked spawns and {} linked entries", bySpawn.size(), byEntry.size());
    }

    @FunctionalInterface
    private interface Row {
        void take(ResultSet rs) throws java.sql.SQLException;
    }

    private static void read(Connection c, String sql, Row row) {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                row.take(rs);
            }
        } catch (java.sql.SQLException e) {
            log.debug("skipped: {}", e.getMessage());
        }
    }

    /** The spawns and entries whose master must be dead or alive for them to be there at all. */
    public List<Creature> bound(java.util.Collection<Creature> creatures) {
        return creatures.stream().filter(c -> {
            Link link = of(c);
            return link != null && link.has(ONLY_WITH_LIVING_MASTER | ONLY_WITH_DEAD_MASTER);
        }).toList();
    }
}
