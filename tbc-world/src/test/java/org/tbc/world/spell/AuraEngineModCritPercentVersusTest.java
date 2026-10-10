package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-278 — SPELL_AURA_MOD_CRIT_PERCENT_VERSUS (169).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscMask creature type.
 */
class AuraEngineModCritPercentVersusTest {
    private static final int BEAST_MASK = 1;

    private static final SpellEngine.SpellInfo CRIT_VERSUS = new SpellEngine.SpellInfo(
            999321, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT_VERSUS, 0, 0, 15, 15, 0f, BEAST_MASK);

    @Test
    void applyAuraWhenCritPercentVersusShouldRaiseBonusForMask() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT_VERSUS));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, CRIT_VERSUS);
        assertTrue(player.hasAura(999321));
        assertEquals(15, player.critPercentVersusBonus(BEAST_MASK));
        assertEquals(0, player.critPercentVersusBonus(2));
    }

    @Test
    void unapplyWhenCritPercentVersusShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, CRIT_VERSUS);
        eng.auras().unapply(player, CRIT_VERSUS);
        assertEquals(0, player.critPercentVersusBonus(BEAST_MASK));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, CRIT_VERSUS);
        assertEquals(0, dead.critPercentVersusBonus(BEAST_MASK));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999322, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT_VERSUS,
                0, 0, 0, 0, 0f, BEAST_MASK));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999323, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT_VERSUS,
                0, 0, 15, 15, 0f, 0));
        assertEquals(0, player.critPercentVersusBonus(BEAST_MASK));
        new AuraEngine().apply(null, CRIT_VERSUS);
        new AuraEngine().unapply(null, CRIT_VERSUS);
    }
}
