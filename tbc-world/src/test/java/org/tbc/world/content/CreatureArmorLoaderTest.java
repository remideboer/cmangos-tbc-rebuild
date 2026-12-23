package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreatureArmorLoaderTest {
    /** Creature::SelectLevel: the level and class row wins, the Armor column is the fallback. */
    @Test
    void armorComesFromTheLevelRowAndOtherwiseFromTheTemplate() throws Exception {
        Map<Integer, Integer> armor = new HashMap<>();
        try (Connection c = open(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE creature_template (Entry INT, UnitClass INT, MinLevel INT, Armor INT, "
                    + "ArmorMultiplier FLOAT)");
            st.execute("CREATE TABLE creature_template_classlevelstats (Level INT, Class INT, BaseArmor INT)");
            st.execute("INSERT INTO creature_template_classlevelstats VALUES (10, 1, 500)");
            st.execute("INSERT INTO creature_template VALUES (1, 1, 10, 9000, 1.5), (2, 1, 10, 9000, -1), "
                    + "(3, 1, 11, 9000, 1), (4, 1, 10, 9000, 0)");
            CreatureArmorLoader.load(c, armor);
        }
        assertEquals(Map.of(1, 750, 2, 9000, 3, 9000), armor);
    }

    @Test
    void withoutTheTablesCreaturesHaveNoArmor() throws Exception {
        Map<Integer, Integer> armor = new HashMap<>();
        try (Connection c = open()) {
            CreatureArmorLoader.load(c, armor);
        }
        assertTrue(armor.isEmpty());
    }

    @Test
    void theConfigRateScalesArmorAndRejectsNonsense() {
        CreatureModels models = new CreatureModels();
        models.armor.put(1, 750);
        models.armorRate = CreatureModels.rate(" 0.5 ");
        assertEquals(375, models.armorOf(1));
        assertEquals(0, models.armorOf(2));
        assertEquals(0f, CreatureModels.rate("0"));
        assertEquals(1f, CreatureModels.rate("-1"));
        assertEquals(1f, CreatureModels.rate("much"));
        assertEquals(1f, CreatureModels.rate("NaN"));
    }

    private static Connection open() throws Exception {
        return DriverManager.getConnection("jdbc:h2:mem:arm_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
    }
}
