package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-271 — SPELL_AURA_MOD_REPUTATION_GAIN (156).
 * CMaNGOS HandleNoImmediateEffect; Player::CalculateReputationGain GetTotalAuraModifier.
 */
class AuraEngineModReputationGainTest {
    private static final SpellInfo REP_GAIN = new SpellInfo(
            999307, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_REPUTATION_GAIN, 0, 0, 25, 25, 0f);

    @Test
    void applyAuraWhenModReputationGainShouldRaiseBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_REPUTATION_GAIN));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, REP_GAIN);
        assertTrue(player.hasAura(999307));
        assertEquals(25, player.reputationGains.reputationGainBonus());
    }

    @Test
    void unapplyWhenModReputationGainShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, REP_GAIN);
        eng.auras().unapply(player, REP_GAIN);
        assertEquals(0, player.reputationGains.reputationGainBonus());
    }

    @Test
    void applyWhenDeadOrZeroOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, REP_GAIN);
        assertEquals(0, dead.reputationGains.reputationGainBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999308, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_REPUTATION_GAIN,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.reputationGains.reputationGainBonus());
        new AuraEngine().apply(null, REP_GAIN);
        new AuraEngine().unapply(null, REP_GAIN);
    }
}
