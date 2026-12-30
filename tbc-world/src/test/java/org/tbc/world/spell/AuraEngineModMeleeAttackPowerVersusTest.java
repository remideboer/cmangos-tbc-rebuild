package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-241 — SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS (102).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscMask in MeleeDamageBonusDone.
 * Catalog 100 AURAS_VISIBLE is HandleUnused — skipped; 99/101 already filled.
 */
class AuraEngineModMeleeAttackPowerVersusTest {
    /** SharedDefines: CREATURE_TYPE_BEAST=1 → type mask bit 0 = 1. */
    private static final int BEAST_MASK = 1;
    /** CREATURE_TYPE_UNDEAD=6 → bit 5 = 32. */
    private static final int UNDEAD_MASK = 32;

    private static final SpellInfo VS_BEAST = new SpellInfo(
            999199, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS, 0, 0, 40, 40, 0f, BEAST_MASK);

    @Test
    void applyAuraWhenModMeleeApVersusShouldRaiseBonusForMaskedTypes() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, VS_BEAST);

        assertTrue(player.hasAura(999199));
        assertEquals(40, player.damageDone.meleeAttackPowerVersusBonus(BEAST_MASK));
        assertEquals(0, player.damageDone.meleeAttackPowerVersusBonus(UNDEAD_MASK));
    }

    @Test
    void unapplyWhenModMeleeApVersusShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, VS_BEAST);
        eng.auras().unapply(player, VS_BEAST);
        assertEquals(0, player.damageDone.meleeAttackPowerVersusBonus(BEAST_MASK));
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, VS_BEAST);
        assertEquals(0, dead.damageDone.meleeAttackPowerVersusBonus(BEAST_MASK));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999200, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS,
                0, 0, 0, 0, 0f, BEAST_MASK));
        assertEquals(0, player.damageDone.meleeAttackPowerVersusBonus(BEAST_MASK));
        eng.apply(player, player, new SpellInfo(
                999201, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS,
                0, 0, 10, 10, 0f, 0));
        assertEquals(0, player.damageDone.meleeAttackPowerVersusBonus(BEAST_MASK));
        new AuraEngine().apply(null, VS_BEAST);
        new AuraEngine().unapply(null, VS_BEAST);
    }
}
