package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-254 — SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS (127).
 * CMaNGOS HandleNoImmediateEffect; victim GetTotalAuraModifier in MeleeDamageBonusDone (RANGED).
 */
class AuraEngineRangedAttackPowerAttackerBonusTest {
    private static final SpellEngine.SpellInfo RAP_BONUS = new SpellEngine.SpellInfo(
            999264, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS, 0, 0, 45, 45, 0f);

    @Test
    void applyAuraWhenRangedApAttackerBonusShouldRaiseFlat() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, RAP_BONUS);
        assertTrue(victim.hasAura(999264));
        assertEquals(45, victim.rangedAttackPowerAttackerBonus());
    }

    @Test
    void unapplyWhenRangedApAttackerBonusShouldClear() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, RAP_BONUS);
        eng.auras().unapply(victim, RAP_BONUS);
        assertEquals(0, victim.rangedAttackPowerAttackerBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, RAP_BONUS);
        assertEquals(0, dead.rangedAttackPowerAttackerBonus());

        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, new SpellEngine.SpellInfo(
                999265, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS, 0, 0, 0, 0, 0f));
        assertEquals(0, victim.rangedAttackPowerAttackerBonus());
        new AuraEngine().apply(null, RAP_BONUS);
        new AuraEngine().unapply(null, RAP_BONUS);
    }
}
