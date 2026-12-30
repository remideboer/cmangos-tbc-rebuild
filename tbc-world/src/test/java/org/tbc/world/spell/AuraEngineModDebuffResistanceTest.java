package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-285 — SPELL_AURA_MOD_DEBUFF_RESISTANCE (178).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscValue in MagicSpellHitResult.
 */
class AuraEngineModDebuffResistanceTest {
    /** DISPEL_MAGIC = 1. */
    private static final int DISPEL_MAGIC = 1;
    private static final int DISPEL_CURSE = 2;

    private static final SpellInfo DEBUFF_RESIST = new SpellInfo(
            999178, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DEBUFF_RESISTANCE, 0, 0, 30, 30, 0f, DISPEL_MAGIC);

    @Test
    void applyAuraWhenModDebuffResistanceShouldRaiseBonusForDispelType() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DEBUFF_RESISTANCE));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, DEBUFF_RESIST);
        assertTrue(player.hasAura(999178));
        assertEquals(30, player.resistance.debuffResistanceBonus(DISPEL_MAGIC));
        assertEquals(0, player.resistance.debuffResistanceBonus(DISPEL_CURSE));
    }

    @Test
    void unapplyWhenModDebuffResistanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, DEBUFF_RESIST);
        eng.auras().unapply(player, DEBUFF_RESIST);
        assertEquals(0, player.resistance.debuffResistanceBonus(DISPEL_MAGIC));
    }

    @Test
    void applyWhenDeadOrZeroOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, DEBUFF_RESIST);
        assertEquals(0, dead.resistance.debuffResistanceBonus(DISPEL_MAGIC));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999185, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DEBUFF_RESISTANCE,
                0, 0, 0, 0, 0f, DISPEL_MAGIC));
        eng.apply(player, player, new SpellInfo(
                999186, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DEBUFF_RESISTANCE,
                0, 0, 30, 30, 0f, 0));
        assertEquals(0, player.resistance.debuffResistanceBonus(DISPEL_MAGIC));
        new AuraEngine().apply(null, DEBUFF_RESIST);
        new AuraEngine().unapply(null, DEBUFF_RESIST);
    }
}
