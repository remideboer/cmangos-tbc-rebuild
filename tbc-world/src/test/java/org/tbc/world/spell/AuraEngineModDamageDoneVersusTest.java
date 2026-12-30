package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-277 — SPELL_AURA_MOD_DAMAGE_DONE_VERSUS (168).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscMask creature type.
 */
class AuraEngineModDamageDoneVersusTest {
    /** CREATURE_TYPE_BEAST mask bit 0 → 1. */
    private static final int BEAST_MASK = 1;

    private static final SpellInfo VERSUS = new SpellInfo(
            999318, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_VERSUS, 0, 0, 40, 40, 0f, BEAST_MASK);

    @Test
    void applyAuraWhenDamageDoneVersusShouldRaiseBonusForMask() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_VERSUS));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, VERSUS);
        assertTrue(player.hasAura(999318));
        assertEquals(40, player.damageDone.damageDoneVersusBonus(BEAST_MASK));
        assertEquals(0, player.damageDone.damageDoneVersusBonus(2));
    }

    @Test
    void unapplyWhenDamageDoneVersusShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, VERSUS);
        eng.auras().unapply(player, VERSUS);
        assertEquals(0, player.damageDone.damageDoneVersusBonus(BEAST_MASK));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, VERSUS);
        assertEquals(0, dead.damageDone.damageDoneVersusBonus(BEAST_MASK));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999319, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_VERSUS,
                0, 0, 0, 0, 0f, BEAST_MASK));
        eng.apply(player, player, new SpellInfo(
                999320, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_VERSUS,
                0, 0, 40, 40, 0f, 0));
        assertEquals(0, player.damageDone.damageDoneVersusBonus(BEAST_MASK));
        new AuraEngine().apply(null, VERSUS);
        new AuraEngine().unapply(null, VERSUS);
    }
}
