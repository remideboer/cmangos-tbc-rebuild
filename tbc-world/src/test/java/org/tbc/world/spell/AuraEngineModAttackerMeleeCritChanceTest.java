package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-293 — SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE (187).
 * CMaNGOS HandleNoImmediateEffect; CalculateEffectiveCritChance GetTotalAuraModifier.
 */
class AuraEngineModAttackerMeleeCritChanceTest {
    private static final SpellEngine.SpellInfo CRIT = new SpellEngine.SpellInfo(
            999187, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE, 0, 0, -6, -6, 0f);

    @Test
    void applyAuraWhenAttackerMeleeCritChanceShouldRaiseVictimBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT);
        assertTrue(victim.hasAura(999187));
        assertEquals(-6, victim.attackerMeleeCritChanceBonus());
    }

    @Test
    void unapplyWhenAttackerMeleeCritChanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT);
        eng.auras().unapply(victim, CRIT);
        assertEquals(0, victim.attackerMeleeCritChanceBonus());
    }

    @Test
    void applyWhenDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, CRIT);
        assertEquals(0, dead.attackerMeleeCritChanceBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999295, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.attackerMeleeCritChanceBonus());
        new AuraEngine().apply(null, CRIT);
        new AuraEngine().unapply(null, CRIT);
    }
}
