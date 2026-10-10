package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-263 — SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE (143).
 * CMaNGOS HandleAuraModResistanceExclusive — max+/- per school bit, not additive stack.
 */
class AuraEngineModResistanceExclusiveTest {
    /** SPELL_SCHOOL_MASK_FIRE = 1 << 2. */
    private static final int FIRE_MASK = 4;
    private static final int FIRE_SCHOOL = 2;

    private static final SpellEngine.SpellInfo EXCL_30 = new SpellEngine.SpellInfo(
            999287, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE, 0, 0, 30, 30, 0f, FIRE_MASK);

    private static final SpellEngine.SpellInfo EXCL_20 = new SpellEngine.SpellInfo(
            999288, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE, 0, 0, 20, 20, 0f, FIRE_MASK);

    @Test
    void applyAuraWhenResistanceExclusiveShouldRaiseSchoolByAmount() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE));
        Player player = new Player();
        player.setHealth(100);
        int before = player.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL);
        eng.apply(player, player, EXCL_30);
        assertTrue(player.hasAura(999287));
        assertEquals(before + 30, player.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL));
    }

    @Test
    void applyWhenLowerExclusiveShouldNotStackAdditively() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        int before = player.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL);
        eng.apply(player, player, EXCL_30);
        eng.apply(player, player, EXCL_20);
        assertEquals(before + 30, player.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL));
    }

    @Test
    void unapplyWhenResistanceExclusiveShouldRestoreSchool() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        int before = player.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL);
        eng.apply(player, player, EXCL_30);
        eng.auras().unapply(player, EXCL_30);
        assertEquals(before, player.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        int before = dead.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL);
        eng.apply(dead, dead, EXCL_30);
        assertEquals(before, dead.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL));

        Player player = new Player();
        player.setHealth(100);
        int base = player.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999289, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE,
                0, 0, 0, 0, 0f, FIRE_MASK));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999290, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE,
                0, 0, 30, 30, 0f, 0));
        assertEquals(base, player.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + FIRE_SCHOOL));
        new AuraEngine().apply(null, EXCL_30);
        new AuraEngine().unapply(null, EXCL_30);
    }
}
