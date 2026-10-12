package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-344 — SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK (234).
 * CMaNGOS CalculateAuraDuration: min(stacking, GetMaxNegative NOT_STACK).
 */
class AuraEngineMechanicDurationModNotStackTest {
    private static final int MECHANIC_ROOT = 7;
    private static final SpellEngine.SpellInfo NOT_STACK_MINUS_40 = new SpellEngine.SpellInfo(
            999234, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK,
            0, 0, -40, -40, 0f, MECHANIC_ROOT);
    private static final SpellEngine.SpellInfo NOT_STACK_MINUS_20 = new SpellEngine.SpellInfo(
            999235, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK,
            0, 0, -20, -20, 0f, MECHANIC_ROOT);
    private static final SpellEngine.SpellInfo STACK_MINUS_50 = new SpellEngine.SpellInfo(
            999232, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD,
            0, 0, -50, -50, 0f, MECHANIC_ROOT);

    @Test
    void applyAuraWhenNotStackShouldTakeMostNegativeOnly() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK));
        Player player = new Player();
        eng.apply(player, player, NOT_STACK_MINUS_20);
        eng.apply(player, player, NOT_STACK_MINUS_40);
        assertEquals(-40, player.mechanicDurationModNotStack(MECHANIC_ROOT));
        assertEquals(6000, player.calculateAuraDuration(10_000, MECHANIC_ROOT));
    }

    @Test
    void calculateAuraDurationWhenNotStackWorseThanStackShouldPreferNotStack() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999236, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD,
                0, 0, -10, -10, 0f, MECHANIC_ROOT));
        eng.apply(player, player, NOT_STACK_MINUS_40);
        assertEquals(6000, player.calculateAuraDuration(10_000, MECHANIC_ROOT));
    }

    @Test
    void calculateAuraDurationWhenStackWorseThanNotStackShouldPreferStack() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, STACK_MINUS_50);
        eng.apply(player, player, NOT_STACK_MINUS_20);
        assertEquals(5000, player.calculateAuraDuration(10_000, MECHANIC_ROOT));
    }

    @Test
    void unapplyWhenNotStackShouldRestore() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, NOT_STACK_MINUS_40);
        eng.auras().unapply(player, NOT_STACK_MINUS_40);
        assertEquals(0, player.mechanicDurationModNotStack(MECHANIC_ROOT));
        assertEquals(10_000, player.calculateAuraDuration(10_000, MECHANIC_ROOT));
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, NOT_STACK_MINUS_40);
        Player player = new Player();
        new AuraEngine().apply(player, new SpellEngine.SpellInfo(
                999237, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK,
                0, 0, 0, 0, 0f, MECHANIC_ROOT));
        assertEquals(0, player.mechanicDurationModNotStack(MECHANIC_ROOT));
    }
}
