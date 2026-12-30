package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-232 — SPELL_AURA_SPLIT_DAMAGE_PCT (81).
 * CMaNGOS CalculateAbsorbAndResist: percent of remaining damage to alive aura caster.
 */
class AuraEngineSplitDamagePctTest {
    /** Blessing of Sacrifice–style 50% all schools (mask 127). */
    private static final SpellInfo SACRIFICE = new SpellInfo(
            6940, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_SPLIT_DAMAGE_PCT, 0, 0, 50, 50, 0f, 127);

    @Test
    void applyAuraWhenSplitDamagePctShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_SPLIT_DAMAGE_PCT));
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Player target = new Player();
        target.guid = 2L;
        target.setHealth(100);
        eng.apply(caster, target, SACRIFICE);
        assertTrue(target.hasAura(6940));
        assertEquals(1, target.shields.splitDamagePcts().size());
        assertEquals(50, target.shields.splitDamagePcts().get(0).pct());
        assertEquals(127, target.shields.splitDamagePcts().get(0).schoolMask());
    }

    @Test
    void dealWhenSplitDamagePctShouldRedirectPercentToCaster() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        caster.setHealth(100);
        Player victim = new Player();
        victim.guid = 2L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        victim.setHealth(100);
        eng.apply(caster, victim, SACRIFICE);

        int dealt = SchoolAbsorbs.deal(victim, 4, 40, null);

        assertEquals(20, dealt);
        assertEquals(80, victim.health());
        assertEquals(80, caster.health());
    }

    @Test
    void dealWhenSchoolMismatchOrDeadCasterShouldNotSplit() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Player victim = new Player();
        victim.guid = 2L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        victim.setHealth(100);
        eng.apply(caster, victim, new SpellInfo(
                6941, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SPLIT_DAMAGE_PCT,
                0, 0, 50, 50, 0f, 4));

        assertEquals(40, SchoolAbsorbs.deal(victim, 1, 40, null));
        assertEquals(60, victim.health());
        assertEquals(100, caster.health());

        victim.setHealth(100);
        eng.apply(caster, victim, SACRIFICE);
        caster.setHealth(0);
        assertEquals(40, SchoolAbsorbs.deal(victim, 4, 40, null));
        assertEquals(60, victim.health());
    }

    @Test
    void unapplyWhenSplitDamagePctShouldStopSplit() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Player victim = new Player();
        victim.guid = 2L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        victim.setHealth(100);
        eng.apply(caster, victim, SACRIFICE);
        eng.auras().unapply(caster, victim, SACRIFICE);
        assertTrue(victim.shields.splitDamagePcts().isEmpty());
        assertEquals(40, SchoolAbsorbs.deal(victim, 4, 40, null));
        assertEquals(60, victim.health());
        assertEquals(100, caster.health());
    }

    @Test
    void applyWhenDeadOrZeroPctOrMaskOrNoCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.setHealth(100);
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(caster, dead, SACRIFICE);
        assertTrue(dead.shields.splitDamagePcts().isEmpty());

        Player target = new Player();
        target.setHealth(100);
        eng.apply(caster, target, new SpellInfo(
                6942, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SPLIT_DAMAGE_PCT,
                0, 0, 0, 0, 0f, 127));
        assertTrue(target.shields.splitDamagePcts().isEmpty());
        eng.apply(caster, target, new SpellInfo(
                6943, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SPLIT_DAMAGE_PCT,
                0, 0, 50, 50, 0f, 0));
        assertTrue(target.shields.splitDamagePcts().isEmpty());
        eng.apply(null, target, SACRIFICE);
        assertTrue(target.shields.splitDamagePcts().isEmpty());
        new AuraEngine().apply(null, null, SACRIFICE);
        new AuraEngine().unapply(null, null, SACRIFICE);
    }
}
