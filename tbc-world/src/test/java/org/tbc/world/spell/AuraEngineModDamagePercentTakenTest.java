package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-234 — SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN (87).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraMultiplierByMiscMask in DamageBonusTaken.
 */
class AuraEngineModDamagePercentTakenTest {
    /** +50% all schools (mask 127). */
    private static final SpellInfo TAKEN_PCT = new SpellInfo(
            999187, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, 0, 0, 50, 50, 0f, 127);

    /** −25% fire only (mask 4). */
    private static final SpellInfo FIRE_REDUCE = new SpellInfo(
            999188, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, 0, 0, -25, -25, 0f, 4);

    @Test
    void applyAuraWhenModDamagePercentTakenShouldRaiseMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, TAKEN_PCT);
        assertTrue(player.hasAura(999187));
        assertEquals(1.5f, player.damageTaken.damageTakenPctMultiplier(4), 0.001f);
        assertEquals(1.5f, player.damageTaken.damageTakenPctMultiplier(1), 0.001f);
    }

    @Test
    void dealWhenPercentTakenShouldScaleDamage() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.guid = 2L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        victim.setHealth(200);
        eng.apply(victim, victim, TAKEN_PCT);

        assertEquals(60, SchoolAbsorbs.deal(victim, 4, 40, null));
        assertEquals(140, victim.health());
    }

    @Test
    void applyWhenSchoolMismatchShouldNotContribute() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FIRE_REDUCE);
        assertEquals(1.0f, player.damageTaken.damageTakenPctMultiplier(1), 0.001f);
        assertEquals(0.75f, player.damageTaken.damageTakenPctMultiplier(4), 0.001f);
    }

    @Test
    void unapplyWhenModDamagePercentTakenShouldRestoreMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, TAKEN_PCT);
        eng.auras().unapply(player, TAKEN_PCT);
        assertEquals(1.0f, player.damageTaken.damageTakenPctMultiplier(127), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, TAKEN_PCT);
        assertEquals(1.0f, dead.damageTaken.damageTakenPctMultiplier(127), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999189, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN,
                0, 0, 0, 0, 0f, 127));
        assertEquals(1.0f, player.damageTaken.damageTakenPctMultiplier(127), 0.001f);
        eng.apply(player, player, new SpellInfo(
                999190, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN,
                0, 0, 10, 10, 0f, 0));
        assertEquals(1.0f, player.damageTaken.damageTakenPctMultiplier(127), 0.001f);
        new AuraEngine().apply(null, TAKEN_PCT);
        new AuraEngine().unapply(null, TAKEN_PCT);
    }
}
