package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-273 — SPELL_AURA_MOD_AOE_AVOIDANCE (160).
 * CMaNGOS HandleNoImmediateEffect; MagicSpellHitResult GetTotalAuraModifier.
 */
class AuraEngineModAoeAvoidanceTest {
    private static final SpellEngine.SpellInfo AOE_AVOID = new SpellEngine.SpellInfo(
            999310, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_AOE_AVOIDANCE, 0, 0, 20, 20, 0f);

    @Test
    void applyAuraWhenModAoeAvoidanceShouldRaiseBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_AOE_AVOIDANCE));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, AOE_AVOID);
        assertTrue(player.hasAura(999310));
        assertEquals(20, player.aoeAvoidanceBonus());
    }

    @Test
    void unapplyWhenModAoeAvoidanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, AOE_AVOID);
        eng.auras().unapply(player, AOE_AVOID);
        assertEquals(0, player.aoeAvoidanceBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, AOE_AVOID);
        assertEquals(0, dead.aoeAvoidanceBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999311, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_AOE_AVOIDANCE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.aoeAvoidanceBonus());
        new AuraEngine().apply(null, AOE_AVOID);
        new AuraEngine().unapply(null, AOE_AVOID);
    }
}
