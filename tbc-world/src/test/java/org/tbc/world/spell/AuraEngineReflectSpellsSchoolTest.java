package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-228 — SPELL_AURA_REFLECT_SPELLS_SCHOOL (74).
 * CMaNGOS HandleNoImmediateEffect; GetReflectChance += GetTotalAuraModifierByMiscMask.
 */
class AuraEngineReflectSpellsSchoolTest {
    /** Flat +40 fire (mask 4). */
    private static final SpellInfo FIRE_REFLECT = new SpellInfo(
            999174, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_REFLECT_SPELLS_SCHOOL, 0, 0, 40, 40, 0f, 4);

    /** Spell Reflection 23920 +100% all schools (aura 28). */
    private static final SpellInfo REFLECT_ALL = new SpellInfo(
            23920, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_REFLECT_SPELLS, 0, 0, 100, 100, 0f);

    @Test
    void applyAuraWhenReflectSpellsSchoolShouldRaiseChanceForMaskedSchool() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_REFLECT_SPELLS_SCHOOL));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, FIRE_REFLECT);

        assertTrue(player.hasAura(999174));
        assertEquals(40, player.answers.reflectChance(4));
        assertEquals(0, player.answers.reflectChance(1));
        assertEquals(0, player.answers.reflectChance());
    }

    @Test
    void reflectChanceWhenBaseAndSchoolShouldSum() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, REFLECT_ALL);
        eng.apply(player, player, FIRE_REFLECT);
        assertEquals(140, player.answers.reflectChance(4));
        assertEquals(100, player.answers.reflectChance(1));
        assertEquals(100, player.answers.reflectChance());
    }

    @Test
    void unapplyWhenReflectSpellsSchoolShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FIRE_REFLECT);
        eng.auras().unapply(player, FIRE_REFLECT);
        assertEquals(0, player.answers.reflectChance(4));
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, FIRE_REFLECT);
        assertEquals(0, dead.answers.reflectChance(4));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999175, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_REFLECT_SPELLS_SCHOOL,
                0, 0, 0, 0, 0f, 4));
        assertEquals(0, player.answers.reflectChance(4));
        eng.apply(player, player, new SpellInfo(
                999176, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_REFLECT_SPELLS_SCHOOL,
                0, 0, 10, 10, 0f, 0));
        assertEquals(0, player.answers.reflectChance(4));
        new AuraEngine().apply(null, FIRE_REFLECT);
        new AuraEngine().unapply(null, FIRE_REFLECT);
    }
}
