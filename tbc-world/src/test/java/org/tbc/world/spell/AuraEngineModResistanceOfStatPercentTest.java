package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-288 — SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT (182).
 * CMaNGOS HandleAuraModResistenceOfStatPercent → UpdateArmor (NORMAL only).
 */
class AuraEngineModResistanceOfStatPercentTest {
    private static final int SCHOOL_MASK_NORMAL = 1;
    private static final int STAT_INTELLECT = 3;

    private static final SpellEngine.SpellInfo RESIST_OF_STAT = new SpellEngine.SpellInfo(
            999182, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT, 0, 0, 25, 25, 0f, SCHOOL_MASK_NORMAL)
            .withMiscB(STAT_INTELLECT);

    @Test
    void applyAuraWhenResistanceOfStatPercentShouldRaiseArmorBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT));
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT3, 80);
        eng.apply(player, player, RESIST_OF_STAT);
        assertTrue(player.hasAura(999182));
        assertEquals(20, player.resistanceOfStatPercentArmorBonus());
    }

    @Test
    void unapplyWhenResistanceOfStatPercentShouldClearArmorBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT3, 80);
        eng.apply(player, player, RESIST_OF_STAT);
        eng.auras().unapply(player, RESIST_OF_STAT);
        assertEquals(0, player.resistanceOfStatPercentArmorBonus());
    }

    @Test
    void applyWhenNonPlayerOrDeadOrNonArmorOrInvalidShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        mob.setHealth(100);
        mob.setInt(UpdateFields.UNIT_FIELD_STAT3, 80);
        eng.apply(mob, mob, RESIST_OF_STAT);
        assertEquals(0, mob.resistanceOfStatPercentArmorBonus());

        Player dead = new Player();
        dead.setHealth(0);
        dead.setInt(UpdateFields.UNIT_FIELD_STAT3, 80);
        eng.apply(dead, dead, RESIST_OF_STAT);
        assertEquals(0, dead.resistanceOfStatPercentArmorBonus());

        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT3, 80);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999191, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT,
                0, 0, 25, 25, 0f, 2).withMiscB(STAT_INTELLECT));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999192, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT,
                0, 0, 0, 0, 0f, SCHOOL_MASK_NORMAL).withMiscB(STAT_INTELLECT));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999193, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT,
                0, 0, 25, 25, 0f, SCHOOL_MASK_NORMAL));
        assertEquals(0, player.resistanceOfStatPercentArmorBonus());
        new AuraEngine().apply(null, RESIST_OF_STAT);
        new AuraEngine().unapply(null, RESIST_OF_STAT);
    }
}
