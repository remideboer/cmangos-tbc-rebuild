package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-268 — SPELL_AURA_SPLIT_DAMAGE_FLAT (153).
 * CMaNGOS CalculateAbsorbAndResist: flat amount of remaining damage to alive aura caster.
 */
class AuraEngineSplitDamageFlatTest {
    private static final SpellInfo FLAT_SPLIT = new SpellInfo(
            999299, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_SPLIT_DAMAGE_FLAT, 0, 0, 15, 15, 0f, 127);

    @Test
    void applyAuraWhenSplitDamageFlatShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_SPLIT_DAMAGE_FLAT));
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Player target = new Player();
        target.guid = 2L;
        target.setHealth(100);
        eng.apply(caster, target, FLAT_SPLIT);
        assertTrue(target.hasAura(999299));
        assertEquals(1, target.shields.splitDamageFlats().size());
        assertEquals(15, target.shields.splitDamageFlats().get(0).amount());
        assertEquals(127, target.shields.splitDamageFlats().get(0).schoolMask());
    }

    @Test
    void dealWhenSplitDamageFlatShouldRedirectFlatToCaster() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        caster.setHealth(100);
        Player victim = new Player();
        victim.guid = 2L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        victim.setHealth(100);
        eng.apply(caster, victim, FLAT_SPLIT);

        int dealt = SchoolAbsorbs.deal(victim, 4, 40, null);

        assertEquals(25, dealt);
        assertEquals(75, victim.health());
        assertEquals(85, caster.health());
    }

    @Test
    void unapplyWhenSplitDamageFlatShouldStopSplit() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Player victim = new Player();
        victim.guid = 2L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        victim.setHealth(100);
        eng.apply(caster, victim, FLAT_SPLIT);
        eng.auras().unapply(caster, victim, FLAT_SPLIT);
        assertTrue(victim.shields.splitDamageFlats().isEmpty());
        assertEquals(40, SchoolAbsorbs.deal(victim, 4, 40, null));
        assertEquals(60, victim.health());
        assertEquals(100, caster.health());
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskOrNoCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.setHealth(100);
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(caster, dead, FLAT_SPLIT);
        assertTrue(dead.shields.splitDamageFlats().isEmpty());

        Player target = new Player();
        target.setHealth(100);
        eng.apply(caster, target, new SpellInfo(
                999300, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SPLIT_DAMAGE_FLAT,
                0, 0, 0, 0, 0f, 127));
        assertTrue(target.shields.splitDamageFlats().isEmpty());
        eng.apply(caster, target, new SpellInfo(
                999301, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SPLIT_DAMAGE_FLAT,
                0, 0, 15, 15, 0f, 0));
        assertTrue(target.shields.splitDamageFlats().isEmpty());
        eng.apply(null, target, FLAT_SPLIT);
        assertTrue(target.shields.splitDamageFlats().isEmpty());
        new AuraEngine().apply(null, null, FLAT_SPLIT);
        new AuraEngine().unapply(null, null, FLAT_SPLIT);
    }
}
