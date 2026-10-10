package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-250 — SPELL_AURA_MOD_HEALING (115).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscMask in SpellBaseHealingBonusTaken.
 */
class AuraEngineModHealingTest {
    /** +40 all schools (mask 127). */
    private static final SpellEngine.SpellInfo HEALING_TAKEN = new SpellEngine.SpellInfo(
            999254, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_HEALING, 0, 0, 40, 40, 0f, 127);

    /** +15 fire only (mask 4). */
    private static final SpellEngine.SpellInfo FIRE_ONLY = new SpellEngine.SpellInfo(
            999255, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_HEALING, 0, 0, 15, 15, 0f, 4);

    @Test
    void applyAuraWhenModHealingShouldRaiseTakenBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_HEALING));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HEALING_TAKEN);
        assertTrue(player.hasAura(999254));
        assertEquals(40, player.healingTakenBonus(1));
        assertEquals(40, player.healingTakenBonus(4));
    }

    @Test
    void applyWhenSchoolMismatchShouldNotContribute() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FIRE_ONLY);
        assertEquals(0, player.healingTakenBonus(1));
        assertEquals(15, player.healingTakenBonus(4));
    }

    @Test
    void unapplyWhenModHealingShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HEALING_TAKEN);
        eng.auras().unapply(player, HEALING_TAKEN);
        assertEquals(0, player.healingTakenBonus(127));
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HEALING_TAKEN);
        assertEquals(0, dead.healingTakenBonus(127));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999256, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_HEALING,
                0, 0, 0, 0, 0f, 127));
        assertEquals(0, player.healingTakenBonus(127));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999257, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_HEALING,
                0, 0, 10, 10, 0f, 0));
        assertEquals(0, player.healingTakenBonus(127));
        new AuraEngine().apply(null, HEALING_TAKEN);
        new AuraEngine().unapply(null, HEALING_TAKEN);
    }
}
