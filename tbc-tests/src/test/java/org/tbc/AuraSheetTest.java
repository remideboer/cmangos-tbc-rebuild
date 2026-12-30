package org.tbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-192: what an aura changes on a unit reaches the client. Without the byte of Stealth it refuses Sap itself. */
class AuraSheetTest extends NpcScriptFixture {
    private static final int AURA = 990_921;
    private static final int CREEP = 0x02 << 16;
    private static final int STEALTH = 0x20 << 8;

    private int seen(int field) {
        return client.valuesField(p.guid, field);
    }

    private void aura(int aura, int misc) {
        world.spells.catalog.putTemplate(AURA, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, 10, 10, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        p.spells.add(AURA);
    }

    private void leave() {
        client.clear();
        WowBuffer b = new WowBuffer(4);
        b.putU32(AURA);
        client.handle(world, Opcodes.CMSG_CANCEL_AURA, b.array());
        run(100);
    }

    @Test
    void theClientOfTheRogueKnowsWhenItIsInStealthAndWhenNoLonger() {
        aura(AuraEngine.SPELL_AURA_MOD_STEALTH, 0);
        client.castSpell(world, AURA, 1, p.guid);
        run(100);
        assertEquals(CREEP, seen(UpdateFields.UNIT_FIELD_BYTES_1) & CREEP);
        assertEquals(STEALTH, seen(UpdateFields.PLAYER_FIELD_BYTES2) & STEALTH);

        leave();
        assertEquals(0, seen(UpdateFields.UNIT_FIELD_BYTES_1) & CREEP);
        assertEquals(0, seen(UpdateFields.PLAYER_FIELD_BYTES2) & STEALTH);
    }

    /** Aura type, its number, and a field of the character sheet that it changes. */
    @ParameterizedTest
    @CsvSource({
        "13, 1, " + UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS,
        "49, 0, " + UpdateFields.PLAYER_DODGE_PERCENTAGE,
        "52, 0, " + UpdateFields.PLAYER_CRIT_PERCENTAGE,
        "57, 0, " + UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1,
        "138, 0, " + UpdateFields.UNIT_FIELD_BASEATTACKTIME,
        "189, 1, " + UpdateFields.PLAYER_FIELD_COMBAT_RATING_1})
    void aBuffChangesTheSheetAndItsEndRestoresIt(int type, int misc, int field) {
        aura(type, misc);
        int before = p.values[field];
        client.castSpell(world, AURA, 1, p.guid);
        run(100);
        assertNotEquals(before, seen(field));

        leave();
        assertEquals(before, seen(field));
    }

    /** TP-SL34-342: Player::UpdateArmor. Two armor for each point of agility, from a buff or a curse as well. */
    @ParameterizedTest
    @CsvSource({"10, 20", "-5, -10"})
    void agilityFromABuffGivesArmor(int agility, int armor) {
        world.spells.catalog.putTemplate(AURA, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 1, 0,
                agility, agility, 100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0);
        p.spells.add(AURA);
        int before = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        client.castSpell(world, AURA, 1, p.guid);
        run(100);
        assertEquals(before + armor, seen(UpdateFields.UNIT_FIELD_RESISTANCES));
        world.objectMgr.applyEquippedMelee(p);
        assertEquals(before + armor, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES), "changing gear keeps it");
        client.clear();
        UnitCommands.removeAura(world, map, p, AURA);
        run(100);
        assertEquals(before, seen(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    /** TP-SL34-343: a debuff cast at nobody ended up on the caster. */
    @Test
    void aSpellForAnEnemyWithoutOneIsRefused() {
        world.spells.catalog.putTemplate(AURA, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SILENCE, 1, 0, 1, 1,
                100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(AURA, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {6, 0, 0}, new int[3]));
        p.spells.add(AURA);
        for (long target : new long[] {0L, p.guid}) {
            client.clear();
            client.castSpell(world, AURA, 1, target);
            run(100);
            assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, client.payload(Opcodes.SMSG_CAST_RESULT)[4]);
            assertFalse(p.hasAura(AURA));
        }
        Creature foe = npc(MONSTER, 5f);
        client.castSpell(world, AURA, 1, foe.guid);
        run(100);
        assertTrue(foe.hasAura(AURA));
    }

    @Test
    void everyoneNearSeesThatAnEnemyIsSilenced() {
        WowClientDouble friend = enter(new World.Account(2, "FRIEND", new byte[40], 3, 1, "Win", "x86"), "Friend", 1);
        Creature foe = npc(MONSTER, 5f);
        friend.clear();
        aura(AuraEngine.SPELL_AURA_MOD_SILENCE, 0);
        client.castSpell(world, AURA, 1, foe.guid);
        run(100);
        assertEquals(foe.getInt(UpdateFields.UNIT_FIELD_FLAGS),
                friend.valuesField(foe.guid, UpdateFields.UNIT_FIELD_FLAGS));
    }
}
