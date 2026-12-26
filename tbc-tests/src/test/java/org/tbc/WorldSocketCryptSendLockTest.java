package org.tbc;

import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.Test;
import org.tbc.common.AuthCrypt;
import org.tbc.common.WorldHeader;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.WorldSocket;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lab wowme ACCESS_VIOLATION EIP=A000001E / EDI≥NUM_MSG_TYPES during melee+SoR:
 * concurrent {@link WorldSocket#send} (world tick vs Netty PING) raced AuthCrypt encrypt
 * and desynced the client opcode stream. CMaNGOS locks {@code m_worldSocketMutex} in SendPacket.
 */
class WorldSocketCryptSendLockTest {

    @Test
    void sendWhenConcurrentFromTwoThreadsShouldKeepPeerOpcodesInRange() throws Exception {
        World world = World.inMemory();
        WorldSocket socket = new WorldSocket(world);
        EmbeddedChannel ch = new EmbeddedChannel(socket);
        try {
            // channelActive sends unencrypted SMSG_AUTH_CHALLENGE — drain before crypt traffic.
            ByteBuf challenge = ch.readOutbound();
            if (challenge != null) {
                challenge.release();
            }

            byte[] key = new byte[40];
            Arrays.fill(key, (byte) 0x7A);
            socket.initCrypt(key);

            var sessionF = WorldSocket.class.getDeclaredField("session");
            sessionF.setAccessible(true);
            WorldSession session = (WorldSession) sessionF.get(socket);

            CountDownLatch start = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                List<Future<?>> futures = new ArrayList<>();
                for (int t = 0; t < 2; t++) {
                    final int thread = t;
                    futures.add(pool.submit(() -> {
                        start.await();
                        for (int i = 0; i < 64; i++) {
                            session.send(Opcodes.SMSG_PONG, new byte[]{(byte) i, (byte) thread, 0, 0});
                        }
                        return null;
                    }));
                }
                start.countDown();
                for (Future<?> f : futures) {
                    f.get(10, TimeUnit.SECONDS);
                }
            } finally {
                pool.shutdownNow();
            }

            AuthCrypt client = new AuthCrypt();
            client.init(key);
            ch.runPendingTasks();
            int received = 0;
            ByteBuf out;
            while ((out = ch.readOutbound()) != null) {
                received++;
                try {
                    byte[] pkt = new byte[out.readableBytes()];
                    out.readBytes(pkt);
                    byte[] hdr = Arrays.copyOf(pkt, 4);
                    client.decryptServerHeader(hdr);
                    int size = ((hdr[0] & 0xFF) << 8) | (hdr[1] & 0xFF);
                    int opcode = (hdr[2] & 0xFF) | ((hdr[3] & 0xFF) << 8);
                    assertTrue(size >= 2 && size <= WorldHeader.MAX_SIZE, "bad size " + size);
                    assertTrue(opcode < WorldHeader.NUM_MSG_TYPES,
                            "desynced opcode " + opcode + " (>= NUM_MSG_TYPES) — lab crash class");
                } finally {
                    out.release();
                }
            }
            assertEquals(128, received, "every packet arrived");
        } finally {
            ch.finishAndReleaseAll();
        }
    }
}
