package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-270 — SPELL_AURA_MOD_WATER_BREATHING (155).
 * CMaNGOS HandleModWaterBreathing → GetTotalAuraMultiplier → interval multiplier.
 * Distinct from SPELL_AURA_WATER_BREATHING (82).
 */
class AuraEngineModWaterBreathingTest {
    private static final SpellEngine.SpellInfo MOD_BREATH = new SpellEngine.SpellInfo(
            999305, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_WATER_BREATHING, 0, 0, -50, -50, 0f);

    @Test
    void applyAuraWhenModWaterBreathingShouldScaleIntervalMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_WATER_BREATHING));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, MOD_BREATH);
        assertTrue(player.hasAura(999305));
        assertEquals(0.5f, player.waterBreathingIntervalMultiplier(), 0.001f);
    }

    @Test
    void unapplyWhenModWaterBreathingShouldRestoreMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, MOD_BREATH);
        eng.auras().unapply(player, MOD_BREATH);
        assertEquals(1.0f, player.waterBreathingIntervalMultiplier(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, MOD_BREATH);
        assertEquals(1.0f, dead.waterBreathingIntervalMultiplier(), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999306, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_WATER_BREATHING,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, player.waterBreathingIntervalMultiplier(), 0.001f);
        new AuraEngine().apply(null, MOD_BREATH);
        new AuraEngine().unapply(null, MOD_BREATH);
    }
}
