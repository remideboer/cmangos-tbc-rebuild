package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.training.TravelDonkey;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/travel-donkey.md: a mount for everyone from level 1, as the player sees it. */
class TravelDonkeyTest extends NpcScriptFixture {
    private static final int DONKEY = 60_002;
    private static final int MULE_WITHOUT_LOAD = 60_002;
    private static final int HORSE = 458;
    private static final int RIDING = 762;
    private static final int BAR_SLOT = 7;
    private static final int TEN_MINUTES = 600_000;
    private static final int IN_COMBAT = 0x00;
    private static final int NO_MOUNTS_ALLOWED = 0x4E;
    private static final int ONLY_ABOVE_WATER = 0x53;

    @AfterEach
    void settingBack() {
        TravelDonkey.setEnabled(true);
    }

    /** TP-SL34-940: level 1 without the riding skill: in the book, 3 seconds of casting, the donkey, 30% faster. */
    @Test
    void levelOneRidesWithoutTraining() {
        assertEquals(1, p.level);
        assertTrue(book().contains(DONKEY));
        p.skills.learnSkill(RIDING, 75, 75, 0, true);
        p.skills.unlearnSkill(RIDING);
        assertEquals(0, p.skills.skillValue(RIDING));
        client.clear();
        client.castSpell(world, DONKEY, 1, 0);
        run(2_800);
        assertFalse(p.mounted, "the cast bar is not full");
        run(400);
        assertEquals(MULE_WITHOUT_LOAD, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(9.1f, lastFloat(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE), 0.01f);
        assertTrue(p.hasAura(DONKEY), "an icon to click away");

        client.clear();
        client.handle(world, Opcodes.CMSG_CANCEL_MOUNT_AURA, new byte[0]);
        run(100);
        assertEquals(7f, lastFloat(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE), 0.01f);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertFalse(p.hasAura(DONKEY));
    }

    /** TP-SL34-941: a trained horse stays the better mount, and takes the place of the donkey. */
    @Test
    void aHorseIsFaster() {
        world.spells.catalog.putTemplate(HORSE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOUNTED, 1, 0, 2404, 2404, 0f, 0,
                0, 0, 0, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED, 60, 60, 0, 0, 0, 0,
                0, 0, 0, 0, 0);
        p.spells.add(HORSE);
        client.clear();
        client.castSpell(world, HORSE, 1, 0);
        run(100);
        assertEquals(11.2f, lastFloat(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE), 0.01f);
    }

    /** TP-SL34-942: not in a fight, not in the water, not in a dungeon, and a step ends the cast. */
    @Test
    void theRulesOfEveryMountHold() {
        client.castSpell(world, DONKEY, 1, 0);
        run(1_000);
        client.heartbeat(world, p.x + 1, p.y, p.z, p.o);
        run(4_000);
        assertFalse(p.mounted);

        world.spells.rules.mounts.putOnFootOnly(p.mapId);
        assertEquals(NO_MOUNTS_ALLOWED, refusal());
        p.movement = new MovementInfo();
        p.movement.moveFlags = MovementInfo.MOVEFLAG_SWIMMING;
        assertEquals(ONLY_ABOVE_WATER, refusal());

        Creature foe = npc(MONSTER, 2);
        world.engage(foe, p);
        run(100);
        assertTrue(p.inCombat);
        assertEquals(IN_COMBAT, refusal());
        assertFalse(p.mounted);
    }

    /** TP-SL34-943: a character that has the donkey loses it with the setting: book, bar and the ride itself. */
    @Test
    void withoutTheSettingItIsGone() {
        p.actionButtons[BAR_SLOT] = DONKEY;
        client.castSpell(world, DONKEY, 1, 0);
        run(3_200);
        assertTrue(p.mounted);
        TravelDonkey.setEnabled(false);
        relog();
        assertFalse(book().contains(DONKEY));
        assertEquals(0, p.actionButtons[BAR_SLOT]);
        assertFalse(p.hasAura(DONKEY));
        assertFalse(p.mounted);
        client.clear();
        client.castSpell(world, DONKEY, 1, 0);
        run(3_200);
        assertFalse(p.mounted, "also for a client that asks for it");
        assertTrue(p.skills.skillValue(RIDING) > 0, "ordinary riding stays as it was");

        TravelDonkey.setEnabled(true);
        relog();
        assertTrue(book().contains(DONKEY));
        assertEquals(1, p.spells.stream().filter(id -> id == DONKEY).count());
    }

    /** TP-SL34-944: who logs out on the donkey sits on it after the login, at the same speed. */
    @Test
    void theRideSurvivesALogin() {
        client.castSpell(world, DONKEY, 1, 0);
        run(3_200);
        relog();
        assertTrue(p.hasAura(DONKEY));
        assertTrue(p.mounted);
        assertEquals(MULE_WITHOUT_LOAD, p.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(9.1f, p.runSpeed(), 0.01f);
    }

    /** TP-SL34-945: standing or riding, no clock ends the ride, also not after a login. */
    @Test
    void timeAloneDoesNotEndTheRide() {
        client.castSpell(world, DONKEY, 1, 0);
        run(3_200);
        client.clear();
        run(TEN_MINUTES);
        assertTrue(p.mounted);
        assertTrue(p.hasAura(DONKEY));
        assertEquals(0, packets(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE).size(), "at the same speed");
        relog();
        run(TEN_MINUTES);
        assertTrue(p.mounted);
        assertEquals(9.1f, p.runSpeed(), 0.01f);
    }

    private void relog() {
        long guid = p.guid;
        client.session().logout(world, true);
        client = new org.tbc.bdd.WowClientDouble();
        client.connect(ACC);
        client.login(world, guid);
        p = client.session().player();
    }

    /** SMSG_INITIAL_SPELLS of the last login. */
    private List<Integer> book() {
        return book(client.payload(Opcodes.SMSG_INITIAL_SPELLS));
    }

    private static List<Integer> book(byte[] payload) {
        WowBuffer b = new WowBuffer(payload);
        b.getU8();
        List<Integer> out = new ArrayList<>();
        for (int n = b.getU16(); n > 0; n--) {
            out.add(b.getU16());
            b.getU16();
        }
        return out;
    }

    private int refusal() {
        client.clear();
        p.cooldowns.clearIf(id -> true);
        client.castSpell(world, DONKEY, 1, 0);
        WowBuffer b = new WowBuffer(client.payload(SpellEngine.opcodeCastResult()));
        assertEquals(DONKEY, b.getU32());
        return b.getU8();
    }

    private float lastFloat(int opcode) {
        byte[] last = packets(opcode).getLast();
        return org.tbc.bdd.WowClientDouble.floatle(last, last.length - 4);
    }
}
