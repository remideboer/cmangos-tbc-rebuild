package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-256 — SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS (131).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscMask in MeleeDamageBonusDone (RANGED).
 */
class AuraEngineModRangedAttackPowerVersusTest {
    private static final int BEAST_MASK = 1;
    private static final int UNDEAD_MASK = 32;

    private static final SpellInfo VS_BEAST = new SpellInfo(
            999268, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS, 0, 0, 55, 55, 0f, BEAST_MASK);

    @Test
    void applyAuraWhenModRangedApVersusShouldRaiseBonusForMaskedTypes() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, VS_BEAST);
        assertTrue(player.hasAura(999268));
        assertEquals(55, player.damageDone.rangedAttackPowerVersusBonus(BEAST_MASK));
        assertEquals(0, player.damageDone.rangedAttackPowerVersusBonus(UNDEAD_MASK));
    }

    @Test
    void unapplyWhenModRangedApVersusShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, VS_BEAST);
        eng.auras().unapply(player, VS_BEAST);
        assertEquals(0, player.damageDone.rangedAttackPowerVersusBonus(BEAST_MASK));
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, VS_BEAST);
        assertEquals(0, dead.damageDone.rangedAttackPowerVersusBonus(BEAST_MASK));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999269, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS,
                0, 0, 0, 0, 0f, BEAST_MASK));
        assertEquals(0, player.damageDone.rangedAttackPowerVersusBonus(BEAST_MASK));
        eng.apply(player, player, new SpellInfo(
                999270, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS,
                0, 0, 10, 10, 0f, 0));
        assertEquals(0, player.damageDone.rangedAttackPowerVersusBonus(BEAST_MASK));
        new AuraEngine().apply(null, VS_BEAST);
        new AuraEngine().unapply(null, VS_BEAST);
    }
}
