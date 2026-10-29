package org.tbc.common;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AuthCrypt send mixer is mutable ({@code sendI}/{@code sendJ}). Concurrent
 * {@link AuthCrypt#encryptSend} without an external lock desyncs the 8606 peer and yields
 * garbage S2C opcodes (client handler table size {@link WorldHeader#NUM_MSG_TYPES}).
 * CMaNGOS {@code WorldSocket::SendPacket} holds {@code m_worldSocketMutex} for this reason.
 * Lab: wowme AV EIP=A000001E with EDI=0xE91F (opcode ≥ 0x424) during melee/SoR traffic.
 */
class AuthCryptConcurrentSendTest {

    @Test
    void encryptSendWhenConcurrentWithoutLockShouldDesyncPeerOpcodes() throws Exception {
        byte[] key = new byte[40];
        Arrays.fill(key, (byte) 0x42);
        boolean sawInvalid = false;
        for (int trial = 0; trial < 100 && !sawInvalid; trial++) {
            AuthCrypt server = new AuthCrypt();
            server.init(key);
            AuthCrypt client = new AuthCrypt();
            client.init(key);

            int n = 64;
            List<byte[]> cipher = java.util.Collections.synchronizedList(new ArrayList<>());
            CountDownLatch start = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                List<Future<?>> futures = new ArrayList<>();
                for (int t = 0; t < 2; t++) {
                    final int thread = t;
                    futures.add(pool.submit(() -> {
                        start.await();
                        for (int i = 0; i < n / 2; i++) {
                            int opcode = 0x1F5 + thread;
                            byte[] pkt = WorldHeader.serverPacket(opcode, new byte[]{(byte) i, (byte) thread});
                            server.encryptSend(pkt);
                            cipher.add(pkt);
                        }
                        return null;
                    }));
                }
                start.countDown();
                for (Future<?> f : futures) {
                    try {
                        f.get(5, TimeUnit.SECONDS);
                    } catch (ExecutionException e) {
                        // Concurrent sendI/sendJ can also throw mid-encrypt; that is also desync.
                        if (e.getCause() instanceof ArrayIndexOutOfBoundsException
                                || e.getCause() instanceof IndexOutOfBoundsException) {
                            sawInvalid = true;
                        } else {
                            throw e;
                        }
                    }
                }
            } finally {
                pool.shutdownNow();
            }

            int invalid = 0;
            for (byte[] pkt : cipher) {
                byte[] hdr = Arrays.copyOf(pkt, 4);
                client.decryptServerHeader(hdr);
                int size = ((hdr[0] & 0xFF) << 8) | (hdr[1] & 0xFF);
                int opcode = (hdr[2] & 0xFF) | ((hdr[3] & 0xFF) << 8);
                if (size < 2 || size > WorldHeader.MAX_SIZE || opcode >= WorldHeader.NUM_MSG_TYPES) {
                    invalid++;
                }
            }
            if (invalid > 0) {
                sawInvalid = true;
            }
        }
        assertTrue(sawInvalid,
                "expected concurrent encryptSend to desync peer (opcode >= NUM_MSG_TYPES) — lab EDI=0xE91F");
    }

    @Test
    void encryptSendWhenExternallySerializedShouldKeepPeerOpcodesValid() throws Exception {
        byte[] key = new byte[40];
        Arrays.fill(key, (byte) 0x42);
        AuthCrypt server = new AuthCrypt();
        server.init(key);
        AuthCrypt client = new AuthCrypt();
        client.init(key);

        Object sendLock = new Object();
        int n = 128;
        List<byte[]> cipher = java.util.Collections.synchronizedList(new ArrayList<>());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < 2; t++) {
                final int thread = t;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < n / 2; i++) {
                        int opcode = 0x1F5 + thread;
                        byte[] pkt = WorldHeader.serverPacket(opcode, new byte[]{(byte) i, (byte) thread});
                        synchronized (sendLock) {
                            server.encryptSend(pkt);
                            cipher.add(pkt);
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : futures) {
                f.get(5, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        for (byte[] pkt : cipher) {
            byte[] hdr = Arrays.copyOf(pkt, 4);
            client.decryptServerHeader(hdr);
            int size = ((hdr[0] & 0xFF) << 8) | (hdr[1] & 0xFF);
            int opcode = (hdr[2] & 0xFF) | ((hdr[3] & 0xFF) << 8);
            assertTrue(size >= 2 && size <= WorldHeader.MAX_SIZE, "size=" + size);
            assertTrue(opcode < WorldHeader.NUM_MSG_TYPES, "opcode=" + opcode);
        }
    }
}
