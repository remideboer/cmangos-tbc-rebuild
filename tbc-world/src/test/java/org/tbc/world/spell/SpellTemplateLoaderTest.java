package org.tbc.world.spell;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** DurationIndex seeds when SpellDuration.dbc is absent; spell_template rows feed the engine and LoS rules. */
class SpellTemplateLoaderTest {
    private static final String COLUMNS = "Id, CastingTimeIndex, RecoveryTime, StartRecoveryTime, DurationIndex, "
            + "ManaCost, RangeIndex, powerType, Effect1, Effect2, Effect3, EffectDieSides1, EffectDieSides2, "
            + "EffectDieSides3, EffectBasePoints1, EffectBasePoints2, EffectBasePoints3, EffectApplyAuraName1, "
            + "EffectApplyAuraName2, EffectApplyAuraName3, EffectAmplitude1, EffectAmplitude2, EffectAmplitude3, "
            + "EffectMiscValue1, EffectMiscValue2, EffectMiscValue3, ProcFlags, EffectTriggerSpell1, SchoolMask, "
            + "AttributesEx2";

    @AfterEach
    void reset() {
        SpellLosRules.clear();
    }

    @Test
    @SuppressWarnings("unchecked")
    void durationsWhenNoDataDirShouldSeedFrostArmorAndDrainLife() throws Exception {
        Method m = SpellTemplateLoader.class.getDeclaredMethod("durations", Path.class);
        m.setAccessible(true);
        Map<Integer, Integer> d = (Map<Integer, Integer>) m.invoke(null, (Path) null);
        assertEquals(SpellEngine.FROST_ARMOR_DURATION_MS, d.get(30));
        assertEquals(SpellEngine.DRAIN_LIFE_DURATION_MS, d.get(28));
    }

    @Test
    void loadWhenAttributesEx2IgnoreLosShouldRegisterTheSpellAsSeeingThroughWalls() throws Exception {
        String url = "jdbc:h2:mem:spell_template_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "spell-template-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE spell_template (" + COLUMNS.replace(", ", " INT, ") + " INT)");
                st.execute("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                        + "7164, 1, 0, 0, 0, 0, 1, 0, 2, 0, 0, 1, 0, 0, 9, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, "
                        + SpellLosRules.ATTR_EX2_IGNORE_LOS + ")");
                st.execute("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                        + "133, 1, 0, 0, 0, 0, 1, 0, 2, 0, 0, 1, 0, 0, 9, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 0)");
            }
            SpellEngine spells = SpellEngine.alwaysHit(SpellWiring.defaults());
            SpellTemplateLoader.load(worldDb, null, spells);
            assertNotNull(spells.info(133), "rows still reach the engine");
            assertTrue(SpellLosRules.ignoresLos(7164));
            assertFalse(SpellLosRules.ignoresLos(133));
        }
    }
}
