package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-290 — SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE (184).
 * CMaNGOS HandleNoImmediateEffect; CalculateEffectiveMissChance GetTotalAuraModifier.
 */
class AuraEngineModAttackerMeleeHitChanceTest {
    private static final SpellEngine.SpellInfo HIT = new SpellEngine.SpellInfo(
            999184, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE, 0, 0, -5, -5, 0f);

    @Test
    void applyAuraWhenAttackerMeleeHitChanceShouldRaiseVictimBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, HIT);
        assertTrue(victim.hasAura(999184));
        assertEquals(-5, victim.attackerMeleeHitChanceBonus());
    }

    @Test
    void unapplyWhenAttackerMeleeHitChanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, HIT);
        eng.auras().unapply(victim, HIT);
        assertEquals(0, victim.attackerMeleeHitChanceBonus());
    }

    @Test
    void applyWhenDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HIT);
        assertEquals(0, dead.attackerMeleeHitChanceBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999291, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.attackerMeleeHitChanceBonus());
        new AuraEngine().apply(null, HIT);
        new AuraEngine().unapply(null, HIT);
    }
}
