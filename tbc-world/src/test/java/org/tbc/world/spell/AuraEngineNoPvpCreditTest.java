package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-272 — SPELL_AURA_NO_PVP_CREDIT (159).
 * CMaNGOS HandleNoImmediateEffect; Player::RewardHonor HasAuraType.
 */
class AuraEngineNoPvpCreditTest {
    private static final SpellEngine.SpellInfo NO_CREDIT = new SpellEngine.SpellInfo(
            999309, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_NO_PVP_CREDIT, 0, 0, 1, 1, 0f);

    @Test
    void applyAuraWhenNoPvpCreditShouldSetFlag() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_NO_PVP_CREDIT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, NO_CREDIT);
        assertTrue(player.hasAura(999309));
        assertTrue(player.hasNoPvpCredit());
    }

    @Test
    void unapplyWhenNoPvpCreditShouldClearFlag() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, NO_CREDIT);
        eng.auras().unapply(player, NO_CREDIT);
        assertFalse(player.hasNoPvpCredit());
    }

    @Test
    void applyWhenDeadOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, NO_CREDIT);
        assertFalse(dead.hasNoPvpCredit());
        new AuraEngine().apply(null, NO_CREDIT);
        new AuraEngine().unapply(null, NO_CREDIT);
    }
}
