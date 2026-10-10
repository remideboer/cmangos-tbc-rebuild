package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-314 — SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT (212).
 * CMaNGOS HandleAuraModRangedAttackPowerOfStatPercent → UpdateAttackPowerAndDamage(true).
 */
class AuraEngineModRangedAttackPowerOfStatPercentTest {
    private static final int STAT_AGILITY = 1;

    private static final SpellEngine.SpellInfo RAP_OF_STAT = new SpellEngine.SpellInfo(
            999212, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT, 0, 0, 25, 25, 0f, STAT_AGILITY);

    @Test
    void applyAuraWhenRangedApOfStatPercentShouldRaiseRangedModsFromStat() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT));
        Player hunter = new Player();
        hunter.clazz = 3;
        hunter.setHealth(100);
        hunter.setInt(UpdateFields.UNIT_FIELD_STAT1, 80);
        eng.apply(hunter, hunter, RAP_OF_STAT);
        assertTrue(hunter.hasAura(999212));
        assertEquals(20, hunter.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS));
    }

    @Test
    void unapplyWhenRangedApOfStatPercentShouldClearRangedMods() {
        SpellEngine eng = new SpellEngine();
        Player hunter = new Player();
        hunter.clazz = 3;
        hunter.setHealth(100);
        hunter.setInt(UpdateFields.UNIT_FIELD_STAT1, 80);
        eng.apply(hunter, hunter, RAP_OF_STAT);
        eng.auras().unapply(hunter, RAP_OF_STAT);
        assertEquals(0, hunter.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS));
    }

    @Test
    void applyWhenWandUserOrDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player mage = new Player();
        mage.clazz = Player.CLASS_MAGE;
        mage.setHealth(100);
        mage.setInt(UpdateFields.UNIT_FIELD_STAT1, 80);
        eng.apply(mage, mage, RAP_OF_STAT);
        assertEquals(0, mage.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS));

        Player dead = new Player();
        dead.clazz = 3;
        dead.setHealth(0);
        dead.setInt(UpdateFields.UNIT_FIELD_STAT1, 80);
        eng.apply(dead, dead, RAP_OF_STAT);
        assertEquals(0, dead.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS));

        Player hunter = new Player();
        hunter.clazz = 3;
        hunter.setHealth(100);
        hunter.setInt(UpdateFields.UNIT_FIELD_STAT1, 80);
        eng.apply(hunter, hunter, new SpellEngine.SpellInfo(
                999319, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT,
                0, 0, 0, 0, 0f, STAT_AGILITY));
        eng.apply(hunter, hunter, new SpellEngine.SpellInfo(
                999320, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT,
                0, 0, 25, 25, 0f, 5));
        assertEquals(0, hunter.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS));
        new AuraEngine().apply(null, RAP_OF_STAT);
        new AuraEngine().unapply(null, RAP_OF_STAT);
    }
}
