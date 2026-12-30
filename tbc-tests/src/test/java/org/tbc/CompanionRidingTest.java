package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Speeds;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.training.TravelDonkey;
import org.tbc.world.world.CalmPace;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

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

    @AfterEach
    void settingsBack() {
        CalmPace.speed(Speeds.BASE_RUN_SPEED);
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

    /** TP-SL34-1041: off the animal it goes at the chosen speed of its owner, and in a fight it runs at full speed. */
    @Test
    void afterTheRideTheyGoAtTheChosenSpeed() {
        CalmPace.speed(4.75f);
        mount();
        assertTrue(p.runSpeed() > Speeds.BASE_RUN_SPEED);
        dismount();
        assertEquals(4.75f, p.runSpeed(), 0.001f);
        walk(50);
        float from = body.x;
        walk(100);
        assertTrue(body.distance2d(p) <= BESIDE, body.distance2d(p) + " yards away");
        assertEquals(47.5f, body.x - from, 3f, "ten seconds at the pace of its owner");

        mount();
        Creature foe = npc(MONSTER, 25);
        world.engage(foe, p);
        dismount();
        assertTrue(p.inCombat);
        foe.relocate(p.x + 40, p.y, p.z, 0);
        WowBuffer attack = new WowBuffer(20);
        attack.putU64(body.guid);
        attack.putU32((PetHandler.ACT_COMMAND << 24) | PetHandler.COMMAND_ATTACK);
        attack.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_PET_ACTION, attack.array());
        run(300);
        from = body.x;
        run(1_000);
        assertFalse(body.isMounted());
        assertEquals(Speeds.BASE_RUN_SPEED, body.x - from, 0.8f, "one second at full speed");
    }

    private void walk(int steps) {
        for (int i = 0; i < steps; i++) {
            p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD;
            client.heartbeat(world, p.x + p.runSpeed() / 10, p.y, p.z, 0);
            run(100);
        }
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
        body.setShapeshiftForm(FORM_BEAR);
        run(200);
        assertFalse(body.isMounted());
    }

    /** TP-SL34-946 and 948 for the most companions one player can bring: a raid of ten. */
    @Test
    void nineRideAndFightLikeOne() {
        world.companions.setRaid(world, p, true);
        for (String name : List.of("Altone", "Alttwo", "Altthree", "Altfour", "Altfive", "Altsix", "Altseven", "Alteight")) {
            world.characters.save(world.characters.create(client.session().account().id(), name, 1, 1, 0, 1, 1, 1, 1, 0,
                    world.objectMgr));
            assertEquals("Companion summoned.", world.companions.summon(world, p, name));
        }
        List<Creature> bodies = Arrays.stream(p.companions).filter(Objects::nonNull).map(Companion::worldBody).toList();
        assertEquals(9, bodies.size());
        mount();
        bodies.forEach(b -> assertEquals(TravelDonkey.MODEL, b.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID)));
        for (int i = 0; i < 100; i++) {
            p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD;
            client.heartbeat(world, p.x + p.runSpeed() / 10, p.y, p.z, 0);
            run(100);
        }
        bodies.forEach(b -> assertTrue(b.distance2d(p) <= 2 * BESIDE, b.distance2d(p) + " yards behind"));

        Creature foe = npc(MONSTER, 3);
        world.engage(foe, bodies.getLast());
        run(300);
        bodies.forEach(b -> assertFalse(b.isMounted(), "all nine fight on foot"));
        world.map(p.mapId, p.instanceId).remove(foe);
        run(8_000);
        bodies.forEach(b -> assertTrue(b.isMounted()));
        dismount();
        bodies.forEach(b -> assertFalse(b.isMounted()));
    }
}
