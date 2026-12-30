package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads which creatures and objects stand where. Those of a holiday are kept apart, by event.
 *
 * <p>Changes when: a place on the map needs another column.
 * <p>Works with: {@link ObjectMgrLoad} (calls it), {@link ObjectMgr} (keeps what it reads), {@link Spawn} (one place),
 * {@link SpawnGroups} (places that belong together), {@link SpawnEntryResolver} (places where one of several kinds
 * comes).
 */
final class SpawnLoader {
    private static final Logger log = LoggerFactory.getLogger(SpawnLoader.class);
    private final ObjectMgr m;

    private SpawnLoader(ObjectMgr m) {
        this.m = m;
    }

    /** Same order and failure handling as ObjectMgr.load. */
    static void load(ObjectMgr m, Connection c) {
        SpawnLoader l = new SpawnLoader(m);
        try {
            l.loadSpawns(c);
        } catch (Exception e) {
            log.warn("creature spawn load failed: {}", e.getMessage());
        }
        try {
            l.loadGoSpawns(c);
        } catch (Exception e) {
            log.warn("gameobject spawn load failed: {}", e.getMessage());
        }
        try {
            l.loadEventCreatures(c);
        } catch (Exception e) {
            log.debug("game_event_creature load skipped: {}", e.getMessage());
        }
        l.resolveRandomEntries(c);
        m.spawnGroups.links.load(c);
        try {
            l.loadEventGameObjects(c);
        } catch (Exception e) {
            log.debug("game_event_gameobject load skipped: {}", e.getMessage());
        }
    }
    /** Creature spawn SELECTs, first match wins. Event rows stay out via the join. */
    static java.util.List<String> creatureSpawnQueries() {
        String cols = "c.guid, c.id, c.map, c.position_x, c.position_y, c.position_z, c.orientation";
        String motionCols = cols + ", c.spawndist, c.MovementType";
        String respawnCols = motionCols + ", c.spawntimesecsmin, c.spawntimesecsmax";
        String maskCols = respawnCols + ", c.spawnMask";
        String join = " FROM creature c LEFT OUTER JOIN game_event_creature gec ON c.guid = gec.guid AND gec.`event` > 0";
        return java.util.List.of(
                "SELECT " + maskCols + join + " WHERE gec.guid IS NULL",
                "SELECT " + respawnCols + join + " WHERE gec.guid IS NULL",
                "SELECT " + motionCols + join + " WHERE gec.guid IS NULL",
                "SELECT " + cols + join + " WHERE gec.guid IS NULL",
                "SELECT guid, id, map, position_x, position_y, position_z, orientation FROM creature");
    }

    /** Gameobject spawn SELECTs, first match wins. Event rows stay out via the join. */
    static java.util.List<String> gameObjectSpawnQueries() {
        String cols = "g.guid, g.id, g.map, g.position_x, g.position_y, g.position_z, g.orientation";
        String rot = cols + ", g.rotation0, g.rotation1, g.rotation2, g.rotation3";
        String join = " FROM gameobject g LEFT OUTER JOIN game_event_gameobject geg ON g.guid = geg.guid AND geg.`event` > 0";
        return java.util.List.of(
                "SELECT " + rot + ", g.spawnMask" + join + " WHERE geg.guid IS NULL",
                "SELECT " + rot + join + " WHERE geg.guid IS NULL",
                "SELECT " + cols + join + " WHERE geg.guid IS NULL",
                "SELECT guid, id, map, position_x, position_y, position_z, orientation, "
                        + "rotation0, rotation1, rotation2, rotation3 FROM gameobject",
                "SELECT guid, id, map, position_x, position_y, position_z, orientation FROM gameobject");
    }

    private void loadSpawns(Connection c) throws Exception {
        String[] sqls = creatureSpawnQueries().toArray(String[]::new);
        Exception last = null;
        for (String sql : sqls) {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                boolean motion = sql.contains("spawndist");
                boolean respawn = sql.contains("spawntimesecsmin");
                boolean masked = sql.contains("spawnMask");
                while (rs.next()) {
                    float spawnDist = motion ? rs.getFloat(8) : 0f;
                    int movementType = motion ? rs.getInt(9) : 0;
                    int respawnMin = respawn ? rs.getInt(10) : Spawn.DEFAULT_RESPAWN_SECS;
                    int respawnMax = respawn ? rs.getInt(11) : Spawn.DEFAULT_RESPAWN_SECS;
                    int guid = rs.getInt(1);
                    m.spawns.add(new Spawn(guid, rs.getInt(2), rs.getInt(3),
                            rs.getFloat(4), rs.getFloat(5), rs.getFloat(6), rs.getFloat(7),
                            spawnDist, movementType, respawnMin, respawnMax)
                            .withMask(masked ? rs.getInt(12) : Spawn.MASK_NORMAL));
                    m.dbCreatureGuids.add(guid);
                }
                log.info("loaded {} creature spawns", m.spawns.size());
                return;
            } catch (Exception e) {
                last = e;
            }
        }
        if (last != null) {
            throw last;
        }
    }

    /** creature rows with id = 0 get their entry from creature_spawn_entry / spawn_group_entry; unresolved rows drop. */
    private void resolveRandomEntries(Connection c) {
        resolveIdZero(c, "creature", SPAWN_GROUP_CREATURE, m.spawns, m.eventCreatures, m.creatures::containsKey,
                m.spawnGroups);
    }

    /** Same for gameobject rows (gameobject_spawn_entry); runs after the gameobject templates are loaded. */
    static void resolveGameObjectEntries(ObjectMgr m, Connection c) {
        resolveIdZero(c, "gameobject", SPAWN_GROUP_GAMEOBJECT, m.goSpawns, m.eventGameObjects, m.gameObjects::containsKey,
                m.spawnGroups);
    }

    static final int SPAWN_GROUP_CREATURE = SpawnGroups.TYPE_CREATURE;
    static final int SPAWN_GROUP_GAMEOBJECT = SpawnGroups.TYPE_GAMEOBJECT;

    private static void resolveIdZero(Connection c, String kind, int groupType, java.util.List<Spawn> base,
                                      java.util.Map<Integer, java.util.List<Spawn>> events,
                                      java.util.function.IntPredicate hasTemplate, SpawnGroups groups) {
        java.util.Map<Integer, java.util.List<Integer>> spawnEntries = new java.util.HashMap<>();
        java.util.Map<Integer, Integer> groupOf = new java.util.HashMap<>();
        java.util.Map<Integer, java.util.List<Integer>> groupEntries = new java.util.HashMap<>();
        readPairs(c, "SELECT guid, entry FROM " + kind + "_spawn_entry", (a, b) ->
                spawnEntries.computeIfAbsent(a, k -> new ArrayList<>()).add(b));
        // spawn_group_spawn guids are creature or gameobject guids by spawn_group.Type
        readPairs(c, "SELECT s.Guid, s.Id FROM spawn_group_spawn s INNER JOIN spawn_group g ON g.Id = s.Id "
                + "WHERE g.Type = " + groupType, groupOf::put);
        readPairs(c, "SELECT Id, Entry FROM spawn_group_entry", (a, b) ->
                groupEntries.computeIfAbsent(a, k -> new ArrayList<>()).add(b));
        loadGroups(c, groupType, base, groupOf, spawnEntries, hasTemplate, groups);
        int[] counts = new int[2];
        java.util.function.UnaryOperator<Spawn> fix = s -> {
            if (s.entry() != 0) {
                return s;
            }
            int e = SpawnEntryResolver.resolve(s.guid(), 0, spawnEntries, groupOf, groupEntries,
                    hasTemplate, CreatureDisplayPicker.RANDOM);
            if (e == 0) {
                counts[1]++;
                log.warn("{} guid {} has id 0 and no {}_spawn_entry / spawn_group_entry row, not spawned",
                        kind, s.guid(), kind);
                return null;
            }
            counts[0]++;
            Spawn r = s.withEntry(e);
            if (groupType == SPAWN_GROUP_CREATURE) {
                java.util.List<Integer> list = spawnEntries.get(s.guid());
                groups.addRandomCreature(r, list == null ? null : list.stream().filter(hasTemplate::test).toList());
            }
            return r;
        };
        java.util.List<Spawn> resolved = new ArrayList<>(base.size());
        for (Spawn s : base) {
            Spawn r = fix.apply(s);
            if (r != null) {
                resolved.add(r);
            }
        }
        base.clear();
        base.addAll(resolved);
        for (java.util.List<Spawn> list : events.values()) {
            list.replaceAll(s -> {
                Spawn r = fix.apply(s);
                return r == null ? s : r;
            });
            list.removeIf(s -> s.entry() == 0);
        }
        log.info("resolved {} {} spawns with id 0 ({} {}_spawn_entry guids, {} unresolved)",
                counts[0], kind, spawnEntries.size(), kind, counts[1]);
    }

    /** spawn_group rows of {@code type} with their members (raw row entry, before id-0 resolution) and entries. */
    private static void loadGroups(Connection c, int type, java.util.List<Spawn> base,
                                   java.util.Map<Integer, Integer> groupOf,
                                   java.util.Map<Integer, java.util.List<Integer>> spawnEntries,
                                   java.util.function.IntPredicate hasTemplate, SpawnGroups groups) {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM spawn_group WHERE Type = " + type);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                SpawnGroups.Group g = groups.add(rs.getInt("Id"), type, Math.max(0, rs.getInt("MaxCount")));
                g.condition = rs.getInt("WorldState");
                g.flags = rs.getInt("Flags");
            }
        } catch (Exception e) {
            log.debug("spawn_group skipped: {}", e.getMessage());
            return;
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT Id, Entry, MinCount, MaxCount, Chance FROM spawn_group_entry");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                SpawnGroups.Group g = groups.group(rs.getInt(1));
                if (g != null && g.type == type && hasTemplate.test(rs.getInt(2))) {
                    g.entries.add(new SpawnGroups.RandomEntry(rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5)));
                }
            }
        } catch (Exception e) {
            log.debug("spawn_group_entry counts skipped: {}", e.getMessage());
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT Id, FormationType, FormationSpread, PathId, MovementType FROM spawn_group_formation");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                SpawnGroups.Group g = groups.group(rs.getInt(1));
                if (g != null && g.type == type) {
                    g.formation = new SpawnGroups.Shape(rs.getInt(2), rs.getFloat(3), rs.getInt(4), rs.getInt(5));
                }
            }
        } catch (Exception e) {
            log.debug("spawn_group_formation skipped: {}", e.getMessage());
        }
        java.util.Map<Integer, Integer> slots = new java.util.HashMap<>();
        readPairs(c, "SELECT Guid, SlotId FROM spawn_group_spawn", slots::put);
        int members = 0;
        for (Spawn s : base) {
            Integer id = groupOf.get(s.guid());
            SpawnGroups.Group g = id == null ? null : groups.group(id);
            if (g != null && g.type == type) {
                java.util.List<Integer> own = spawnEntries.get(s.guid());
                groups.addMember(g, s.guid(), s.entry(),
                        own == null ? null : own.stream().filter(hasTemplate::test).toList());
                g.slots.put(s.guid(), slots.getOrDefault(s.guid(), 0));
                members++;
            }
        }
        groups.finish(type);
        log.info("loaded spawn groups type {}: {} members", type, members);
    }

    private static void readPairs(Connection c, String sql, java.util.function.BiConsumer<Integer, Integer> sink) {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                sink.accept(rs.getInt(1), rs.getInt(2));
            }
        } catch (Exception e) {
            log.debug("{} skipped: {}", sql, e.getMessage());
        }
    }

    private void loadGoSpawns(Connection c) throws Exception {
        String[] sqls = gameObjectSpawnQueries().toArray(String[]::new);
        Exception last = null;
        for (String sql : sqls) {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                boolean rotation = sql.contains("rotation0");
                boolean masked = sql.contains("spawnMask");
                while (rs.next()) {
                    float rot0 = 0f;
                    float rot1 = 0f;
                    float rot2 = 0f;
                    float rot3 = 1f;
                    if (rotation) {
                        rot0 = rs.getFloat(8);
                        rot1 = rs.getFloat(9);
                        rot2 = rs.getFloat(10);
                        rot3 = rs.getFloat(11);
                    }
                    m.goSpawns.add(new Spawn(rs.getInt(1), rs.getInt(2), rs.getInt(3),
                            rs.getFloat(4), rs.getFloat(5), rs.getFloat(6), rs.getFloat(7),
                            rot0, rot1, rot2, rot3).withMask(masked ? rs.getInt(12) : Spawn.MASK_NORMAL));
                }
                log.info("loaded {} gameobject spawns", m.goSpawns.size());
                return;
            } catch (Exception e) {
                last = e;
            }
        }
        if (last != null) {
            throw last;
        }
    }

    /** Rows of an event, and with a negative event those that are away as long as it runs. */
    private void loadEventCreatures(Connection c) throws Exception {
        String from = " FROM game_event_creature gec INNER JOIN creature c ON c.guid = gec.guid";
        String cols = "c.guid, c.id, c.map, c.position_x, c.position_y, c.position_z, c.orientation";
        firstThatWorks(c, List.of("SELECT " + cols + ", gec.`event`, c.spawndist, c.MovementType, c.spawntimesecsmin, "
                + "c.spawntimesecsmax, c.spawnMask" + from, "SELECT " + cols + ", gec.`event`" + from), rs -> {
            Spawn s = spawn(rs);
            if (rs.getMetaData().getColumnCount() > 8) {
                s = new Spawn(s.guid(), s.entry(), s.map(), s.x(), s.y(), s.z(), s.o(), rs.getFloat(9), rs.getInt(10),
                        rs.getInt(11), rs.getInt(12)).withMask(rs.getInt(13));
            }
            m.eventCreatures.computeIfAbsent(rs.getInt(8), k -> new ArrayList<>()).add(s);
        });
        log.info("loaded game_event_creature for {} events", m.eventCreatures.size());
    }

    private void loadEventGameObjects(Connection c) throws Exception {
        String from = " FROM game_event_gameobject geg INNER JOIN gameobject g ON g.guid = geg.guid";
        String cols = "g.guid, g.id, g.map, g.position_x, g.position_y, g.position_z, g.orientation";
        firstThatWorks(c, List.of("SELECT " + cols + ", geg.`event`, g.rotation0, g.rotation1, g.rotation2, g.rotation3, "
                + "g.spawnMask" + from, "SELECT " + cols + ", geg.`event`" + from), rs -> {
            Spawn s = spawn(rs);
            if (rs.getMetaData().getColumnCount() > 8) {
                s = new Spawn(s.guid(), s.entry(), s.map(), s.x(), s.y(), s.z(), s.o(), rs.getFloat(9), rs.getFloat(10),
                        rs.getFloat(11), rs.getFloat(12)).withMask(rs.getInt(13));
            }
            m.eventGameObjects.computeIfAbsent(rs.getInt(8), k -> new ArrayList<>()).add(s);
        });
        log.info("loaded game_event_gameobject for {} events", m.eventGameObjects.size());
    }

    private static Spawn spawn(ResultSet rs) throws SQLException {
        return new Spawn(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getFloat(4), rs.getFloat(5), rs.getFloat(6),
                rs.getFloat(7));
    }

    @FunctionalInterface
    private interface RowReader {
        void row(ResultSet rs) throws SQLException;
    }

    /** The first query that the tables allow. */
    private static void firstThatWorks(Connection c, List<String> queries, RowReader reader) throws SQLException {
        SQLException last = null;
        for (String sql : queries) {
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    reader.row(rs);
                }
                return;
            } catch (SQLException e) {
                last = e;
            }
        }
        throw last;
    }
}
