package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-315 — SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT (213).
 * CMaNGOS HandleNoImmediateEffect; Player::RewardRage GetTotalAuraModifier when attacker.
 */
class AuraEngineModRageFromDamageDealtTest {
    private static final SpellInfo RAGE = new SpellInfo(
            999213, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT, 0, 0, 25, 25, 0f);

    @Test
    void applyAuraWhenModRageFromDamageDealtShouldRaiseBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RAGE);
        assertTrue(player.hasAura(999213));
        assertEquals(25, player.rageGains.rageFromDamageDealtBonus());
    }

    @Test
    void unapplyWhenModRageFromDamageDealtShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RAGE);
        eng.auras().unapply(player, RAGE);
        assertEquals(0, player.rageGains.rageFromDamageDealtBonus());
    }

    @Test
    void applyWhenDeadOrZeroOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, RAGE);
        assertEquals(0, dead.rageGains.rageFromDamageDealtBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999321, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.rageGains.rageFromDamageDealtBonus());
        new AuraEngine().apply(null, RAGE);
        new AuraEngine().unapply(null, RAGE);
    }
}
