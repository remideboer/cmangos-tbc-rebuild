package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.content.LootRow;
import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.Loot;
import org.tbc.world.gamedata.LootReader;
import org.tbc.world.gamedata.LootSource;
import org.tbc.world.gamedata.WorldDbPool;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1268 to 1271: the loot in tables of our own is the loot of the world database. */
class ContentBuilderTest {
    private final String worldUrl = h2("cworld");

    static String h2(String name) {
        return "jdbc:h2:mem:" + name + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    }

    DbPool content() throws Exception {
        return new DbPool(h2("content"), "sa", "", "content");
    }

    private WorldDbPool world() {
        return new WorldDbPool(worldUrl, "sa", "", "cworld");
    }

    private void run(String... sql) throws SQLException {
        try (DbPool db = new DbPool(worldUrl, "sa", "", "fill"); Connection c = db.get(); Statement st = c.createStatement()) {
            for (String s : sql) {
                st.execute(s);
            }
        }
    }

    private void cmangosTables() throws SQLException {
        for (String t : List.of("creature", "gameobject", "skinning", "item", "disenchant", "prospecting", "pickpocketing",
                "fishing", "mail", "reference")) {
            run("CREATE TABLE " + t + "_loot_template (entry INT, item INT, ChanceOrQuestChance FLOAT, groupid INT, "
                    + "mincountOrRef INT, maxcount INT, condition_id INT)");
        }
        run("INSERT INTO creature_loot_template VALUES (6, 117, -80, 0, 1, 1, 0), (6, 24001, 5.35, 0, -24001, 2, 0), "
                        + "(6, 2589, 0.1, 3, 2, 4, 237), (7, 118, 100, 0, 1, 1, 0)",
                "INSERT INTO reference_loot_template VALUES (24001, 765, 0, 1, 1, 1, 0), (24001, 766, 0, 1, 1, 1, 0)",
                "INSERT INTO mail_loot_template VALUES (98, 11422, 100, 0, 1, 1, 0)");
    }

    private Loot stored(DbPool content) throws SQLException {
        try (Connection c = content.get()) {
            return LootReader.read(c);
        }
    }

    /** TP-SL34-1268. */
    @Test
    void lootShouldReadTheSameFromOurOwnTables() throws Exception {
        cmangosTables();
        try (WorldDbPool world = world(); DbPool content = content()) {
            ContentBuilder.build(world, content);
            Loot loot = stored(content);
            assertEquals(List.of(new LootRow(117, 80f, 1, 1, true, 0, 0, 0), new LootRow(0, 5.35f, 0, 2, false, 0, 24001, 0),
                    new LootRow(2589, 0.1f, 2, 4, false, 3, 0, 237)), loot.from(LootSource.CREATURE).get(6));
            assertEquals(2, loot.from(LootSource.SHARED).get(24001).size());
            assertEquals(11422, loot.from(LootSource.MAIL).get(98).get(0).item());
            assertEquals(7, loot.rows());
        }
    }

    /** TP-SL34-1269: a second time takes the new values and leaves nothing of the old. */
    @Test
    void buildingAgainShouldTakeTheWorldAsItIsNow() throws Exception {
        cmangosTables();
        try (DbPool content = content()) {
            try (WorldDbPool world = world()) {
                ContentBuilder.build(world, content);
            }
            run("DELETE FROM creature_loot_template WHERE entry = 7", "UPDATE creature_loot_template "
                    + "SET ChanceOrQuestChance = 12.5 WHERE item = 24001");
            try (WorldDbPool world = world()) {
                ContentBuilder.build(world, content);
            }
            Loot loot = stored(content);
            assertEquals(List.of(6), List.copyOf(loot.from(LootSource.CREATURE).keySet()));
            assertEquals(12.5f, loot.from(LootSource.CREATURE).get(6).get(1).chance());
        }
    }

    /** TP-SL34-1270: what cannot be right leaves the content database as it was. */
    @Test
    void aFaultInTheWorldShouldChangeNothing() throws Exception {
        cmangosTables();
        try (DbPool content = content()) {
            try (WorldDbPool world = world()) {
                ContentBuilder.build(world, content);
            }
            Loot before = stored(content);
            run("INSERT INTO creature_loot_template VALUES (8, 1, 10, 0, -999, 1, 0)");
            try (WorldDbPool world = world()) {
                String why = assertThrows(IllegalStateException.class, () -> ContentBuilder.build(world, content)).getMessage();
                assertTrue(why.contains("creature 8") && why.contains("999"), why);
            }
            assertEquals(before, stored(content));
            run("DROP TABLE item_loot_template");
            try (WorldDbPool world = world()) {
                assertThrows(IllegalStateException.class, () -> ContentBuilder.build(world, content));
            }
            assertEquals(before, stored(content));
        }
    }

    /** TP-SL34-1271: the server takes the loot from the content database, and does not start on an empty one. */
    @Test
    void serverShouldReadLootFromTheContentDatabase() throws Exception {
        cmangosTables();
        try (DbPool content = content()) {
            try (WorldDbPool world = world()) {
                ContentBuilder.build(world, content);
            }
            run("DELETE FROM creature_loot_template");
            try (DbPool world = new DbPool(worldUrl, "sa", "", "server"); WorldDbPool own = again(content)) {
                assertEquals(3, GameData.read(world, own).loot().from(LootSource.CREATURE).get(6).size());
                assertEquals(0, GameData.read(world).loot().from(LootSource.CREATURE).size());
            }
            try (Connection c = content.get(); Statement st = c.createStatement()) {
                st.execute("DELETE FROM loot_entry");
            }
            try (DbPool world = new DbPool(worldUrl, "sa", "", "server"); WorldDbPool own = again(content)) {
                assertThrows(IllegalStateException.class, () -> GameData.read(world, own));
            }
        }
    }

    /** The same database, as the server opens it. */
    private static WorldDbPool again(DbPool content) throws SQLException {
        try (Connection c = content.get()) {
            String url = c.getMetaData().getURL();
            boolean h2 = url.startsWith("jdbc:h2");
            return new WorldDbPool(h2 ? url + ";MODE=MySQL" : url, h2 ? "sa" : "root", "", "again");
        }
    }
}
