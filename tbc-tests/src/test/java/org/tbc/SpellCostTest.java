package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellPowerCost;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-151: a spell with ManaCostPercentage, such as Fear, Blink or Bloodrage, takes that part of the base. */
class SpellCostTest extends NpcScriptFixture {
    private static final int SPELL = 99_511;
    private static final int HEALTH_POWER = -2;
    private static final int CASTER_AURASTATE = 0x14;
    private static final int SHADOW = 32;

    @BeforeEach
    void mana() {
        p.setInt(UpdateFields.UNIT_FIELD_BASE_MANA, 1_000);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 5_000);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 5_000);
        p.setInt(UpdateFields.UNIT_FIELD_BASE_HEALTH, 2_000);
        p.spells.add(SPELL);
    }

    @Test
    void thePartIsTakenFromTheBaseManaAndShown() {
        costs(0, 12, 0);
        client.castSpell(world, SPELL, 1, p.guid);
        assertEquals(4_880, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER1));
    }

    @Test
    void withoutThatManaTheClientHearsNotEnoughMana() {
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 119);
        costs(0, 12, 0);
        client.castSpell(world, SPELL, 1, p.guid);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(SpellEngine.SPELL_FAILED_NO_POWER, failure());
    }

    /** Bloodrage: 16% of the base health, and never the last of it. */
    @Test
    void aHealthCostIsTakenFromTheHealth() {
        costs(0, 16, HEALTH_POWER);
        p.setHealth(1_000);
        client.castSpell(world, SPELL, 1, p.guid);
        assertEquals(680, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(5_000, p.getInt(UpdateFields.UNIT_FIELD_POWER1));

        client.clear();
        p.setHealth(320);
        client.castSpell(world, SPELL, 2, p.guid);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(CASTER_AURASTATE, failure());
        assertEquals(320, p.health());
    }

    /** Auras lower the cost of one school: a flat part first, then a percentage. */
    @Test
    void aurasOnTheSchoolChangeTheCost() {
        p.setInt(UpdateFields.UNIT_FIELD_POWER_COST_MODIFIER + 5, -20);
        p.setFloat(UpdateFields.UNIT_FIELD_POWER_COST_MULTIPLIER + 5, -0.5f);
        assertEquals(50, SpellPowerCost.powerCost(p, info(20, 10, 0, SHADOW)));
        assertEquals(120, SpellPowerCost.powerCost(p, info(20, 10, 0, 1)));
        assertEquals(120, SpellPowerCost.powerCost(p, info(20, 10, 0, 0)));
        assertEquals(0, SpellPowerCost.powerCost(p, info(0, 0, 0, SHADOW)));
        assertEquals(20, SpellPowerCost.powerCost(null, info(20, 10, 0, SHADOW)));
        assertEquals(0, SpellPowerCost.powerCost(p, null));
    }

    /** Rage and energy have no base: the part is one of the whole bar. */
    @Test
    void aPartOfTheRageBar() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, 1_000);
        p.rageGains.setRage(300);
        costs(0, 25, 1);
        client.castSpell(world, SPELL, 1, p.guid);
        assertEquals(50, p.rageGains.rage());
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
    }

    private void costs(int flat, int percent, int power) {
        world.spells.catalog.putTemplate(SPELL, SpellEngine.EFFECT_DUMMY, 0, 1, flat, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, power);
        world.spells.catalog.putCostPercent(SPELL, percent);
        client.clear();
    }

    private static SpellInfo info(int flat, int percent, int power, int school) {
        return new SpellInfo(SPELL, SpellEngine.EFFECT_DUMMY, 0, school, flat, 0, 0, 0f)
                .withPowerType(power).withCostPercent(percent);
    }

    /** SMSG_CAST_RESULT: spell u32, reason u8. */
    private int failure() {
        return packets(Opcodes.SMSG_CAST_RESULT).getLast()[4];
    }
}
