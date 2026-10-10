package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-304 — SPELL_AURA_IGNORE_COMBAT_RESULT (202).
 * CMaNGOS HandleNoImmediateEffect; MeleeSpellHitResult CanDodge/Parry/BlockAbility misc = MeleeHitOutcome.
 */
class AuraEngineIgnoreCombatResultTest {
    /** Unit.h MELEE_HIT_DODGE — used as misc in SPELL_AURA_IGNORE_COMBAT_RESULT. */
    private static final int MELEE_HIT_DODGE = 2;

    private static final SpellEngine.SpellInfo IGNORE = new SpellEngine.SpellInfo(
            999202, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_IGNORE_COMBAT_RESULT, 0, 0, 1, 1, 0f, MELEE_HIT_DODGE);

    @Test
    void applyAuraWhenIgnoreCombatResultShouldMarkOutcomeIgnored() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_IGNORE_COMBAT_RESULT));
        Player attacker = new Player();
        attacker.setHealth(100);
        eng.apply(attacker, attacker, IGNORE);
        assertTrue(attacker.hasAura(999202));
        assertTrue(attacker.ignoresCombatResult(MELEE_HIT_DODGE));
        assertFalse(attacker.ignoresCombatResult(4));
    }

    @Test
    void unapplyWhenIgnoreCombatResultShouldClearOutcome() {
        SpellEngine eng = new SpellEngine();
        Player attacker = new Player();
        attacker.setHealth(100);
        eng.apply(attacker, attacker, IGNORE);
        eng.auras().unapply(attacker, IGNORE);
        assertFalse(attacker.ignoresCombatResult(MELEE_HIT_DODGE));
    }

    @Test
    void applyWhenDeadOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, IGNORE);
        assertFalse(dead.ignoresCombatResult(MELEE_HIT_DODGE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999308, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_IGNORE_COMBAT_RESULT,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.ignoresCombatResult(MELEE_HIT_DODGE));
        new AuraEngine().apply(null, IGNORE);
        new AuraEngine().unapply(null, IGNORE);
    }
}
