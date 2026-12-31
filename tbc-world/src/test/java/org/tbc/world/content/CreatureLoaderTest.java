package org.tbc.world.content;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** creature_template and loot tables loaded outside ObjectMgr (refactoring plan cycle 4.2). */
class CreatureLoaderTest {
    @Test
    void loadWhenSimpleColumnsOnlyShouldFallBackAndIndexLootEquipmentAndMana() throws Exception {
        String url = "jdbc:h2:mem:creature_loader_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "creature-loader-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE creature_template (Entry INT, Name VARCHAR(64), ModelId1 INT, Faction INT, "
                        + "MinLevelHealth INT, MinLevel INT, NpcFlags INT, ScriptName VARCHAR(64), "
                        + "EquipmentTemplateId INT, MinLevelMana INT)");
                st.execute("INSERT INTO creature_template VALUES (6, 'Kobold Vermin', 10913, 7, 0, 1, 0, '', 0, 0)");
                st.execute("INSERT INTO creature_template VALUES (15274, 'Mana Wyrm', 15404, 7, 55, 1, 0, '', 3, 65)");
                st.execute("CREATE TABLE creature_equip_template (entry INT, equipentry1 INT, equipentry2 INT, "
                        + "equipentry3 INT)");
                st.execute("INSERT INTO creature_equip_template VALUES (3, 25, 0, 2362)");
                st.execute("CREATE TABLE creature_loot_template (entry INT, item INT, ChanceOrQuestChance FLOAT, "
                        + "groupid INT, mincountOrRef INT, maxcount INT, condition_id INT)");
                st.execute("INSERT INTO creature_loot_template VALUES (6, 117, -100, 0, 1, 1, 0)");
                st.execute("INSERT INTO creature_loot_template VALUES (6, 24001, 5, 0, -24001, 2, 0)");
                st.execute("INSERT INTO creature_loot_template VALUES (6, 2589, 50, 3, 2, 1, 237)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                CreatureLoader.load(m, c);
                LootLoader.load(m, c, org.tbc.world.gamedata.CmangosLootReader.read(c));
            }
            assertEquals("Kobold Vermin", m.creatures.get(6).name());
            assertEquals(1, m.creatures.get(6).hp(), "MinLevelHealth 0 clamps to 1");
            assertEquals(55, m.creatures.get(15274).hp());
            assertEquals(65, m.creatureMana.get(15274));
            assertFalse(m.creatureMana.containsKey(6));
            assertEquals(3, m.equipmentByEntry.get(15274));
            assertFalse(m.equipmentByEntry.containsKey(6));
            assertEquals(2362, m.equipmentItems.get(3)[2]);
            List<LootRow> loot = m.creatureLoot.get(6);
            assertEquals(3, loot.size());
            assertEquals(24001, loot.get(1).reference(), "a negative mincountOrRef names another table");
            assertEquals(2, loot.get(1).maxCount(), "and maxcount is how often that table rolls");
            assertEquals(3, loot.get(2).group());
            assertEquals(237, loot.get(2).condition());
            assertTrue(loot.get(0).needsQuest());
            assertEquals(100f, loot.get(0).chance());
            assertEquals(2, loot.get(2).maxCount(), "maxcount below mincount is raised");
            assertTrue(m.gameObjectLoot.isEmpty());
            assertTrue(m.models.combatReach.isEmpty());
        }
    }

    /** The world database calls it ModelId1, that of CMaNGOS DisplayId1. Both are whole, so the log warns of nothing. */
    @ParameterizedTest
    @ValueSource(strings = {"ModelId", "DisplayId"})
    void loadShouldTakeTheColumnOfThisDatabaseWithoutAWarning(String model) throws Exception {
        String url = "jdbc:h2:mem:creature_loader_model_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        ListAppender<ILoggingEvent> lines = new ListAppender<>();
        lines.start();
        Logger log = (Logger) LoggerFactory.getLogger(CreatureLoader.class);
        log.addAppender(lines);
        try (DbPool worldDb = new DbPool(url, "sa", "", "creature-loader-model-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE creature_template (Entry INT, Name VARCHAR(64), SubName VARCHAR(64), "
                        + "IconName VARCHAR(64), " + model + "1 INT, " + model + "2 INT, " + model + "3 INT, " + model
                        + "4 INT, CreatureTypeFlags INT, CreatureType INT, Family INT, `Rank` INT, PetSpellDataId INT, "
                        + "HealthMultiplier FLOAT, PowerMultiplier FLOAT, RacialLeader INT, Faction INT, "
                        + "MinLevelHealth INT, MinLevel INT, NpcFlags INT, ScriptName VARCHAR(64), AIName VARCHAR(64), "
                        + "ExtraFlags INT, MinMeleeDmg FLOAT, MaxMeleeDmg FLOAT, MeleeBaseAttackTime INT, LootId INT, "
                        + "MinLootGold INT, MaxLootGold INT, InhabitType INT)");
                st.execute("INSERT INTO creature_template VALUES (6, 'Kobold Vermin', 'Miner', '', 10913, 10914, 0, 0, "
                        + "0, 7, 0, 0, 0, 1, 1, 0, 7, 42, 1, 0, '', 'EventAI', 0, 1, 2, 2000, 6, 1, 5, 3)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                CreatureLoader.load(m, c);
            }
            CreatureTemplate vermin = m.creatures.get(6);
            assertEquals(10913, vermin.display());
            assertEquals("Miner", vermin.subName());
            assertEquals("EventAI", vermin.aiName());
            assertEquals(List.of(), lines.list.stream().map(ILoggingEvent::getFormattedMessage)
                    .filter(l -> l.contains("creature_template query failed")).toList());
        } finally {
            log.detachAppender(lines);
        }
    }

    @Test
    void loadWhenNoCreatureTablesShouldLeaveCreaturesEmpty() throws Exception {
        String url = "jdbc:h2:mem:creature_loader_empty_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "creature-loader-empty-test")) {
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                CreatureLoader.load(m, c);
            }
            assertTrue(m.creatures.isEmpty());
            assertTrue(m.creatureLoot.isEmpty());
        }
    }

    /** creature_template flags are unsigned; one row with the top bit set used to end the whole load. */
    @Test
    void loadWhenAFlagUsesTheTopBitShouldKeepItAndTheRowsAfterIt() throws Exception {
        String url = "jdbc:h2:mem:creature_loader_flags_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "creature-loader-flags-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE creature_template (Entry INT PRIMARY KEY, UnitFlags BIGINT, "
                        + "DynamicFlags BIGINT)");
                st.execute("INSERT INTO creature_template VALUES (23061, 2147483648, 2147483649)");
                st.execute("INSERT INTO creature_template VALUES (23062, 256, 32)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                CreatureLoader.load(m, c);
            }
            assertEquals(0x80000000, m.models.unitFlags.get(23061));
            assertEquals(0x80000001, m.models.dynamicFlags.get(23061));
            assertEquals(256, m.models.unitFlags.get(23062));
            assertEquals(32, m.models.dynamicFlags.get(23062));
        }
    }
}
