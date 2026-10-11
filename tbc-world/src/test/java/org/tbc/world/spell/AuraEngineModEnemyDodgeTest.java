package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-333 — SPELL_AURA_MOD_ENEMY_DODGE (251).
 * CMaNGOS HandleNULL; GetTotalAuraModifier in CalculateEffectiveDodgeChance.
 */
class AuraEngineModEnemyDodgeTest {
    private static final SpellEngine.SpellInfo LESS_DODGE = new SpellEngine.SpellInfo(
            999251, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ENEMY_DODGE,
            0, 0, -5, -5, 0f);

    @Test
    void applyAuraWhenModEnemyDodgeShouldTrackBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ENEMY_DODGE));
        Player attacker = new Player();
        eng.apply(attacker, attacker, LESS_DODGE);
        assertTrue(attacker.hasAura(999251));
        assertEquals(-5, attacker.enemyDodgeBonus());
    }

    @Test
    void unapplyWhenModEnemyDodgeShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player attacker = new Player();
        eng.apply(attacker, attacker, LESS_DODGE);
        eng.auras().unapply(attacker, LESS_DODGE);
        assertEquals(0, attacker.enemyDodgeBonus());
    }

    @Test
    void applyWhenStackedShouldSum() {
        SpellEngine eng = new SpellEngine();
        Player attacker = new Player();
        eng.apply(attacker, attacker, LESS_DODGE);
        eng.apply(attacker, attacker, new SpellEngine.SpellInfo(
                999252, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ENEMY_DODGE,
                0, 0, -3, -3, 0f));
        assertEquals(-8, attacker.enemyDodgeBonus());
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, LESS_DODGE);
        Player attacker = new Player();
        new AuraEngine().apply(attacker, new SpellEngine.SpellInfo(
                999253, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ENEMY_DODGE,
                0, 0, 0, 0, 0f));
        assertEquals(0, attacker.enemyDodgeBonus());
    }
}
