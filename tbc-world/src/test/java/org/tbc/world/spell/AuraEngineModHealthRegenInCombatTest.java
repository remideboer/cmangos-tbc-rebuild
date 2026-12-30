package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-274 — SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT (161).
 * CMaNGOS HandleNoImmediateEffect; RegenerateHealth flat while in combat (vs aura 116 %).
 */
class AuraEngineModHealthRegenInCombatTest {
    private static final SpellInfo REGEN = new SpellInfo(
            999312, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT, 0, 0, 12, 12, 0f);

    @Test
    void applyAuraWhenHealthRegenInCombatShouldRaiseFlatBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, REGEN);
        assertTrue(player.hasAura(999312));
        assertEquals(12, player.regeneration.healthRegenInCombatBonus());
    }

    @Test
    void unapplyWhenHealthRegenInCombatShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, REGEN);
        eng.auras().unapply(player, REGEN);
        assertEquals(0, player.regeneration.healthRegenInCombatBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, REGEN);
        assertEquals(0, dead.regeneration.healthRegenInCombatBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999313, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.regeneration.healthRegenInCombatBonus());
        new AuraEngine().apply(null, REGEN);
        new AuraEngine().unapply(null, REGEN);
    }
}
