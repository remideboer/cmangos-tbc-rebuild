package org.tbc.world.session;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Characterization before Move Method of CMSG_ATTACKSWING body into {@link CombatHandler}
 * (Slice06 wire suite remains the full oracle).
 */
class CombatHandlerAttackTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @Test
    void attackSwingWhenGuidUnknownShouldSendDeadTarget() {
        World world = World.inMemory();
        Sink sink = login(world);
        sink.ops.clear();
        WowBuffer in = new WowBuffer(8);
        in.putU64(0xDEAD_BEEFL);
        CombatHandler.attackSwing(sink.session, world, in);
        assertTrue(sink.ops.contains(Opcodes.SMSG_ATTACKSWING_DEADTARGET));
    }

    private static Sink login(World world) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Atk", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.last.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
