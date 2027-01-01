package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.ObjectMgrLoad;
import org.tbc.world.content.PageText;
import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.ItemReader;
import org.tbc.world.gamedata.Items;
import org.tbc.world.gamedata.Loot;
import org.tbc.world.gamedata.LootReader;
import org.tbc.world.gamedata.LootSource;
import org.tbc.world.gamedata.WorldDbPool;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1268 to 1271, 1273 to 1276, 1278 and 1279: the loot and the items in tables of our own are those of the world database. */
class ContentBuilderTest {
    private final String worldUrl = h2("cworld");

    static String h2(String name) {
        return "jdbc:h2:mem:" + name + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    }

    DbPool content() throws Exception {
        return new DbPool(h2("content"), "sa", "", "content");
    }

    WorldDbPool world() {
        return new WorldDbPool(worldUrl, "sa", "", "cworld");
    }

    private void run(String... sql) throws SQLException {
        try (DbPool db = new DbPool(worldUrl, "sa", "", "fill"); Connection c = db.get(); Statement st = c.createStatement()) {
            for (String s : sql) {
                st.execute(s);
            }
        }
    }

    void cmangosTables() throws SQLException {
        for (String t : List.of("creature", "gameobject", "skinning", "item", "disenchant", "prospecting", "pickpocketing",
                "fishing", "mail", "reference")) {
            run("CREATE TABLE " + t + "_loot_template (entry INT, item INT, ChanceOrQuestChance FLOAT, groupid INT, "
                    + "mincountOrRef INT, maxcount INT, condition_id INT)");
        }
        run("INSERT INTO creature_loot_template VALUES (6, 117, -80, 0, 1, 1, 0), (6, 24001, 5.35, 0, -24001, 2, 0), "
                        + "(6, 2589, 0.1, 3, 2, 4, 237), (7, 118, 100, 0, 1, 1, 0)",
                "INSERT INTO reference_loot_template VALUES (24001, 765, 0, 1, 1, 1, 0), (24001, 766, 0, 1, 1, 1, 0)",
                "INSERT INTO mail_loot_template VALUES (98, 11422, 100, 0, 1, 1, 0)",
                "INSERT INTO disenchant_loot_template VALUES (12, 10940, 100, 0, 1, 2, 0)");
        CmangosItemTables.create(this::run);
        for (int item : List.of(117, 118, 765, 766, 2589, 10940, 11422)) {
            run("INSERT INTO item_template (entry, name) VALUES (" + item + ", 'Item " + item + "')");
        }
    }

    Loot stored(DbPool content) throws SQLException {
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
            assertEquals(8, loot.rows());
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

    /** A sword with everything that an item can have, and a helmet of Tier 4. */
    private void specialItems() throws SQLException {
        run("INSERT INTO item_template (entry, name, description, class, subclass, Quality, bonding, Material, displayid, "
                        + "ItemLevel, RequiredLevel, stackable, BuyPrice, BuyCount, SellPrice, InventoryType, sheath, Flags, "
                        + "maxcount, Duration, MaxDurability, armor, ArmorDamageModifier, fire_res, arcane_res, stat_type1, "
                        + "stat_value1, stat_type3, stat_value3, itemset, delay, dmg_min1, dmg_max1, dmg_min2, dmg_max2, "
                        + "dmg_type2, RangedModRange, ammo_type, AllowableClass, AllowableRace, RequiredSkill, "
                        + "RequiredSkillRank, RequiredReputationFaction, RequiredReputationRank, spellid_1, spelltrigger_1, "
                        + "spellcharges_1, spellcooldown_1, spellcategory_1, spellcategorycooldown_1, spellid_3, "
                        + "spelltrigger_3, spellppmRate_3, startquest, TotemCategory, BagFamily, socketColor_1, socketBonus, "
                        + "RandomSuffix, PageText, LanguageID, PageMaterial, DisenchantID, RequiredDisenchantSkill) VALUES "
                        + "(19019, 'Thunderfury', 'It hums', 2, 7, 5, 1, 1, 30606, 80, 60, 1, 1000, 2, 250, 13, 1, 32768, 1, "
                        + "3600, 125, 20, 0.1, 8, 9, 3, -5, 7, 8, 41, 1900, 44.5, 115, 16, 30, 3, 100, 2, 1041, 690, 43, 300, "
                        + "529, 7, 21992, 0, -5, 30000, 4, 120000, 21993, 2, 6.1, 7786, 1, 9, 2, 2874, 77, 5, 7, 1, 12, 225)",
                "INSERT INTO item_template (entry, name, class, AllowableClass, AllowableRace, sheath, LanguageID, FoodType) "
                        + "VALUES (29761, 'Helm of the Fallen Defender', 0, 32767, 0, 3, 7, 2)",
                "INSERT INTO item_enchantment_template VALUES (77, 9, 12.5), (77, 5, 30), (78, 1, 100)",
                "INSERT INTO page_text VALUES (5, 'Once', 6), (6, 'upon a time', 0), (7, NULL, 0)");
    }

    Items storedItems(DbPool content) throws SQLException {
        try (Connection c = content.get()) {
            return ItemReader.read(c);
        }
    }

    private static List<String> ask(DbPool db, String sql) throws SQLException {
        List<String> out = new ArrayList<>();
        try (Connection c = db.get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                out.add(rs.getString(1));
            }
        }
        return out;
    }

    /** TP-SL34-1273: what the server knew of an item it still knows. */
    @Test
    void itemsShouldReadTheSameFromOurOwnTables() throws Exception {
        cmangosTables();
        specialItems();
        try (WorldDbPool world = world(); DbPool content = content()) {
            ContentBuilder.build(world, content);
            Items items = storedItems(content);
            ItemTemplate sword = items.kinds().get(19019);
            assertEquals("Thunderfury", sword.name);
            assertEquals("It hums", sword.description);
            assertArrayEquals(new int[] {3, 0, 7, 0, 0, 0, 0, 0, 0, 0}, sword.statType);
            assertArrayEquals(new int[] {-5, 0, 8, 0, 0, 0, 0, 0, 0, 0}, sword.statValue);
            assertArrayEquals(new float[] {44.5f, 16, 0, 0, 0}, sword.dmgMin);
            assertEquals(3, sword.dmgType[1]);
            assertEquals(0.1f, sword.armorDamageModifier);
            assertEquals(List.of(8, 9), List.of(sword.fireRes, sword.arcaneRes));
            assertEquals(List.of(1041, 690), List.of(sword.allowableClass, sword.allowableRace));
            assertEquals(List.of(-5, 30000, 4, 120000), List.of(sword.spellCharges[0], sword.spellCooldown[0],
                    sword.spellCategory[0], sword.spellCategoryCooldown[0]));
            assertEquals(List.of(21993, 2, -1, -1), List.of(sword.spellId[2], sword.spellTrigger[2], sword.spellCooldown[2],
                    sword.spellCategoryCooldown[2]));
            assertEquals(6.1f, sword.spellPerMinute[2]);
            assertEquals(List.of(12, 225, 0, 77), List.of(sword.disenchantId, sword.requiredDisenchantSkill,
                    sword.randomProperty, sword.randomSuffix));
            assertEquals(List.of(new Items.Chance(5, 30), new Items.Chance(9, 12.5f)), items.randomLists().get(77));
            assertEquals(new PageText(5, "Once", 6), items.pages().get(5));
            assertEquals(new PageText(6, "upon a time", 0), items.pages().get(6));
            assertEquals(new PageText(7, "", 0), items.pages().get(7), "a page without text is an empty page");
        }
    }

    /** TP-SL34-1274: the tables can be read by a person. */
    @Test
    void ourTablesShouldSayItInWords() throws Exception {
        cmangosTables();
        specialItems();
        try (WorldDbPool world = world(); DbPool content = content()) {
            ContentBuilder.build(world, content);
            assertEquals(List.of("legendary"), ask(content, "SELECT quality FROM item_kind WHERE id = 19019"));
            assertEquals(List.of("agility", "stamina"), ask(content,
                    "SELECT stat FROM item_kind_stat WHERE item_kind_id = 19019 ORDER BY position"));
            assertEquals(List.of("1", "5", "11"), ask(content,
                    "SELECT class_id FROM item_kind_class WHERE item_kind_id = 19019 ORDER BY class_id"));
            assertEquals(List.of("arrows", "leatherworking"), ask(content,
                    "SELECT family FROM item_kind_bag_family WHERE item_kind_id = 19019 ORDER BY family"));
            assertEquals(List.of("One-Handed Sword"), ask(content, "SELECT c.name FROM item_kind k JOIN item_category c "
                    + "ON c.class_number = k.class_number AND c.subclass_number = k.subclass_number WHERE k.id = 19019"));
            assertEquals(List.of("Item 10940"), ask(content, "SELECT k.name FROM item_kind_disenchant d "
                    + "JOIN loot_entry_item i ON i.loot_table_id = d.loot_table_id JOIN item_kind k ON k.id = i.item_kind_id "
                    + "WHERE d.item_kind_id = 19019"));
        }
    }

    /** TP-SL34-1275: what means nothing is gone; a token of Tier 4 is for every race. */
    @Test
    void whatMeansNothingShouldNotComeAlong() throws Exception {
        cmangosTables();
        specialItems();
        try (WorldDbPool world = world(); DbPool content = content()) {
            ContentBuilder.build(world, content);
            ItemTemplate helm = storedItems(content).kinds().get(29761);
            assertEquals(List.of(-1, -1, 0, 0), List.of(helm.allowableClass, helm.allowableRace, helm.sheath, helm.languageId));
            assertEquals(List.of(), ask(content, "SELECT id FROM random_list WHERE id = 78"));
        }
    }

    /** TP-SL34-1276. */
    @Test
    void anItemThatNamesSomethingMissingShouldChangeNothing() throws Exception {
        cmangosTables();
        specialItems();
        try (DbPool content = content()) {
            try (WorldDbPool world = world()) {
                ContentBuilder.build(world, content);
            }
            run("INSERT INTO creature_loot_template VALUES (9, 4711, 10, 0, 1, 1, 0)",
                    "INSERT INTO item_template (entry, name, PageText) VALUES (20, 'Letter', 99)",
                    "UPDATE item_template SET name = 'Other' WHERE entry = 117");
            try (WorldDbPool world = world()) {
                String why = assertThrows(IllegalStateException.class, () -> ContentBuilder.build(world, content)).getMessage();
                assertTrue(why.contains("creature 9 gives item 4711") && why.contains("item 20 names page 99"), why);
            }
            assertEquals("Item 117", storedItems(content).kinds().get(117).name);
            run("DELETE FROM creature_loot_template WHERE entry = 9", "DELETE FROM item_template WHERE entry = 20",
                    "UPDATE item_template SET Quality = 9 WHERE entry = 117");
            try (WorldDbPool world = world()) {
                assertThrows(IllegalStateException.class, () -> ContentBuilder.build(world, content));
            }
            assertEquals("Item 117", storedItems(content).kinds().get(117).name);
        }
    }

    /** TP-SL34-1278: what the server starts with. Food for pets comes along with the items. */
    @Test
    void serverShouldReadItemsFromTheContentDatabase() throws Exception {
        cmangosTables();
        specialItems();
        try (DbPool content = content()) {
            try (WorldDbPool world = world()) {
                ContentBuilder.build(world, content);
            }
            run("DELETE FROM item_template");
            try (DbPool world = new DbPool(worldUrl, "sa", "", "server"); WorldDbPool own = again(content)) {
                GameData data = GameData.read(world, own);
                assertEquals("Thunderfury", data.items().kinds().get(19019).name);
                assertEquals(List.of(29761), data.creatures().food().stream().map(f -> f.item()).toList());
                ObjectMgr mgr = new ObjectMgr();
                ObjectMgrLoad.load(mgr, world, null, data);
                assertEquals(1900, mgr.item(19019).delay);
                assertEquals("Once", mgr.pageTexts.get(5).text());
            }
            try (Connection c = content.get(); Statement st = c.createStatement()) {
                st.execute("DELETE FROM loot_entry_item");
                st.execute("DELETE FROM item_kind");
            }
            try (DbPool world = new DbPool(worldUrl, "sa", "", "server"); WorldDbPool own = again(content)) {
                String why = assertThrows(IllegalStateException.class, () -> GameData.read(world, own)).getMessage();
                assertTrue(why.contains("has no items") && why.contains("fill-content.ps1"), why);
            }
        }
    }

    /** TP-SL34-1279: the content database of 2027-01-01, with loot but without the item tables. */
    @Test
    void serverShouldSayWhatToDoWhenTheItemTablesAreMissing() throws Exception {
        cmangosTables();
        try (DbPool content = content()) {
            new OwnTables("content", List.of("0001_loot.sql")).update(content);
            try (Connection c = content.get(); Statement st = c.createStatement()) {
                st.execute("INSERT INTO loot_table VALUES (1, 'creature', 1)");
                st.execute("INSERT INTO loot_entry VALUES (1, 1, 'item', 100, 0)");
                st.execute("INSERT INTO loot_entry_item (loot_table_id, position, item_kind_id, min_count, max_count) "
                        + "VALUES (1, 1, 117, 1, 1)");
            }
            try (DbPool world = new DbPool(worldUrl, "sa", "", "server"); WorldDbPool own = again(content)) {
                String why = assertThrows(IllegalStateException.class, () -> GameData.read(world, own)).getMessage();
                assertTrue(why.startsWith("The content database cannot be read. Fill it with tools/fill-content.ps1"), why);
                assertTrue(why.toLowerCase().contains("item_kind"), why);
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
