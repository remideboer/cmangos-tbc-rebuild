package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-217 — SPELL_AURA_SCHOOL_IMMUNITY (39).
 * CMaNGOS HandleAuraModSchoolImmunity → ApplySpellImmune(IMMUNITY_SCHOOL) + UNIT_FLAG_IMMUNE.
 */
class AuraEngineSchoolImmunityTest {
    /** Fire school mask 4 (1<<2). */
    private static final SpellInfo IMMUNE_FIRE = new SpellInfo(
            999139, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY, 0, 0, 1, 1, 0f, 4);

    @Test
    void applyAuraWhenSchoolImmunityShouldBlockSchoolAndSetImmuneFlag() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, IMMUNE_FIRE);

        assertTrue(player.hasAura(999139));
        assertTrue(player.immunities.isImmuneToSchool(4));
        assertFalse(player.immunities.isImmuneToSchool(1));
        assertEquals(Unit.UNIT_FLAG_IMMUNE,
                player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IMMUNE);
    }

    @Test
    void unapplyWhenSchoolImmunityShouldClearSchoolAndFlag() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, IMMUNE_FIRE);
        eng.auras().unapply(player, IMMUNE_FIRE);
        assertFalse(player.immunities.isImmuneToSchool(4));
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IMMUNE);
    }

    @Test
    void applyWhenDeadOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, IMMUNE_FIRE);
        assertFalse(dead.immunities.isImmuneToSchool(4));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999140, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.immunities.isImmuneToSchool(0));
        new AuraEngine().apply(null, IMMUNE_FIRE);
        new AuraEngine().unapply(null, IMMUNE_FIRE);
    }
}
