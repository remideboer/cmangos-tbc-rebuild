package org.tbc.world.session;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Movement opcode classes extracted from WorldSession (refactoring plan cycle 2.2). */
class MovementHandlerTest {
    @Test
    void isLivingMoveOpcodeWhenBareMovementInfoShouldBeTrue() {
        assertTrue(MovementHandler.isLivingMoveOpcode(Opcodes.MSG_MOVE_HEARTBEAT));
        assertTrue(MovementHandler.isLivingMoveOpcode(Opcodes.MSG_MOVE_START_FORWARD));
        assertTrue(MovementHandler.isLivingMoveOpcode(Opcodes.MSG_MOVE_START_DESCEND));
    }

    @Test
    void isLivingMoveOpcodeWhenAckOrNonMovementShouldBeFalse() {
        assertFalse(MovementHandler.isLivingMoveOpcode(Opcodes.CMSG_FORCE_MOVE_ROOT_ACK));
        assertFalse(MovementHandler.isLivingMoveOpcode(Opcodes.CMSG_CAST_SPELL));
    }

    @Test
    void isForceSpeedChangeAckShouldCoverAllEightSpeedAcks() {
        assertTrue(MovementHandler.isForceSpeedChangeAck(Opcodes.CMSG_FORCE_RUN_SPEED_CHANGE_ACK));
        assertTrue(MovementHandler.isForceSpeedChangeAck(Opcodes.CMSG_FORCE_FLIGHT_BACK_SPEED_CHANGE_ACK));
        assertFalse(MovementHandler.isForceSpeedChangeAck(Opcodes.CMSG_FORCE_MOVE_ROOT_ACK));
    }

    @Test
    void registerShouldCoverExactlyTheSingletonMovementOpcodes() {
        OpcodeTable t = new OpcodeTable();
        MovementHandler.register(t);
        assertEquals(Set.of(
                Opcodes.MSG_MOVE_TELEPORT_ACK, Opcodes.CMSG_FORCE_MOVE_ROOT_ACK, Opcodes.CMSG_FORCE_MOVE_UNROOT_ACK,
                Opcodes.CMSG_MOVE_SPLINE_DONE, Opcodes.CMSG_MOVE_TIME_SKIPPED, Opcodes.CMSG_MOVE_FALL_RESET,
                Opcodes.CMSG_MOVE_SET_FLY, Opcodes.CMSG_MOVE_CHNG_TRANSPORT, Opcodes.CMSG_MOVE_KNOCK_BACK_ACK,
                Opcodes.CMSG_MOVE_HOVER_ACK, Opcodes.CMSG_MOVE_WATER_WALK_ACK, Opcodes.CMSG_MOVE_FEATHER_FALL_ACK,
                Opcodes.CMSG_MOVE_NOT_ACTIVE_MOVER), t.opcodes());
    }

    @Test
    void moveWhenTwoObserversShouldShareOneEchoBuffer() {
        World world = World.inMemory();
        Account acc = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
        RefSink left = new RefSink();
        RefSink right = new RefSink();
        WorldSession moverS = session(acc, new RefSink());
        WorldSession leftS = session(acc, left);
        WorldSession rightS = session(acc, right);
        Player mover = world.characters.create(acc.id(), "Mover", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        Player a = world.characters.create(acc.id(), "Left", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        Player b = world.characters.create(acc.id(), "Right", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        moverS.enterWorld(world, mover);
        leftS.enterWorld(world, a);
        rightS.enterWorld(world, b);
        stand(world, mover, 0f);
        stand(world, a, 1f);
        stand(world, b, 2f);
        left.heartbeats.clear();
        right.heartbeats.clear();
        WowBuffer hb = new WowBuffer(32);
        hb.putU32(0);
        hb.putU8(0);
        hb.putU32(1);
        hb.putFloat(0f);
        hb.putFloat(0f);
        hb.putFloat(0f);
        hb.putFloat(0f);
        hb.putU32(0);
        MovementHandler.move(moverS, world, Opcodes.MSG_MOVE_HEARTBEAT, new WowBuffer(hb.array()), false);
        assertEquals(1, left.heartbeats.size());
        assertEquals(1, right.heartbeats.size());
        assertSame(left.heartbeats.get(0), right.heartbeats.get(0));
    }

    private static WorldSession session(Account acc, PacketSink sink) {
        WorldSession s = new WorldSession(sink, acc.id());
        s.injectAccount(acc);
        return s;
    }

    private static void stand(World world, Player p, float x) {
        float ox = p.x;
        float oy = p.y;
        p.relocate(x, 0f, p.z, p.o);
        world.map(p.mapId, p.instanceId).reindex(p, ox, oy);
    }

    private static final class RefSink implements PacketSink {
        final List<byte[]> heartbeats = new ArrayList<>();

        @Override
        public void send(int opcode, byte[] payload) {
            if (opcode == Opcodes.MSG_MOVE_HEARTBEAT) {
                heartbeats.add(payload);
            }
        }

        @Override
        public void close() {
        }
    }
}
