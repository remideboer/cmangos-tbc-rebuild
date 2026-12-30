package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-244 — SPELL_AURA_ADD_FLAT_MODIFIER (107).
 * CMaNGOS HandleAddModifier → Player::AddSpellMod; ApplySpellMod for SPELLMOD_COST.
 */
class AuraEngineAddFlatModifierTest {
    /** misc = SPELLMOD_COST (14), amount −10 mana. */
    private static final SpellEngine.SpellInfo FLAT_COST = new SpellEngine.SpellInfo(
            999210, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_ADD_FLAT_MODIFIER, 0, 0, -10, -10, 0f, SpellModifiers.SPELLMOD_COST);

    private static final SpellEngine.SpellInfo PAID_SPELL = new SpellEngine.SpellInfo(
            999211, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 60, 10, 10, 30f);

    @Test
    void applyAuraWhenAddFlatModifierShouldRegisterCostSpellMod() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_ADD_FLAT_MODIFIER));
        Player player = new Player();
        eng.apply(player, player, FLAT_COST);
        assertTrue(player.hasAura(999210));
        assertTrue(player.spellMods().has(SpellModifiers.SPELLMOD_COST, 999210));
        assertEquals(50, player.spellMods().apply(999211, SpellModifiers.SPELLMOD_COST, 60));
    }

    @Test
    void takePowerWhenFlatCostModShouldDebitReducedMana() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        eng.apply(player, player, FLAT_COST);
        SpellPowerCost.takePower(player, PAID_SPELL, null);
        assertEquals(50, player.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    @Test
    void unapplyWhenAddFlatModifierShouldRemoveSpellMod() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, FLAT_COST);
        eng.auras().unapply(player, FLAT_COST);
        assertFalse(player.spellMods().has(SpellModifiers.SPELLMOD_COST, 999210));
        assertEquals(60, player.spellMods().apply(999211, SpellModifiers.SPELLMOD_COST, 60));
    }

    @Test
    void applyWhenMiscOutOfRangeOrCreatureShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999212, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_ADD_FLAT_MODIFIER,
                0, 0, -10, -10, 0f, SpellModifiers.MAX_SPELLMOD));
        assertFalse(player.spellMods().has(SpellModifiers.SPELLMOD_COST, 999212));

        Creature mob = new Creature();
        eng.apply(player, mob, FLAT_COST);
        assertTrue(mob.hasAura(999210));
        new AuraEngine().apply(null, FLAT_COST);
        new AuraEngine().unapply(null, FLAT_COST);
    }
}
