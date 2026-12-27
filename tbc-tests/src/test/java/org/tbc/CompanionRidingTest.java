package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.training.TravelDonkey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-946 to 949: companions ride when their owner rides. docs/features/companions-riding.md */
class CompanionRidingTest extends NpcScriptFixture {
    private static final int FORM_BEAR = 5;
    private static final float BESIDE = 8;

    private Companion helper;
    private Creature body;

    @BeforeEach
    void setUp() {
        world.characters.save(world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr));
        world.addSession(client.session());
        assertEquals("Companion summoned.", world.companions.summon(world, p, "Helper"));
        helper = p.companions[0];
        body = helper.worldBody();
        run(500);
    }

    private void mount() {
        client.castSpell(world, TravelDonkey.SPELL, 1, 0);
        run(TravelDonkey.CAST_MS + 200);
        assertTrue(p.mounted);
    }

    private void dismount() {
        client.handle(world, Opcodes.CMSG_CANCEL_MOUNT_AURA, new byte[0]);
        run(200);
        assertFalse(p.mounted);
    }

    private int shown() {
        return client.valuesField(body.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID);
    }

    private boolean dismountSeen() {
        return packets(Opcodes.SMSG_DISMOUNT).stream().anyMatch(b -> new WowBuffer(b).getPackedGuid() == body.guid);
    }

    /** TP-SL34-946: on the animal of the owner, and off it together. */
    @Test
    void theyMountAndDismountWithTheirOwner() {
        assertFalse(body.isMounted());
        client.clear();
        mount();
        assertEquals(TravelDonkey.MODEL, shown());
        assertTrue((body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_MOUNT) != 0);
        client.clear();
        dismount();
        assertEquals(0, shown());
        assertTrue(dismountSeen());
        assertFalse(body.isMounted());
    }

    /** TP-SL34-947: a ride of a hundred yards does not leave them behind. */
    @Test
    void theyKeepUp() {
        mount();
        float perStep = p.runSpeed() / 10;
        for (int i = 0; i < 100; i++) {
            p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD;
            client.heartbeat(world, p.x + perStep, p.y, p.z, 0);
            run(100);
        }
        assertTrue(body.isMounted());
        assertTrue(body.distance2d(p) <= BESIDE, "beside its owner, not " + body.distance2d(p) + " yards away");
    }

    /** TP-SL34-948: who fights does it on foot, and rides again when the enemy is dead. */
    @Test
    void theyFightOnFoot() {
        mount();
        Creature foe = npc(MONSTER, 3);
        world.engage(foe, body);
        run(300);
        assertTrue(body.inCombat);
        assertFalse(body.isMounted());
        assertTrue(p.mounted, "the owner decides about its own ride");
        world.map(p.mapId, p.instanceId).remove(foe);
        run(8_000);
        assertFalse(body.inCombat);
        assertTrue(body.isMounted());
    }

    /** TP-SL34-949: on Stay it waits on foot, and a bear carries itself. */
    @Test
    void someStayOnFoot() {
        mount();
        p.pet.commandState = 0;
        run(200);
        assertFalse(body.isMounted());
        p.pet.commandState = 1;
        run(200);
        assertTrue(body.isMounted());
        helper.snapshot().setShapeshiftForm(FORM_BEAR);
        run(200);
        assertFalse(body.isMounted());
    }
}
