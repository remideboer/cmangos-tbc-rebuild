package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** creature / gameobject spawns and event spawns loaded outside ObjectMgr (refactoring plan cycle 4.2). */
class SpawnLoaderTest {
    @Test
    void spawnQueriesShouldCoverAllMapsWithoutLimit() {
        for (String sql : SpawnLoader.creatureSpawnQueries()) {
            assertFalse(sql.contains("map IN (0, 1)"), sql);
            assertFalse(sql.toUpperCase().contains("LIMIT"), sql);
        }
        for (String sql : SpawnLoader.gameObjectSpawnQueries()) {
            assertFalse(sql.toUpperCase().contains("LIMIT"), sql);
        }
    }

    @Test
    void loadWhenPlainTablesShouldFallBackAndKeepEventRowsOutOfTheWorldList() throws Exception {
        String url = "jdbc:h2:mem:spawn_loader_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "spawn-loader-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE creature (guid INT, id INT, map INT, position_x FLOAT, position_y FLOAT, "
                        + "position_z FLOAT, orientation FLOAT)");
                st.execute("INSERT INTO creature VALUES (11, 6, 0, -8900, -100, 80, 0)");
                st.execute("INSERT INTO creature VALUES (12, 15274, 530, 10349.6, -6357.29, 33.4, 0)");
                st.execute("CREATE TABLE game_event_creature (guid INT, event INT)");
                st.execute("INSERT INTO game_event_creature VALUES (12, 1)");
                st.execute("CREATE TABLE gameobject (guid INT, id INT, map INT, position_x FLOAT, position_y FLOAT, "
                        + "position_z FLOAT, orientation FLOAT)");
                st.execute("INSERT INTO gameobject VALUES (21, 181582, 530, 10350, -6358, 33.4, 0)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                SpawnLoader.load(m, c);
            }
            assertEquals(1, m.spawns.size(), "event-bound creature row is excluded from the base spawn list");
            assertEquals(6, m.spawns.get(0).entry());
            assertEquals(Spawn.DEFAULT_RESPAWN_SECS, m.spawns.get(0).respawnMinSecs());
            assertTrue(m.dbCreature(11));
            assertFalse(m.dbCreature(12));
            assertEquals(1, m.goSpawns.size());
            assertEquals(181582, m.goSpawns.get(0).entry());
            assertEquals(15274, m.eventCreatures.get(1).get(0).entry());
            assertTrue(m.eventGameObjects.isEmpty());
        }
    }

    @Test
    void loadWhenIdZeroShouldTakeTheEntryFromCreatureSpawnEntryAndDropUnresolvedRows() throws Exception {
        String url = "jdbc:h2:mem:spawn_loader_entry_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "spawn-loader-entry-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE creature (guid INT, id INT, map INT, position_x FLOAT, position_y FLOAT, "
                        + "position_z FLOAT, orientation FLOAT)");
                st.execute("INSERT INTO creature VALUES (31, 0, 0, -9000, -300, 70, 0)");
                st.execute("INSERT INTO creature VALUES (32, 0, 0, -9001, -301, 70, 0)");
                st.execute("CREATE TABLE creature_spawn_entry (guid INT, entry INT)");
                st.execute("INSERT INTO creature_spawn_entry VALUES (31, 97)");
            }
            ObjectMgr m = new ObjectMgr();
            m.creatures.put(97, new CreatureTemplate(97, "Riverpaw Runt", 10791, 38, 100, 2, 0, "", "", 0));
            try (Connection c = worldDb.get()) {
                SpawnLoader.load(m, c);
            }
            assertEquals(1, m.spawns.size(), "id 0 without a spawn entry is not spawned");
            assertEquals(31, m.spawns.get(0).guid());
            assertEquals(97, m.spawns.get(0).entry());
        }
    }

    @Test
    void resolveWhenGameObjectIdZeroShouldUseSpawnEntryOrItsOwnSpawnGroupType() throws Exception {
        String url = "jdbc:h2:mem:spawn_loader_go_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "spawn-loader-go-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE creature (guid INT, id INT, map INT, position_x FLOAT, position_y FLOAT, "
                        + "position_z FLOAT, orientation FLOAT)");
                st.execute("INSERT INTO creature VALUES (41, 0, 0, 1, 2, 3, 0)");
                st.execute("CREATE TABLE gameobject (guid INT, id INT, map INT, position_x FLOAT, position_y FLOAT, "
                        + "position_z FLOAT, orientation FLOAT)");
                st.execute("INSERT INTO gameobject VALUES (41, 0, 0, 1, 2, 3, 0)");
                st.execute("INSERT INTO gameobject VALUES (42, 0, 0, 4, 5, 6, 0)");
                st.execute("INSERT INTO gameobject VALUES (43, 0, 0, 7, 8, 9, 0)");
                st.execute("CREATE TABLE gameobject_spawn_entry (guid INT, entry INT)");
                st.execute("INSERT INTO gameobject_spawn_entry VALUES (42, 1731)");
                st.execute("CREATE TABLE spawn_group (Id INT, Type INT, MaxCount INT, WorldState INT, Flags INT)");
                st.execute("INSERT INTO spawn_group VALUES (7, 1, 1, 0, 0)");
                st.execute("INSERT INTO spawn_group VALUES (8, 0, 0, 20101, 8)");
                st.execute("CREATE TABLE spawn_group_spawn (Id INT, Guid INT)");
                st.execute("INSERT INTO spawn_group_spawn VALUES (7, 41)");
                st.execute("INSERT INTO spawn_group_spawn VALUES (8, 41)");
                st.execute("CREATE TABLE spawn_group_entry (Id INT, Entry INT, MinCount INT, MaxCount INT, Chance INT)");
                st.execute("INSERT INTO spawn_group_entry VALUES (7, 1732, 0, 0, 0)");
                st.execute("INSERT INTO spawn_group_entry VALUES (8, 97, 0, 0, 0)");
            }
            ObjectMgr m = new ObjectMgr();
            m.creatures.put(97, new CreatureTemplate(97, "Riverpaw Runt", 10791, 38, 100, 2, 0, "", "", 0));
            m.gameObjects.put(1731, new GameObjectTemplate(1731, 3, 310, "Copper Vein", "", "", "", new int[24], 1f));
            m.gameObjects.put(1732, new GameObjectTemplate(1732, 3, 315, "Tin Vein", "", "", "", new int[24], 1f));
            try (Connection c = worldDb.get()) {
                SpawnLoader.load(m, c);
                SpawnLoader.resolveGameObjectEntries(m, c);
            }
            assertEquals(97, m.spawns.get(0).entry(), "creature guid 41 uses the creature group, not the GO group");
            assertEquals(2, m.goSpawns.size(), "GO 43 without a source is not spawned");
            assertEquals(1732, m.goSpawns.get(0).entry(), "GO guid 41 uses the gameobject group");
            assertEquals(1731, m.goSpawns.get(1).entry());
            SpawnGroups.Group goGroup = m.spawnGroups.gameObjectGroup(41);
            assertEquals(7, goGroup.id);
            assertEquals(1, goGroup.maxCount());
            assertEquals(List.of(41), goGroup.guids);
            assertEquals(8, m.spawnGroups.creatureGroup(41).id);
            assertEquals(20101, m.spawnGroups.creatureGroup(41).condition);
            assertEquals(8, m.spawnGroups.creatureGroup(41).flags);
            assertEquals(1, m.spawnGroups.creatureGroup(41).maxCount(), "MaxCount 0, one equal entry → members");
        }
    }

    @Test
    void loadWhenRotationColumnsExistShouldKeepTheQuaternion() throws Exception {
        String url = "jdbc:h2:mem:spawn_loader_rot_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "spawn-loader-rot-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE gameobject (guid INT, id INT, map INT, position_x FLOAT, position_y FLOAT, "
                        + "position_z FLOAT, orientation FLOAT, rotation0 FLOAT, rotation1 FLOAT, rotation2 FLOAT, "
                        + "rotation3 FLOAT)");
                st.execute("INSERT INTO gameobject VALUES (21, 1618, 0, 1, 2, 3, 0, 0, 0, 0.5, 0.866)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                SpawnLoader.load(m, c);
            }
            Spawn row = m.goSpawns.get(0);
            assertEquals(0.5f, row.rot2(), 0.001f);
            assertEquals(0.866f, row.rot3(), 0.001f);
        }
    }

    @Test
    void loadWhenNoSpawnTablesShouldLeaveListsEmpty() throws Exception {
        String url = "jdbc:h2:mem:spawn_loader_empty_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "spawn-loader-empty-test")) {
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                SpawnLoader.load(m, c);
            }
            assertTrue(m.spawns.isEmpty());
            assertTrue(m.goSpawns.isEmpty());
            assertTrue(m.eventCreatures.isEmpty());
        }
    }
}
