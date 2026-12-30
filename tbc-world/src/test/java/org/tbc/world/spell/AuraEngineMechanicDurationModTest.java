package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-343 — SPELL_AURA_MECHANIC_DURATION_MOD (232).
 * CMaNGOS CalculateAuraDuration: duration * (100 + stackingMod) / 100.
 */
class AuraEngineMechanicDurationModTest {
    /** MECHANIC_ROOT = 7 (SharedDefines). −50% root duration. */
    private static final int MECHANIC_ROOT = 7;
    private static final SpellInfo ROOT_DUR_MINUS_50 = new SpellInfo(
            999232, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD,
            0, 0, -50, -50, 0f, MECHANIC_ROOT);

    @Test
    void applyAuraWhenMechanicDurationModShouldTrackByMechanic() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD));
        Player player = new Player();
        eng.apply(player, player, ROOT_DUR_MINUS_50);
        assertTrue(player.hasAura(999232));
        assertEquals(-50, player.resistance.mechanicDurationMod(MECHANIC_ROOT));
    }

    @Test
    void calculateAuraDurationWhenModShouldScaleDuration() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, ROOT_DUR_MINUS_50);
        assertEquals(5000, player.resistance.calculateAuraDuration(10_000, MECHANIC_ROOT));
        assertEquals(10_000, player.resistance.calculateAuraDuration(10_000, 0));
        assertEquals(0, player.resistance.calculateAuraDuration(0, MECHANIC_ROOT));
    }

    @Test
    void applyWhenStackedShouldSumMods() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, ROOT_DUR_MINUS_50);
        eng.apply(player, player, new SpellInfo(
                999233, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD,
                0, 0, -20, -20, 0f, MECHANIC_ROOT));
        assertEquals(-70, player.resistance.mechanicDurationMod(MECHANIC_ROOT));
        assertEquals(3000, player.resistance.calculateAuraDuration(10_000, MECHANIC_ROOT));
    }

    @Test
    void unapplyWhenMechanicDurationModShouldRestore() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, ROOT_DUR_MINUS_50);
        eng.auras().unapply(player, ROOT_DUR_MINUS_50);
        assertEquals(0, player.resistance.mechanicDurationMod(MECHANIC_ROOT));
        assertEquals(10_000, player.resistance.calculateAuraDuration(10_000, MECHANIC_ROOT));
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, ROOT_DUR_MINUS_50);
        Player player = new Player();
        new AuraEngine().apply(player, new SpellInfo(
                999234, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD,
                0, 0, 0, 0, 0f, MECHANIC_ROOT));
        assertEquals(0, player.resistance.mechanicDurationMod(MECHANIC_ROOT));
        new AuraEngine().apply(player, new SpellInfo(
                999235, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD,
                0, 0, -50, -50, 0f, 0));
        assertEquals(0, player.resistance.mechanicDurationMod(0));
    }
}
