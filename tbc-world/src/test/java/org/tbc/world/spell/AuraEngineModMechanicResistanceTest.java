package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-259 — SPELL_AURA_MOD_MECHANIC_RESISTANCE (117).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscValue in MagicSpellHitResult.
 */
class AuraEngineModMechanicResistanceTest {
    /** MECHANIC_SNARE = 11 (SharedDefines). */
    private static final int MECHANIC_SNARE = 11;
    private static final int MECHANIC_STUN = 12;

    private static final SpellInfo SNARE_RESIST = new SpellInfo(
            999276, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MECHANIC_RESISTANCE, 0, 0, 25, 25, 0f, MECHANIC_SNARE);

    @Test
    void applyAuraWhenModMechanicResistanceShouldRaiseBonusForMisc() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MECHANIC_RESISTANCE));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, SNARE_RESIST);
        assertTrue(player.hasAura(999276));
        assertEquals(25, player.resistance.mechanicResistanceBonus(MECHANIC_SNARE));
        assertEquals(0, player.resistance.mechanicResistanceBonus(MECHANIC_STUN));
    }

    @Test
    void unapplyWhenModMechanicResistanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, SNARE_RESIST);
        eng.auras().unapply(player, SNARE_RESIST);
        assertEquals(0, player.resistance.mechanicResistanceBonus(MECHANIC_SNARE));
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, SNARE_RESIST);
        assertEquals(0, dead.resistance.mechanicResistanceBonus(MECHANIC_SNARE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999277, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MECHANIC_RESISTANCE,
                0, 0, 0, 0, 0f, MECHANIC_SNARE));
        assertEquals(0, player.resistance.mechanicResistanceBonus(MECHANIC_SNARE));
        eng.apply(player, player, new SpellInfo(
                999278, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MECHANIC_RESISTANCE,
                0, 0, 10, 10, 0f, 0));
        assertEquals(0, player.resistance.mechanicResistanceBonus(MECHANIC_SNARE));
        new AuraEngine().apply(null, SNARE_RESIST);
        new AuraEngine().unapply(null, SNARE_RESIST);
    }
}
