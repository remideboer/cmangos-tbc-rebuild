package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.LoginBurst;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-129, 130: what a refresh of the equipment leaves alone, and the backlash of Shadow Word: Death. */
class AurasAndGearTest extends NpcScriptFixture {
    private static final int SUNDER = 99_301;
    private static final int DEVOTION = 99_302;
    private static final int KINGS = 99_303;
    private static final int FORTITUDE = 99_304;
    private static final int SEAL = 21084;
    private static final int DEATH = 32379;
    private static final int BACKLASH = 32409;
    private static final int ARMOR = UpdateFields.UNIT_FIELD_RESISTANCES;
    private static final int STAMINA = UpdateFields.UNIT_FIELD_STAT2;

    @BeforeEach
    void spells() {
        aura(SUNDER, AuraEngine.SPELL_AURA_MOD_RESISTANCE, -90, 1, 30_000);
        aura(DEVOTION, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 275, 1, 600_000);
        aura(KINGS, AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, 10, -1, 600_000);
        aura(FORTITUDE, AuraEngine.SPELL_AURA_MOD_STAT, 20, 2, 600_000);
    }

    /** The paladin of test 6.29: a new Seal of Righteousness made the third Sunder Armor take the rest. */
    @Test
    void aSealLeavesTheArmorOfBuffsAndDebuffs() {
        int own = p.getInt(ARMOR);
        put(DEVOTION);
        put(SUNDER);
        assertEquals(own + 185, p.getInt(ARMOR));
        LoginBurst.pushWeaponClientStats(client.session(), p, world);
        assertEquals(own + 185, p.getInt(ARMOR));
        client.castSpell(world, SEAL, 1, p.guid);
        assertEquals(own + 185, p.getInt(ARMOR));
        off(SUNDER);
        off(DEVOTION);
        assertEquals(own, p.getInt(ARMOR));
    }

    /** New gear and a level count under a percentage, and the sheet comes back exactly. */
    @Test
    void newGearCountsOnTopOfTheBuffs() {
        int[] own = p.values.clone();
        put(FORTITUDE);
        put(KINGS);
        int stamina = Math.round((own[STAMINA] + 20) * 1.1f);
        assertEquals(stamina, p.getInt(STAMINA));
        p.base(STAMINA, own[STAMINA] + 30);
        assertEquals(Math.round((own[STAMINA] + 50) * 1.1f), p.getInt(STAMINA));
        world.objectMgr.applyEquippedMelee(p);
        assertEquals(stamina, p.getInt(STAMINA));
        assertTrue(p.maxHealth() > own[UpdateFields.UNIT_FIELD_MAXHEALTH] || own[UpdateFields.UNIT_FIELD_MAXHEALTH] >= 500_000);
        off(KINGS);
        off(FORTITUDE);
        for (int i = 0; i < 5; i++) {
            assertEquals(own[UpdateFields.UNIT_FIELD_STAT0 + i], p.getInt(UpdateFields.UNIT_FIELD_STAT0 + i));
        }
    }

    /** Priest.cpp ShadowWordDeath: the priest pays a second later, unless the target died. */
    @Test
    void shadowWordDeathHurtsThePriestWhenTheTargetLives() {
        backlash();
        Creature foe = npc(MONSTER, 20);
        foe.react = 1;
        int before = p.health();
        client.castSpell(world, DEATH, 1, foe.guid);
        assertEquals(HEALTH - 40, foe.health());
        assertEquals(before, p.health(), "not at once");
        foe.combatMovement = false;
        run(1_500);
        assertEquals(1, packets(Opcodes.SMSG_PERIODICAURALOG).size());
        assertTrue(p.health() <= before - 30, "40, less what it regenerates");
        assertFalse(p.hasAura(BACKLASH));

        client.clear();
        foe.setHealth(10);
        p.cooldowns.resetGcd(133);
        client.castSpell(world, DEATH, 1, foe.guid);
        assertFalse(foe.alive());
        run(1_500);
        assertFalse(client.saw(Opcodes.SMSG_PERIODICAURALOG));
    }

    /** Power Word: Shield takes a damage-over-time tick too. */
    @Test
    void aShieldStopsTheBacklash() {
        backlash();
        aura(BUFF, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 100, 127, 60_000);
        put(BUFF);
        Creature foe = npc(MONSTER, 20);
        foe.react = 1;
        foe.combatMovement = false;
        int before = p.health();
        client.castSpell(world, DEATH, 1, foe.guid);
        run(1_500);
        assertEquals(before, p.health());
    }

    private void backlash() {
        spell(DEATH, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 40);
        p.spells.add(DEATH);
        aura(BACKLASH, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 0, 0, 1_000);
    }

    private void aura(int id, int aura, int amount, int misc, int ms) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 40f, 0, 0, 0, ms,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0,
                aura == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE ? 1_000 : 0, 0, 0);
    }

    private void put(int id) {
        world.spells.apply(p, p, world.spells.catalog.info(id), world.nowMs());
    }

    private void off(int id) {
        AuraRemoval.unapply(world.spells, p, id);
    }
}
