package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-302 — SPELL_AURA_MOD_XP_PCT (200).
 * CMaNGOS HandleNoImmediateEffect; Player::GiveXP GetAurasByType product.
 */
class AuraEngineModXpPctTest {
    private static final SpellInfo XP_PCT = new SpellInfo(
            999200, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_XP_PCT, 0, 0, 25, 25, 0f);

    @Test
    void applyAuraWhenModXpPctShouldRaiseBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_XP_PCT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, XP_PCT);
        assertTrue(player.hasAura(999200));
        assertEquals(25, player.experience.xpPctBonus());
    }

    @Test
    void unapplyWhenModXpPctShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, XP_PCT);
        eng.auras().unapply(player, XP_PCT);
        assertEquals(0, player.experience.xpPctBonus());
    }

    @Test
    void applyWhenDeadOrZeroOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, XP_PCT);
        assertEquals(0, dead.experience.xpPctBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999307, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_XP_PCT,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.experience.xpPctBonus());
        new AuraEngine().apply(null, XP_PCT);
        new AuraEngine().unapply(null, XP_PCT);
    }
}
