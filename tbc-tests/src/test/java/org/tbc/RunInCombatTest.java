package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * docs/features/run-in-combat.md. The client here keeps the state that the real one keeps: bit 0x100 of its movement flags,
 * changed by its own walk key and by what the server sends.
 */
class RunInCombatTest extends NpcScriptFixture {
    private static final int WALKS = MovementInfo.MOVEFLAG_WALK_MODE;
    private static final int FORWARD = MovementInfo.MOVEFLAG_FORWARD;
    private static final int LANG_ADDON = 0xFFFFFFFF;

    private int flags;
    private int seen;

    @BeforeEach
    void theWorldTicksThisPlayer() {
        world.addSession(client.session());
        run(100);
        seen = client.opcodes.size();
    }

    @AfterEach
    void settingsBack() {
        Deviation.reset();
    }

    private void send(int opcode, float yards) {
        MovementInfo m = new MovementInfo();
        m.moveFlags = flags;
        m.x = p.x + yards;
        m.y = p.y;
        m.z = p.z;
        m.o = p.o;
        WowBuffer b = new WowBuffer(64);
        m.write(b, false, 0, 0);
        client.handle(world, opcode, b.array());
        hear();
    }

    /** The walk key turns it over. */
    private void walkKey() {
        flags ^= WALKS;
        send((flags & WALKS) != 0 ? Opcodes.MSG_MOVE_SET_WALK_MODE : Opcodes.MSG_MOVE_SET_RUN_MODE, 0);
    }

    private void fight(boolean on) {
        p.inCombat = on;
        run(100);
        hear();
    }

    /** What the 8606 client does with what came in: 0x622120 sets the bit, and stops who moves; 0x622050 takes over flags and place. */
    private void hear() {
        for (; seen < client.opcodes.size(); seen++) {
            int opcode = client.opcodes.get(seen);
            WowBuffer b = new WowBuffer(client.payloads.get(seen));
            if (opcode == Opcodes.SMSG_SPLINE_MOVE_SET_RUN_MODE || opcode == Opcodes.SMSG_SPLINE_MOVE_SET_WALK_MODE) {
                assertEquals(p.guid, b.getPackedGuid());
                assertEquals(0, b.remaining());
                assertEquals(0, flags & MovementInfo.MOVEFLAG_MASK_MOVING_OR_TURN, "this one stops who moves");
                flags = opcode == Opcodes.SMSG_SPLINE_MOVE_SET_RUN_MODE ? flags & ~WALKS : flags | WALKS;
            } else if (opcode == Opcodes.MSG_MOVE_SET_RUN_MODE || opcode == Opcodes.MSG_MOVE_SET_WALK_MODE) {
                assertEquals(p.guid, b.getPackedGuid());
                MovementInfo m = MovementInfo.readC2s(b);
                assertEquals(flags ^ WALKS, m.moveFlags, "the keys that are down stay down");
                assertEquals(p.x, m.x, 0.001f, "it does not jump back");
                flags = m.moveFlags;
            }
        }
    }

    private boolean walking() {
        return (flags & WALKS) != 0;
    }

    /** TP-SL34-1188: who stands still in walk mode runs in the fight and walks after it. */
    @Test
    void whoStandsStillRunsInTheFightAndWalksAfterIt() {
        walkKey();
        run(500);
        hear();
        assertTrue(walking());
        fight(true);
        assertFalse(walking());
        assertEquals(1, packets(Opcodes.SMSG_SPLINE_MOVE_SET_RUN_MODE).size());
        run(5_000);
        fight(false);
        assertTrue(walking());
        run(5_000);
        assertEquals(1, packets(Opcodes.SMSG_SPLINE_MOVE_SET_RUN_MODE).size(), "told once");
        assertEquals(1, packets(Opcodes.SMSG_SPLINE_MOVE_SET_WALK_MODE).size(), "told once");
    }

    /** TP-SL34-1189: on the way it changes with the next step of the client, at the place where that is, with the key still down. */
    @Test
    void whoIsOnTheWayGoesOnRunning() {
        walkKey();
        flags |= FORWARD;
        send(Opcodes.MSG_MOVE_START_FORWARD, 0);
        fight(true);
        assertTrue(walking(), "it waits for the client to tell its place");
        send(Opcodes.MSG_MOVE_HEARTBEAT, 1.2f);
        assertEquals(FORWARD, flags);
        assertEquals(FORWARD, p.movement.moveFlags, "the server knows it too, for who follows");
        // The client may answer with a change of its own; that is not the walk key.
        send(Opcodes.MSG_MOVE_SET_RUN_MODE, 0.1f);
        fight(false);
        send(Opcodes.MSG_MOVE_HEARTBEAT, 3.5f);
        assertEquals(FORWARD | WALKS, flags);
        assertTrue(packets(Opcodes.SMSG_SPLINE_MOVE_SET_RUN_MODE).isEmpty());
    }

    /** TP-SL34-1190: who runs already hears nothing, and still runs after the fight. */
    @Test
    void whoRunsHearsNothing() {
        fight(true);
        send(Opcodes.MSG_MOVE_HEARTBEAT, 1);
        fight(false);
        run(1_000);
        hear();
        assertFalse(walking());
        assertNothingTold();
    }

    private void assertNothingTold() {
        for (int opcode : new int[] {Opcodes.SMSG_SPLINE_MOVE_SET_RUN_MODE, Opcodes.SMSG_SPLINE_MOVE_SET_WALK_MODE,
                Opcodes.MSG_MOVE_SET_RUN_MODE, Opcodes.MSG_MOVE_SET_WALK_MODE}) {
            assertFalse(client.saw(opcode), Opcodes.name(opcode));
        }
    }

    /** TP-SL34-1191: the walk key during the fight counts, then and after it. */
    @Test
    void theWalkKeyCountsMore() {
        walkKey();
        fight(true);
        walkKey();
        run(3_000);
        hear();
        assertTrue(walking(), "walking in the fight was asked for");
        walkKey();
        fight(false);
        run(3_000);
        hear();
        assertFalse(walking(), "and so was running");
        walkKey();
        fight(true);
        assertFalse(walking(), "the next fight starts anew");
    }

    /** TP-SL34-1192: a jump is not cut short. */
    @Test
    void itWaitsUntilAJumpIsOver() {
        walkKey();
        flags |= FORWARD | MovementInfo.MOVEFLAG_FALLING;
        send(Opcodes.MSG_MOVE_JUMP, 0);
        fight(true);
        send(Opcodes.MSG_MOVE_HEARTBEAT, 1);
        assertTrue(walking());
        flags &= ~MovementInfo.MOVEFLAG_FALLING;
        send(Opcodes.MSG_MOVE_FALL_LAND, 1);
        assertEquals(FORWARD, flags);
    }

    /** TP-SL34-1193: the setting of the world, and the checkbox in the game, which hears whether the world allows it. */
    @Test
    void bothCheckboxesCount() {
        walkKey();
        assertEquals("Allowed", checkbox("Off"));
        fight(true);
        fight(false);
        assertTrue(walking());
        assertNothingTold();
        checkbox("On");
        Deviation.RUN_IN_COMBAT.set(false);
        assertEquals("Disabled", checkbox("On"));
        fight(true);
        assertTrue(walking());
        assertNothingTold();
        fight(false);
        Deviation.RUN_IN_COMBAT.set(true);
        fight(true);
        assertFalse(walking());
    }

    private String checkbox(String state) {
        client.clear();
        seen = 0;
        WowBuffer b = new WowBuffer(64);
        b.putU32(0x07);
        b.putU32(LANG_ADDON);
        b.putCString("Hero");
        b.putCString("RunInCombat\t" + state);
        client.handle(world, Opcodes.CMSG_MESSAGECHAT, b.array());
        List<byte[]> chat = packets(Opcodes.SMSG_MESSAGECHAT);
        assertEquals(1, chat.size(), "the add-on gets one answer, and no whisper is shown");
        String text = new String(chat.get(0), StandardCharsets.ISO_8859_1);
        assertTrue(text.contains("RunInCombat\t"));
        return text.contains("RunInCombat\tAllowed") ? "Allowed" : "Disabled";
    }

    /** TP-SL34-1194: others see it run too. */
    @Test
    void whoIsNearSeesItRun() {
        WowClientDouble other = enter(new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86"), "Watcher", 1);
        other.session().player().relocate(p.x + 2, p.y, p.z, 0);
        walkKey();
        other.clear();
        fight(true);
        WowBuffer b = new WowBuffer(other.payload(Opcodes.MSG_MOVE_SET_RUN_MODE));
        assertEquals(p.guid, b.getPackedGuid());
        assertEquals(0, MovementInfo.readC2s(b).moveFlags & WALKS);
    }
}
