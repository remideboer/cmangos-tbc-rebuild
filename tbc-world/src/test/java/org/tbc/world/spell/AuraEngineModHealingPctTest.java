package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-260 — SPELL_AURA_MOD_HEALING_PCT (118).
 * CMaNGOS HandleModHealingPCT; SpellHealingBonusTaken max+/- GetMax*AuraModifier.
 */
class AuraEngineModHealingPctTest {
    private static final SpellEngine.SpellInfo HEAL_PCT = new SpellEngine.SpellInfo(
            999279, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_HEALING_PCT, 0, 0, 50, 50, 0f);

    private static final SpellEngine.SpellInfo HEAL_REDUCE = new SpellEngine.SpellInfo(
            999280, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_HEALING_PCT, 0, 0, -25, -25, 0f);

    @Test
    void applyAuraWhenModHealingPctShouldRaiseTakenMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_HEALING_PCT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HEAL_PCT);
        assertTrue(player.hasAura(999279));
        assertEquals(1.5f, player.healingTakenPctMultiplier(), 0.001f);
    }

    @Test
    void applyWhenPositiveAndNegativeShouldStackMaxOfEachSign() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HEAL_PCT);
        eng.apply(player, player, HEAL_REDUCE);
        // (100+50)/100 * (100-25)/100 = 1.5 * 0.75 = 1.125
        assertEquals(1.125f, player.healingTakenPctMultiplier(), 0.001f);
    }

    @Test
    void unapplyWhenModHealingPctShouldClearMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HEAL_PCT);
        eng.auras().unapply(player, HEAL_PCT);
        assertEquals(1.0f, player.healingTakenPctMultiplier(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HEAL_PCT);
        assertEquals(1.0f, dead.healingTakenPctMultiplier(), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999281, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_HEALING_PCT,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, player.healingTakenPctMultiplier(), 0.001f);
        new AuraEngine().apply(null, HEAL_PCT);
        new AuraEngine().unapply(null, HEAL_PCT);
    }
}
