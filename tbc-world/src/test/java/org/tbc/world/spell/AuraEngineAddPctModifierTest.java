package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-245 — SPELL_AURA_ADD_PCT_MODIFIER (108).
 * CMaNGOS HandleAddModifier → SPELLMOD_PCT; ApplySpellMod (base+flat)*pct/100.
 */
class AuraEngineAddPctModifierTest {
    /** misc = SPELLMOD_COST, amount −50 → half mana cost. */
    private static final SpellEngine.SpellInfo PCT_COST = new SpellEngine.SpellInfo(
            999220, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_ADD_PCT_MODIFIER, 0, 0, -50, -50, 0f, SpellModifiers.SPELLMOD_COST);

    private static final SpellEngine.SpellInfo PAID_SPELL = new SpellEngine.SpellInfo(
            999221, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 60, 10, 10, 30f);

    @Test
    void applyAuraWhenAddPctModifierShouldScaleCost() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_ADD_PCT_MODIFIER));
        Player player = new Player();
        eng.apply(player, player, PCT_COST);
        assertTrue(player.hasAura(999220));
        assertTrue(player.spellMods().has(SpellModifiers.SPELLMOD_COST, 999220));
        assertEquals(30, player.spellMods().apply(999221, SpellModifiers.SPELLMOD_COST, 60));
    }

    @Test
    void takePowerWhenPctCostModShouldDebitScaledMana() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        eng.apply(player, player, PCT_COST);
        SpellPowerCost.takePower(player, PAID_SPELL, null);
        assertEquals(70, player.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    @Test
    void unapplyWhenAddPctModifierShouldRestoreCost() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, PCT_COST);
        eng.auras().unapply(player, PCT_COST);
        assertFalse(player.spellMods().has(SpellModifiers.SPELLMOD_COST, 999220));
        assertEquals(60, player.spellMods().apply(999221, SpellModifiers.SPELLMOD_COST, 60));
    }

    @Test
    void applyWhenMiscOutOfRangeShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999222, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_ADD_PCT_MODIFIER,
                0, 0, -50, -50, 0f, SpellModifiers.MAX_SPELLMOD));
        assertFalse(player.spellMods().has(SpellModifiers.SPELLMOD_COST, 999222));
        new AuraEngine().apply(null, PCT_COST);
        new AuraEngine().unapply(null, PCT_COST);
    }
}
