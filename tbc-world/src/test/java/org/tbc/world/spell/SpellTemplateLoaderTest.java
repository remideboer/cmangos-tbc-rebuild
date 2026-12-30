package org.tbc.world.spell;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.TestWorldDb;
import org.tbc.world.map.GameMap;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Map;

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
            + "EffectMiscValue1, EffectMiscValue2, EffectMiscValue3, ProcFlags, EffectTriggerSpell1, "
            + "EffectTriggerSpell2, EffectTriggerSpell3, SchoolMask, "
            + "AttributesEx2, MaxLevel, SpellLevel, EffectBonusCoefficient1, EffectBonusCoefficient2, "
            + "EffectBonusCoefficient3, EffectBonusCoefficientFromAP1, EffectBonusCoefficientFromAP2, "
            + "EffectBonusCoefficientFromAP3, AttributesEx, EffectPointsPerComboPoint1, SpellFamilyFlags, "
            + "EffectImplicitTargetA1, EffectImplicitTargetA2, EffectImplicitTargetA3";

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
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                    + "7164, 1, 0, 0, 0, 0, 1, 0, 2, 0, 0, 1, 0, 0, 9, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, "
                    + SpellLosRules.ATTR_EX2_IGNORE_LOS + ", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)");
            db.run("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                    + "133, 1, 0, 0, 0, 0, 1, 0, 2, 2, 0, 1, 1, 0, 9, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, "
                    + "0, 6, 1, 0.428571, 0.25, 0, 0.15, 0.05, 0, 0, 0, 0, 0, 0, 0)");
            SpellEngine spells = SpellEngine.alwaysHit(SpellWiring.defaults());
            SpellTemplateLoader.load(db.read(), null, spells);
            SpellInfo fireball = spells.catalog.info(133);
            assertNotNull(fireball, "rows still reach the engine");
            assertEquals(0.428571f, fireball.bonusCoefficient(), 0.000001f);
            assertEquals(0.15f, fireball.attackPowerCoefficient(), 0.000001f);
            assertEquals(6, fireball.maxLevel());
            assertEquals(1, fireball.spellLevel());
            SpellInfo secondEffect = spells.catalog.extraEffectsOf(133).get(0);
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
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                    + "128, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "
                    + "2147483648, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)");
            db.run("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                    + "21082, 1, 0, 1500, 30, 25, 1, 0, 6, 6, 6, 1, 1, 1, 35, 39, 21182, 99, 9, 4, "
                    + "0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)");
            SpellEngine spells = SpellEngine.alwaysHit(SpellWiring.defaults());
            SpellTemplateLoader.load(db.read(), null, spells);
            SpellInfo seal = spells.catalog.info(21082);
            assertNotNull(seal, "Seal of the Crusader must survive an earlier unsigned AttributesEx2");
            assertEquals(SpellEngine.EFFECT_APPLY_AURA, seal.effect());
            assertEquals(99, seal.aura());
            assertEquals(36, (seal.minDmg() + seal.maxDmg()) / 2);
        }
    }

    /** The own row of a spell beats the row of rank 1; ranks without a row take that of rank 1. */
    @Test
    void healThreatWhenRanksShareARowShouldFollowSpellChain() throws Exception {
        SpellRules rules = new SpellRules();
        HealThreat threat = rules.healThreat;
        float[] raised = new float[1];
        threat.assist = (healer, healed, amount) -> raised[0] = amount;
        try (TestWorldDb db = new TestWorldDb()) {
            db.spells("Id, AttributesEx", "(635, 0)", "(639, 0)", "(28880, 1024)");
            db.run("INSERT INTO spell_threat VALUES (635, 0, 0.5, 0), (647, 0, 0.25, 0)");
            db.run("INSERT INTO spell_chain (spell_id, first_spell) VALUES (635, 635), (639, 635), (647, 635)");
            GameData data = db.read();
            rules.threats.load(data);
            threat.load(data.spells());
            assertEquals(50f, raisedBy(threat, raised, 635));
            assertEquals(50f, raisedBy(threat, raised, 639));
            assertEquals(25f, raisedBy(threat, raised, 647));
            assertEquals(100f, raisedBy(threat, raised, 2050));
            assertEquals(-1f, raisedBy(threat, raised, 28880), "SPELL_ATTR_EX_NO_THREAT");
        }
    }

    private static float raisedBy(HealThreat threat, float[] raised, int spell) {
        Player hurt = new Player();
        hurt.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        hurt.setHealth(100);
        raised[0] = -1f;
        threat.land(hurt, hurt, 200, false,
                new SpellInfo(spell, SpellEngine.EFFECT_HEAL, 0, 2, 0, 200, 200, 0f));
        return raised[0];
    }

    /**
     * A spell_template finisher (not the built-in seed shape) must require points,
     * add EffectPointsPerComboPoint, and put a duration finisher's caster aura on the rogue.
     */
    @Test
    void loadWhenFinisherColumnsPresentShouldScaleDamageAndSliceAndDice() throws Exception {
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                    + "5171, 1, 0, 0, 185, 0, 1, 0, 3, 6, 0, 1, 1, 0, 0, 29, 0, 0, 138, 0, "
                    + "0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "
                    + "4195328, 0, 0, 6, 1, 0)");
            db.run("INSERT INTO spell_template (" + COLUMNS + ") VALUES ("
                    + "88001, 1, 0, 0, 0, 0, 1, 0, 2, 0, 0, 5, 0, 0, 0, 0, 0, 0, 0, 0, "
                    + "0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "
                    + "1049088, 5, 8519680, 6, 0, 0)");
            SpellEngine spells = SpellEngine.alwaysHit();
            SpellTemplateLoader.load(db.read(), null, spells);
            Player rogue = new Player();
            rogue.setHealth(100);
            rogue.guid = 3L;
            rogue.clazz = Player.CLASS_ROGUE;
            rogue.spells.add(5171);
            rogue.spells.add(88001);
            GameMap map = new GameMap(0, 0);
            map.add(rogue);
            Creature mob = new Creature();
            mob.guid = 9L;
            mob.setHealth(1_000);
            map.add(mob);
            rogue.combo.addComboPoints(mob, 5);
            assertTrue(spells.cast(rogue, map, 0, 5171, 1, unitTarget(mob.guid), (op, payload) -> { }));
            Unit.Aura haste = null;
            for (Unit.Aura aura : rogue.auras) {
                if (aura.spellId() == 5171) {
                    haste = aura;
                }
            }
            assertNotNull(haste);
            assertEquals(21_000, haste.durationMs());
            assertTrue(mob.auras.stream().noneMatch(a -> a.spellId() == 5171));
            assertFalse(spells.cast(rogue, map, 1_500, 88001, 1, unitTarget(mob.guid), (op, payload) -> { }));
            rogue.combo.addComboPoints(mob, 2);
            int before = mob.health();
            assertTrue(spells.cast(rogue, map, 3_000, 88001, 1, unitTarget(mob.guid), (op, payload) -> { }));
            assertEquals(13, before - mob.health());
        }
    }

    /** Bloodrage: effect 64 names its spell in EffectTriggerSpell, and the cost is a part of the base health. */
    @Test
    void loadWhenASpellTriggersAnotherShouldKeepItsIdAndCostPercentage() throws Exception {
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("INSERT INTO spell_template (Id, Effect1, EffectMiscValue1, Effect2, EffectMiscValue2, "
                    + "EffectTriggerSpell2, ManaCostPercentage, powerType) VALUES (2687, 30, 1, 64, 0, 29131, 16, -2)");
            // Ritual of Summoning.
            db.run("INSERT INTO spell_template (Id, Effect1, EffectTriggerSpell1) VALUES (698, 151, 46546)");
            SpellEngine spells = SpellEngine.alwaysHit();
            SpellTemplateLoader.load(db.read(), null, spells);
            assertEquals(1, spells.catalog.info(2687).misc());
            assertEquals(29131, spells.catalog.extraEffectsOf(2687).getFirst().misc());
            assertEquals(46546, spells.catalog.info(698).misc());
            assertEquals(16, spells.catalog.info(2687).costPercent());
            assertEquals(-2, spells.catalog.info(2687).powerType());
        }
    }

    /** TP-SL34-505: what a spell makes stands in EffectItemType: Conjure Water, a recipe, and the shard of Drain Soul. */
    @Test
    void loadWhenASpellMakesAnItemShouldKeepTheEntryOfTheItem() throws Exception {
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("INSERT INTO spell_template (Id, Effect1, EffectApplyAuraName1, EffectMiscValue1, EffectItemType1) "
                    + "VALUES (5504, 24, 0, 0, 5350), (1120, 6, 86, 0, 6265), (21180, 34, 0, 0, 17223), "
                    + "(11189, 6, 108, 8, 256)");
            SpellEngine spells = SpellEngine.alwaysHit();
            SpellTemplateLoader.load(db.read(), null, spells);
            assertEquals(5350, spells.catalog.info(5504).misc());
            assertEquals(6265, spells.catalog.info(1120).misc());
            assertEquals(17223, spells.catalog.info(21180).misc());
            assertEquals(8, spells.catalog.info(11189).misc(), "a mask of spells is no item");
        }
    }

    private static WowBuffer unitTarget(long guid) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(guid);
        return b;
    }

}
