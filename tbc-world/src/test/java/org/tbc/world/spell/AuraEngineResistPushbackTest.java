package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-266 — SPELL_AURA_RESIST_PUSHBACK (149).
 * CMaNGOS HandleNoImmediateEffect; Spell::Delayed GetTotalAuraModifier.
 */
class AuraEngineResistPushbackTest {
    private static final SpellInfo PUSHBACK = new SpellInfo(
            999295, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_RESIST_PUSHBACK, 0, 0, 100, 100, 0f);

    @Test
    void applyAuraWhenResistPushbackShouldRaiseBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_RESIST_PUSHBACK));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, PUSHBACK);
        assertTrue(player.hasAura(999295));
        assertEquals(100, player.resistance.resistPushbackBonus());
    }

    @Test
    void unapplyWhenResistPushbackShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, PUSHBACK);
        eng.auras().unapply(player, PUSHBACK);
        assertEquals(0, player.resistance.resistPushbackBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, PUSHBACK);
        assertEquals(0, dead.resistance.resistPushbackBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999296, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_RESIST_PUSHBACK,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.resistance.resistPushbackBonus());
        new AuraEngine().apply(null, PUSHBACK);
        new AuraEngine().unapply(null, PUSHBACK);
    }
}
