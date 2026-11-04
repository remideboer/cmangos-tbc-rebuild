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
            + "AttributesEx2, MaxLevel, SpellLevel, EffectBonusCoefficient1, EffectBonusCoefficient2, "
            + "EffectBonusCoefficient3, EffectBonusCoefficientFromAP1, EffectBonusCoefficientFromAP2, "
            + "EffectBonusCoefficientFromAP3";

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
                st.execute("CREATE TABLE spell_template (" + tableColumns(false) + ")");
                st.execute("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                        + "7164, 1, 0, 0, 0, 0, 1, 0, 2, 0, 0, 1, 0, 0, 9, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, "
                        + SpellLosRules.ATTR_EX2_IGNORE_LOS + ", 0, 0, 0, 0, 0, 0, 0, 0)");
                st.execute("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                        + "133, 1, 0, 0, 0, 0, 1, 0, 2, 2, 0, 1, 1, 0, 9, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, "
                        + "0, 6, 1, 0.428571, 0.25, 0, 0.15, 0.05, 0)");
            }
            SpellEngine spells = SpellEngine.alwaysHit(SpellWiring.defaults());
            SpellTemplateLoader.load(worldDb, null, spells);
            SpellEngine.SpellInfo fireball = spells.info(133);
            assertNotNull(fireball, "rows still reach the engine");
            assertEquals(0.428571f, fireball.bonusCoefficient(), 0.000001f);
            assertEquals(0.15f, fireball.attackPowerCoefficient(), 0.000001f);
            assertEquals(6, fireball.maxLevel());
            assertEquals(1, fireball.spellLevel());
            SpellEngine.SpellInfo secondEffect = spells.extraEffectsOf(133).get(0);
            assertEquals(0.25f, secondEffect.bonusCoefficient(), 0.000001f);
            assertEquals(0.05f, secondEffect.attackPowerCoefficient(), 0.000001f);
            assertTrue(SpellLosRules.ignoresLos(7164));
            assertFalse(SpellLosRules.ignoresLos(133));
        }
    }

    /**
     * AttributesEx2 is unsigned. 2147483648 (spell 128) makes JDBC getInt throw and abort the
     * catalog, so later rows such as Seal of the Crusader 21082 never load and the client
     * shows SPELL_FAILED_ERROR ("Internal error").
     */
    @Test
    void loadWhenUnsignedAttributesEx2ShouldStillLoadLaterSpells() throws Exception {
        String url = "jdbc:h2:mem:spell_template_u32_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "spell-template-u32")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE spell_template (" + tableColumns(true) + ")");
                st.execute("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                        + "128, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "
                        + "2147483648, 0, 0, 0, 0, 0, 0, 0, 0)");
                st.execute("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                        + "21082, 1, 0, 1500, 30, 25, 1, 0, 6, 6, 6, 1, 1, 1, 35, 39, 21182, 99, 9, 4, "
                        + "0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0)");
            }
            SpellEngine spells = SpellEngine.alwaysHit(SpellWiring.defaults());
            SpellTemplateLoader.load(worldDb, null, spells);
            SpellEngine.SpellInfo seal = spells.info(21082);
            assertNotNull(seal, "Seal of the Crusader must survive an earlier unsigned AttributesEx2");
            assertEquals(SpellEngine.EFFECT_APPLY_AURA, seal.effect());
            assertEquals(99, seal.aura());
            assertEquals(36, (seal.minDmg() + seal.maxDmg()) / 2);
        }
    }

    private static String tableColumns(boolean unsignedAttributesEx2) {
        String columns = COLUMNS.replace(", ", " INT, ") + " INT";
        columns = columns
                .replace("EffectBonusCoefficient1 INT", "EffectBonusCoefficient1 FLOAT")
                .replace("EffectBonusCoefficient2 INT", "EffectBonusCoefficient2 FLOAT")
                .replace("EffectBonusCoefficient3 INT", "EffectBonusCoefficient3 FLOAT")
                .replace("EffectBonusCoefficientFromAP1 INT", "EffectBonusCoefficientFromAP1 FLOAT")
                .replace("EffectBonusCoefficientFromAP2 INT", "EffectBonusCoefficientFromAP2 FLOAT")
                .replace("EffectBonusCoefficientFromAP3 INT", "EffectBonusCoefficientFromAP3 FLOAT");
        return unsignedAttributesEx2
                ? columns.replace("AttributesEx2 INT", "AttributesEx2 BIGINT")
                : columns;
    }
}
