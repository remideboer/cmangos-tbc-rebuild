package org.tbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.combat.SheetAttackPower;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Shields;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.MeleeHitService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-138 and 140: attack power from level and stats, and shields that take white swings. */
class MeleeSheetTest extends NpcScriptFixture {
    private static final int MIGHT = 99_201;
    private static final int SHIELD = 99_202;
    private static final int MANA_SHIELD = 99_203;
    private static final int ALL_SCHOOLS = 127;
    /** Behind the icon of Battle Stance. */
    private static final int SLOT = 1;

    /** StatSystem.cpp Player::UpdateAttackPowerAndDamage at level 20 with 50 strength and 40 agility. */
    @ParameterizedTest
    @CsvSource({"1, 0, 140, 50", "2, 0, 140, 30", "3, 0, 110, 70", "4, 0, 110, 50", "5, 0, 40, 30", "7, 0, 120, 30",
        "8, 0, 40, 30", "9, 0, 40, 30", "11, 0, 140, 30", "11, 1, 180, 0", "11, 5, 140, 0", "11, 8, 140, 0",
        "6, 0, 0, 0"})
    void levelAndStatsGiveAttackPower(int clazz, int form, int melee, int ranged) {
        Player who = new Player();
        who.clazz = clazz;
        who.level = 20;
        who.setInt(UpdateFields.UNIT_FIELD_STAT0, 50);
        who.setInt(UpdateFields.UNIT_FIELD_STAT1, 40);
        who.setShapeshiftForm(form);
        SheetAttackPower.refresh(who, null);
        assertEquals(melee, who.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER));
        assertEquals(ranged, who.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER));
        assertEquals(melee, who.totalAttackPowerValue());
        assertEquals(ranged, who.totalRangedAttackPowerValue());
    }

    /** What the player sees: a swing lands for more than the weapon alone, and a strength buff raises it at once. */
    @Test
    void aStrengthBuffMakesTheNextSwingHarder() {
        Creature foe = npc(MONSTER, 2);
        float before = p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        assertTrue(before > 4f, "attack power counts after login");
        aura(MIGHT, AuraEngine.SPELL_AURA_MOD_STAT, 70, 0);
        world.spells.apply(p, p, world.spells.catalog.info(MIGHT), world.nowMs());
        run(100);
        assertEquals(29 + 140, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_ATTACK_POWER));
        float now = Float.intBitsToFloat(client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MINDAMAGE));
        assertEquals(before + 140 / 14f * p.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME) / 1000f, now, 0.01f);
        int health = foe.health();
        MeleeHitService.applyPlayerVsCreature(world, p, foe, false);
        assertEquals(Math.round(now), health - foe.health(), 1);
    }

    @Test
    void theOffHandDoesHalfAndAnEmptyOneNothing() {
        p.weaponPower.setBaseOffhandWeapon(10f, 20f, 1400);
        float power = p.totalAttackPowerValue() / 14f * 1.4f;
        assertEquals((10f + power) / 2, p.getFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE), 0.01f);
        assertEquals((20f + power) / 2, p.getFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE), 0.01f);
        p.weaponPower.setBaseOffhandWeapon(0f, 0f, 2000);
        assertEquals(0f, p.getFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE));
    }

    @Test
    void aShieldTakesTheSwingsUntilItBreaksAndThenItsIconGoes() {
        Creature foe = striker(30);
        aura(SHIELD, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 50, ALL_SCHOOLS);
        client.castSpell(world, SHIELD, 1, p.guid);
        assertEquals(SHIELD, icon());
        int health = p.health();
        client.clear();

        MeleeHitService.applyCreatureVsPlayer(world, foe, p);
        assertEquals(health, p.health());
        assertEquals(List.of(0, 30, CombatPackets.HITINFO_ABSORB), swing());
        assertTrue(shown());

        client.clear();
        MeleeHitService.applyCreatureVsPlayer(world, foe, p);
        assertEquals(health - 10, p.health(), "20 of the 30 were left");
        assertEquals(List.of(10, 20, CombatPackets.HITINFO_ABSORB), swing());
        run(100);
        assertEquals(0, icon(), "the shield is gone");
        assertFalse(shown());

        client.clear();
        MeleeHitService.applyCreatureVsPlayer(world, foe, p);
        assertEquals(List.of(30, 0, 0), swing());
    }

    /** A new shield before the old icon went must not lose its own. */
    @Test
    void aShieldCastAgainRightAfterItBrokeStays() {
        Creature foe = striker(60);
        aura(SHIELD, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 50, ALL_SCHOOLS);
        world.spells.apply(p, p, world.spells.catalog.info(SHIELD), world.nowMs());
        MeleeHitService.applyCreatureVsPlayer(world, foe, p);
        world.spells.apply(p, p, world.spells.catalog.info(SHIELD), world.nowMs());
        run(100);
        assertTrue(p.hasAura(SHIELD));
        assertTrue(shown());
        assertEquals(50, p.shields.schoolAbsorbs().stream().mapToInt(Shields.SchoolAbsorb::amount).sum());
    }

    @Test
    void manaShieldPaysWithManaAndTheClientSeesIt() {
        Creature foe = striker(30);
        aura(MANA_SHIELD, AuraEngine.SPELL_AURA_MANA_SHIELD, 100, 1);
        world.spells.apply(p, p, world.spells.catalog.info(MANA_SHIELD), world.nowMs());
        p.powerType = 0;
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 500);
        p.setPower(500);
        int health = p.health();
        MeleeHitService.applyCreatureVsPlayer(world, foe, p);
        assertEquals(health, p.health());
        assertEquals(440, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER1));
    }

    /** An enemy with a shield: the swing shows as absorbed, and it still comes for the player. */
    @Test
    void anEnemyShieldTakesTheSwingOfThePlayer() {
        Creature foe = npc(MONSTER, 2);
        aura(SHIELD, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 5_000, ALL_SCHOOLS);
        world.spells.apply(foe, foe, world.spells.catalog.info(SHIELD), world.nowMs());
        MeleeHitService.applyPlayerVsCreature(world, p, foe, false);
        assertEquals(HEALTH, foe.health());
        assertTrue(swing().get(1) > 0);
        assertTrue(foe.inCombat);
        assertEquals(p.guid, foe.victim);
    }

    private Creature striker(int damage) {
        Creature foe = npc(MONSTER, 2);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        foe.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, damage);
        foe.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, damage);
        return foe;
    }

    private void aura(int id, int aura, int amount, int misc) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        p.spells.add(id);
    }

    private int icon() {
        return client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA + SLOT);
    }

    private boolean shown() {
        for (int i = 0; i < 56; i++) {
            if (p.getInt(UpdateFields.UNIT_FIELD_AURA + i) == SHIELD) {
                return true;
            }
        }
        return false;
    }

    /** Damage, absorbed and the absorb flag of the last white swing on the wire. */
    private List<Integer> swing() {
        List<byte[]> all = packets(Opcodes.SMSG_ATTACKERSTATEUPDATE);
        WowBuffer b = new WowBuffer(all.get(all.size() - 1));
        int info = (int) b.getU32();
        b.getPackedGuid();
        b.getPackedGuid();
        int total = (int) b.getU32();
        b.getU8();
        b.getU32();
        b.getFloat();
        b.getU32();
        return List.of(total, (int) b.getU32(), info & CombatPackets.HITINFO_ABSORB);
    }
}
