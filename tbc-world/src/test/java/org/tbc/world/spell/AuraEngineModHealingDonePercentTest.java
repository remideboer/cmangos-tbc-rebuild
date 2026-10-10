package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-258 — SPELL_AURA_MOD_HEALING_DONE_PERCENT (136).
 * CMaNGOS HandleNoImmediateEffect; product (100+amount)/100 in SpellHealingBonusDone.
 */
class AuraEngineModHealingDonePercentTest {
    private static final SpellEngine.SpellInfo HEAL_DONE_PCT = new SpellEngine.SpellInfo(
            999274, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_HEALING_DONE_PERCENT, 0, 0, 25, 25, 0f);

    @Test
    void applyAuraWhenModHealingDonePercentShouldRaiseMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_HEALING_DONE_PERCENT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HEAL_DONE_PCT);
        assertTrue(player.hasAura(999274));
        assertEquals(1.25f, player.healingDonePctMultiplier(), 0.001f);
    }

    @Test
    void unapplyWhenModHealingDonePercentShouldClearMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HEAL_DONE_PCT);
        eng.auras().unapply(player, HEAL_DONE_PCT);
        assertEquals(1.0f, player.healingDonePctMultiplier(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HEAL_DONE_PCT);
        assertEquals(1.0f, dead.healingDonePctMultiplier(), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999275, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_HEALING_DONE_PERCENT,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, player.healingDonePctMultiplier(), 0.001f);
        new AuraEngine().apply(null, HEAL_DONE_PCT);
        new AuraEngine().unapply(null, HEAL_DONE_PCT);
    }
}
