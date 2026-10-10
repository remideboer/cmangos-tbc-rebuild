package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-291 — SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE (185).
 * CMaNGOS HandleNoImmediateEffect; CalculateEffectiveMissChance GetTotalAuraModifier.
 */
class AuraEngineModAttackerRangedHitChanceTest {
    private static final SpellEngine.SpellInfo HIT = new SpellEngine.SpellInfo(
            999185, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE, 0, 0, -5, -5, 0f);

    @Test
    void applyAuraWhenAttackerRangedHitChanceShouldRaiseVictimBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, HIT);
        assertTrue(victim.hasAura(999185));
        assertEquals(-5, victim.attackerRangedHitChanceBonus());
    }

    @Test
    void unapplyWhenAttackerRangedHitChanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, HIT);
        eng.auras().unapply(victim, HIT);
        assertEquals(0, victim.attackerRangedHitChanceBonus());
    }

    @Test
    void applyWhenDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HIT);
        assertEquals(0, dead.attackerRangedHitChanceBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999292, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.attackerRangedHitChanceBonus());
        new AuraEngine().apply(null, HIT);
        new AuraEngine().unapply(null, HIT);
    }
}
