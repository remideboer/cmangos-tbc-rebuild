package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-331 — SPELL_AURA_MOD_COMBAT_RESULT_CHANCE (248).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscValue in CalculateEffective*Chance.
 */
class AuraEngineModCombatResultChanceTest {
    /** −10% dodge (misc = VICTIMSTATE_DODGE). */
    private static final SpellEngine.SpellInfo LESS_DODGE = new SpellEngine.SpellInfo(
            999248, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_COMBAT_RESULT_CHANCE,
            0, 0, -10, -10, 0f, Unit.VICTIMSTATE_DODGE);
    /** −5% parry. */
    private static final SpellEngine.SpellInfo LESS_PARRY = new SpellEngine.SpellInfo(
            999249, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_COMBAT_RESULT_CHANCE,
            0, 0, -5, -5, 0f, Unit.VICTIMSTATE_PARRY);

    @Test
    void applyAuraWhenModCombatResultChanceShouldTrackByVictimState() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_COMBAT_RESULT_CHANCE));
        Player attacker = new Player();
        eng.apply(attacker, attacker, LESS_DODGE);
        assertTrue(attacker.hasAura(999248));
        assertEquals(-10, attacker.combatResultChanceBonus(Unit.VICTIMSTATE_DODGE));
        assertEquals(0, attacker.combatResultChanceBonus(Unit.VICTIMSTATE_PARRY));
    }

    @Test
    void unapplyWhenModCombatResultChanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player attacker = new Player();
        eng.apply(attacker, attacker, LESS_DODGE);
        eng.auras().unapply(attacker, LESS_DODGE);
        assertEquals(0, attacker.combatResultChanceBonus(Unit.VICTIMSTATE_DODGE));
    }

    @Test
    void applyWhenStackedShouldSumMatchingVictimState() {
        SpellEngine eng = new SpellEngine();
        Player attacker = new Player();
        eng.apply(attacker, attacker, LESS_DODGE);
        eng.apply(attacker, attacker, LESS_PARRY);
        assertEquals(-10, attacker.combatResultChanceBonus(Unit.VICTIMSTATE_DODGE));
        assertEquals(-5, attacker.combatResultChanceBonus(Unit.VICTIMSTATE_PARRY));
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, LESS_DODGE);
        Player attacker = new Player();
        new AuraEngine().apply(attacker, new SpellEngine.SpellInfo(
                999250, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_COMBAT_RESULT_CHANCE,
                0, 0, 0, 0, 0f, Unit.VICTIMSTATE_DODGE));
        assertEquals(0, attacker.combatResultChanceBonus(Unit.VICTIMSTATE_DODGE));
    }
}
