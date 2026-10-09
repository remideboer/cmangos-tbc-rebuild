package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-247 — SPELL_AURA_ADD_CASTER_HIT_TRIGGER (111).
 * CMaNGOS SelectMagnetTarget melee/ranged path: chance → redirect to aura caster.
 */
class AuraEngineAddCasterHitTriggerTest {
    /** Intervene-style: amount 100 = always redirect physical. */
    private static final SpellEngine.SpellInfo HIT_TRIGGER = new SpellEngine.SpellInfo(
            999240, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_ADD_CASTER_HIT_TRIGGER, 0, 0, 100, 100, 0f);
    private static final SpellEngine.SpellInfo PHYSICAL = new SpellEngine.SpellInfo(
            2098, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0, 35, 10, 10, 5f);

    @Test
    void applyAuraWhenAddCasterHitTriggerShouldRegister() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_ADD_CASTER_HIT_TRIGGER));
        Player warrior = new Player();
        warrior.guid = 1L;
        warrior.setHealth(100);
        Player ally = new Player();
        ally.guid = 2L;
        ally.setHealth(100);
        eng.apply(warrior, ally, HIT_TRIGGER);
        assertTrue(ally.hasAura(999240));
        assertTrue(ally.hasCasterHitTrigger());
    }

    @Test
    void applyWhenPhysicalDamageShouldRedirectToAuraCaster() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player warrior = new Player();
        warrior.guid = 1L;
        warrior.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        warrior.setHealth(200);
        Player ally = new Player();
        ally.guid = 2L;
        ally.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        ally.setHealth(200);
        eng.apply(warrior, ally, HIT_TRIGGER);
        eng.apply(new Player(), ally, PHYSICAL);
        assertEquals(200, ally.health());
        assertEquals(190, warrior.health());
        assertFalse(ally.hasCasterHitTrigger());
    }

    @Test
    void applyWhenMagicSchoolShouldNotUseCasterHitTrigger() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player warrior = new Player();
        warrior.guid = 1L;
        warrior.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        warrior.setHealth(200);
        Player ally = new Player();
        ally.guid = 2L;
        ally.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        ally.setHealth(200);
        eng.apply(warrior, ally, HIT_TRIGGER);
        SpellEngine.SpellInfo fireball = new SpellEngine.SpellInfo(
                SpellEngine.FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 30, 10, 10, 30f);
        eng.apply(new Player(), ally, fireball);
        assertEquals(190, ally.health());
        assertEquals(200, warrior.health());
        assertTrue(ally.hasCasterHitTrigger());
    }

    @Test
    void applyWhenChanceZeroShouldNotRedirect() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player warrior = new Player();
        warrior.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        warrior.setHealth(200);
        Player ally = new Player();
        ally.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        ally.setHealth(200);
        eng.apply(warrior, ally, new SpellEngine.SpellInfo(
                999241, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_ADD_CASTER_HIT_TRIGGER, 0, 0, 0, 0, 0f));
        eng.apply(new Player(), ally, PHYSICAL);
        assertEquals(190, ally.health());
        assertEquals(200, warrior.health());
    }

    @Test
    void unapplyWhenAddCasterHitTriggerShouldClear() {
        SpellEngine eng = new SpellEngine();
        Player warrior = new Player();
        warrior.setHealth(100);
        Player ally = new Player();
        ally.setHealth(100);
        eng.apply(warrior, ally, HIT_TRIGGER);
        eng.auras().unapply(warrior, ally, HIT_TRIGGER);
        assertFalse(ally.hasCasterHitTrigger());
    }

    @Test
    void applyWhenDeadOrNullCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player warrior = new Player();
        warrior.setHealth(50);
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(warrior, dead, HIT_TRIGGER);
        assertFalse(dead.hasCasterHitTrigger());
        Creature ally = new Creature();
        ally.setHealth(50);
        eng.apply(null, ally, HIT_TRIGGER);
        assertFalse(ally.hasCasterHitTrigger());
        new AuraEngine().apply(null, HIT_TRIGGER);
        new AuraEngine().unapply(null, HIT_TRIGGER);
    }
}
