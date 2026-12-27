package org.tbc.e2e;

import org.tbc.common.DbPool;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Who joins when an enemy is pulled. Unit::TriggerAggroLinkingEvent: those of the same faction within CallForHelp of the enemy,
 * or within 5 yards, and those that belong to it by creature_linking or a spawn group. Read from the data and not from the
 * fight, because the check before a round does not play the spell with which most scripts begin.
 */
final class PullHelpers {
    /** CreatureFamilyAssistanceRadius. */
    private static final int RADIUS = 5;
    /** Between the middles of both, with their size and a step while they stand about. */
    private static final double SIZE = 3;
    /** creature_linking.flag: the slave joins its master, and the master its slave. */
    private static final int SLAVE_JOINS = 0x1;
    private static final int MASTER_JOINS = 0x2;
    /** CREATURE_GROUP_AGGRO_TOGETHER */
    private static final int TOGETHER = 0x1;

    private record Link(int master, int flags) {}

    private final World world;
    private final Map<Integer, Integer> callRadius = new HashMap<>();
    private final Map<Integer, Link> bySpawn = new HashMap<>();
    private final Map<Long, Link> byEntry = new HashMap<>();

    PullHelpers(World world, DbPool db) throws SQLException {
        this.world = world;
        try (Connection c = db.get(); Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT Entry, CallForHelp FROM creature_template WHERE CallForHelp > 0")) {
                while (rs.next()) {
                    callRadius.put(rs.getInt(1), rs.getInt(2));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT guid, master_guid, flag FROM creature_linking")) {
                while (rs.next()) {
                    bySpawn.put(rs.getInt(1), new Link(rs.getInt(2), rs.getInt(3)));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT entry, map, master_entry, flag FROM creature_linking_template")) {
                while (rs.next()) {
                    byEntry.put(key(rs.getInt(1), rs.getInt(2)), new Link(rs.getInt(3), rs.getInt(4)));
                }
            }
        }
    }

    /** The names of those that would join the fight of this enemy if it began now. */
    Set<String> of(GameMap map, int mapId, Creature enemy) {
        Set<String> names = new TreeSet<>();
        double radius = callRadius.getOrDefault(enemy.entry, RADIUS) + SIZE;
        for (Creature c : map.creatures.values()) {
            if (c != enemy && c.alive() && !c.inCombat && !c.playerControlledPet
                    && (c.extraFlags & Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT) == 0
                    && (belongs(c, enemy, mapId) || c.faction == enemy.faction && near(c, enemy, radius)
                    && world.surfaces().lineOfSight().clear(enemy, c))) {
                names.add(c.name);
            }
        }
        return names;
    }

    private static boolean near(Creature a, Creature b, double radius) {
        return Math.sqrt(Math.pow(a.x - b.x, 2) + Math.pow(a.y - b.y, 2) + Math.pow(a.z - b.z, 2)) <= radius;
    }

    private boolean belongs(Creature c, Creature enemy, int mapId) {
        SpawnGroups.Group group = enemy.spawnId == 0 ? null : world.objectMgr.spawnGroups.creatureGroup(enemy.spawnId);
        return group != null && (group.flags & TOGETHER) != 0 && group.guids.contains(c.spawnId)
                || linked(c, enemy, mapId, SLAVE_JOINS) || linked(enemy, c, mapId, MASTER_JOINS);
    }

    /** By entry only within sight: such a link does not say which of them. */
    private boolean linked(Creature slave, Creature master, int mapId, int flag) {
        Link own = bySpawn.get(slave.spawnId);
        Link kind = byEntry.get(key(slave.entry, mapId));
        return own != null && own.master() == master.spawnId && (own.flags() & flag) != 0
                || kind != null && kind.master() == master.entry && (kind.flags() & flag) != 0
                && near(slave, master, GameMap.VISIBILITY);
    }

    private static long key(int entry, int mapId) {
        return (long) mapId << 32 | entry;
    }
}
