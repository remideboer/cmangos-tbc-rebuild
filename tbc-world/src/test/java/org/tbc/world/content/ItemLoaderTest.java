package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.gamedata.CmangosItemReader;
import org.tbc.world.session.QueryHandler;

import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** item_template loaded outside ObjectMgr (refactoring plan cycle 4.2). */
class ItemLoaderTest {
    private static final String BASE_COLUMNS = "entry INT, class INT, subclass INT, name VARCHAR(255), displayid INT, "
            + "Quality INT, Flags INT, BuyPrice INT, SellPrice INT, InventoryType INT, AllowableClass INT, "
            + "AllowableRace INT, ItemLevel INT, RequiredLevel INT, maxcount INT, stackable INT, ContainerSlots INT, "
            + "armor INT, delay INT, bonding INT, description VARCHAR(255), MaxDurability INT, Duration INT, "
            + "RequiredDisenchantSkill INT";

    @Test
    void loadWhenBaseColumnsOnlyShouldFallBackToShortSelectAndMergeSheathAndSpells() throws Exception {
        String url = "jdbc:h2:mem:item_loader_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "item-loader-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE item_template (" + BASE_COLUMNS + ", sheath INT, "
                        + "spellid_1 INT, spelltrigger_1 INT, spellcharges_1 INT, "
                        + "spellid_2 INT, spelltrigger_2 INT, spellcharges_2 INT, "
                        + "spellid_3 INT, spelltrigger_3 INT, spellcharges_3 INT, "
                        + "spellid_4 INT, spelltrigger_4 INT, spellcharges_4 INT, "
                        + "spellid_5 INT, spelltrigger_5 INT, spellcharges_5 INT)");
                st.execute("INSERT INTO item_template VALUES (25, 2, 7, 'Worn Shortsword', 1542, 1, 0, 35, 7, 21, "
                        + "32767, 511, 2, 1, 0, 0, 0, 0, 1900, 0, '', 20, 0, -1, 3, "
                        + "8690, 0, -1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                ItemLoader.load(m, CmangosItemReader.read(c), null);
            }
            ItemTemplate sword = m.items.get(25);
            assertEquals("Worn Shortsword", sword.name);
            assertEquals(1, sword.stackable, "stackable 0 clamps to 1");
            assertEquals(-1, sword.unk);
            assertEquals(3, sword.sheath);
            assertEquals(8690, sword.spellId[0]);
            assertEquals(-1, sword.spellCharges[0]);
        }
    }

    /**
     * Skinning Knife 7005 is TotemCategory 1. The 8606 client refuses Skinning with
     * "requires skinning knife" when the item query publishes 0.
     */
    @Test
    void loadWhenSkinningKnifeHasTotemCategoryShouldPublishItOnTheItemQuery() throws Exception {
        String url = "jdbc:h2:mem:item_totem_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "item-totem-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE item_template (" + BASE_COLUMNS + ", TotemCategory INT)");
                st.execute("INSERT INTO item_template VALUES (7005, 2, 14, 'Skinning Knife', 6440, 1, 0, 82, 16, 13, "
                        + "-1, -1, 4, 1, 0, 1, 0, 0, 1600, 0, '', 20, 0, -1, 1)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                ItemLoader.load(m, CmangosItemReader.read(c), null);
            }
            ItemTemplate knife = m.items.get(Content.ITEM_SKINNING_KNIFE);
            assertEquals(1, knife.totemCategory);
            assertEquals(1, totemCategoryFromQuery(knife));
        }
    }

    /**
     * The 8606 client multiplies Auto Shot range by item_template.RangedModRange / 100 and
     * matches the ammo slot to ammo_type. Publishing 0 makes every bow and gun "out of range"
     * and ignores ammo sitting in the gear slot.
     */
    @Test
    void loadWhenBowHasRangeModShouldPublishRangeAndAmmoType() throws Exception {
        String url = "jdbc:h2:mem:item_ranged_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "item-ranged-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE item_template (" + BASE_COLUMNS
                        + ", RangedModRange FLOAT, ammo_type INT)");
                st.execute("INSERT INTO item_template VALUES (2504, 2, 2, 'Worn Shortbow', 2057, 1, 0, 28, 5, 15, "
                        + "-1, -1, 2, 1, 0, 1, 0, 0, 2300, 0, '', 25, 0, -1, 100, 2)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                ItemLoader.load(m, CmangosItemReader.read(c), null);
            }
            ItemTemplate bow = m.items.get(2504);
            assertEquals(100f, bow.rangedModRange);
            assertEquals(2, bow.ammoType);
            byte[] wire = QueryHandler.encodeItemQuery(bow);
            int ammoOff = ammoTypeOffset(wire);
            assertEquals(2, u32le(wire, ammoOff));
            assertEquals(100f, Float.intBitsToFloat(u32le(wire, ammoOff + 4)));
        }
    }

    @Test
    void loadWhenArrowBuyCountIs200ShouldKeepThatPurchaseSize() throws Exception {
        String url = "jdbc:h2:mem:item_buycount_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "item-buycount-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE item_template (" + BASE_COLUMNS + ", buycount INT)");
                st.execute("INSERT INTO item_template VALUES (2512, 6, 2, 'Rough Arrow', 5996, 1, 0, 10, 2, 0, "
                        + "-1, -1, 1, 1, 0, 200, 0, 0, 0, 0, '', 0, 0, -1, 200)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                ItemLoader.load(m, CmangosItemReader.read(c), null);
            }
            assertEquals(200, m.items.get(2512).buyCount);
            assertEquals(200, m.items.get(2512).stackable);
        }
    }

    /** Without these columns the client shows no sockets, no set and no requirements, and opens no book. */
    @Test
    void loadShouldReadSocketsSetAndRequirements() throws Exception {
        String url = "jdbc:h2:mem:item_tooltip_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "item-tooltip-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE item_template (" + BASE_COLUMNS + ", RequiredSkill INT, RequiredSkillRank INT, "
                        + "requiredspell INT, requiredhonorrank INT, RequiredCityRank INT, RequiredReputationFaction INT, "
                        + "RequiredReputationRank INT, PageText INT, LanguageID INT, PageMaterial INT, Material INT, "
                        + "itemset INT, area INT, Map INT, BagFamily INT, socketColor_1 INT, socketColor_2 INT, "
                        + "socketColor_3 INT, socketContent_1 INT, socketContent_2 INT, socketContent_3 INT, "
                        + "socketBonus INT, GemProperties INT, ArmorDamageModifier FLOAT, RandomProperty INT, RandomSuffix INT, "
                        + "lockid INT, minMoneyLoot INT, maxMoneyLoot INT, DisenchantID INT)");
                st.execute("INSERT INTO item_template VALUES (29021, 4, 4, 'Warbringer Battle-Helm', 1, 4, 0, 82, 16, 1, "
                        + "1, -1, 120, 70, 0, 1, 0, 1000, 0, 1, '', 100, 0, -1, "
                        + "165, 300, 9, 1, 2, 942, 6, 77, 7, 3, 6, 655, 14, 530, 32, 1, 2, 4, 0, 0, 5, 2927, 88, 1.5, 61, 62, 24, 100, 200, 67)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                ItemLoader.load(m, CmangosItemReader.read(c), null);
            }
            ItemTemplate t = m.items.get(29021);
            assertArrayEquals(new int[] {1, 2, 4}, t.socketColor);
            assertArrayEquals(new int[] {0, 0, 5}, t.socketContent);
            assertArrayEquals(new int[] {2927, 88, 655}, new int[] {t.socketBonus, t.gemProperties, t.itemSet});
            assertArrayEquals(new int[] {61, 62}, new int[] {t.randomProperty, t.randomSuffix});
            assertArrayEquals(new int[] {165, 300, 9, 1, 2, 942, 6}, new int[] {t.requiredSkill, t.requiredSkillRank,
                t.requiredSpell, t.requiredHonorRank, t.requiredCityRank, t.requiredReputationFaction,
                t.requiredReputationRank});
            assertArrayEquals(new int[] {77, 7, 3, 6, 14, 530, 32}, new int[] {t.pageText, t.languageId, t.pageMaterial,
                t.material, t.area, t.map, t.bagFamily});
            assertArrayEquals(new int[] {24, 100, 200, 67}, new int[] {t.lockId, t.minMoney, t.maxMoney,
                t.disenchantId});
            assertEquals(1.5f, t.armorDamageModifier);
        }
    }

    @Test
    void loadWhenNoItemTableShouldLeaveItemsEmpty() throws Exception {
        String url = "jdbc:h2:mem:item_loader_empty_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "item-loader-empty-test")) {
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                ItemLoader.load(m, CmangosItemReader.read(c), null);
            }
            assertTrue(m.items.isEmpty());
        }
    }

    /** armor + 6 resists + delay, then ammo_type. rangedModRange is the next float. */
    private static int ammoTypeOffset(byte[] wire) {
        int off = 4 + 12;
        while (off < wire.length && wire[off] != 0) {
            off++;
        }
        off++;
        off += 3;
        off += 20 * 4;
        off += 20 * 4;
        off += 5 * 12;
        off += 8 * 4;
        return off;
    }

    private static int u32le(byte[] b, int off) {
        return (b[off] & 0xFF)
                | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16)
                | ((b[off + 3] & 0xFF) << 24);
    }

    /** sheath, then eight u32s, then TotemCategory. */
    private static int totemCategoryFromQuery(ItemTemplate t) {
        byte[] wire = QueryHandler.encodeItemQuery(t);
        int off = 4 + 12;
        while (off < wire.length && wire[off] != 0) {
            off++;
        }
        off++;
        off += 3;
        off += 20 * 4;
        off += 20 * 4;
        off += 5 * 12;
        off += 9 * 4;
        off += 4;
        off += 5 * 6 * 4;
        off += 4;
        while (off < wire.length && wire[off] != 0) {
            off++;
        }
        off++;
        off += 5 * 4;
        off += 4;
        off += 9 * 4;
        return (wire[off] & 0xFF)
                | ((wire[off + 1] & 0xFF) << 8)
                | ((wire[off + 2] & 0xFF) << 16)
                | ((wire[off + 3] & 0xFF) << 24);
    }
}
