package org.tbc.world;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** TP-DEP-003: SIGTERM ({@code docker compose stop}) keeps what a player did since the last save. */
class WorldMainStopTest {

    @Test
    void processStopShouldSaveThePlayerInTheWorld() throws Exception {
        World world = World.inMemory();
        WorldSession session = new WorldSession(new Silent(), 0x11111111);
        session.injectAccount(new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86"));
        Player created = world.characters.create(1, "Stopper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer guid = new WowBuffer(8);
        guid.putU64(created.guid);
        world.addSession(session);
        world.tick(50);
        session.handle(world, Opcodes.CMSG_PLAYER_LOGIN, guid.array());
        session.player().x += 25f;
        float walkedTo = session.player().x;

        Thread hook = WorldMain.stopHook(world);
        hook.start();
        hook.join();

        Player saved = world.characters.load(1, created.guid, world.objectMgr);
        assertEquals(walkedTo, saved.x);
        assertFalse(saved.online);
    }

    private static final class Silent implements PacketSink {
        @Override
        public void send(int opcode, byte[] payload) {
        }

        @Override
        public void close() {
        }
    }
}
