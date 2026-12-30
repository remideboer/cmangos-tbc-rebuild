package org.tbc;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Codes;
import org.tbc.common.Sha1;
import org.tbc.common.Srp6;
import org.tbc.common.WorldHeader;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.AddonInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.net.wow8606.WorldSocket;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.Deflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL04-016 leftover C2S (one method per opcode) and TP-SL04-017 emote.
 */
class Slice04MiscOpcodesTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");

    /**
     * CMSG_PLAYED_TIME → SMSG_PLAYED_TIME total+level u32 (HandlePlayedTime).
     * A new character has both clocks at 0.
     */
    @Test
    void tpSl04PlayedTime() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Played");
        client.clear();
        client.handle(world, Opcodes.CMSG_PLAYED_TIME, new byte[0]);
        assertTrue(client.saw(Opcodes.SMSG_PLAYED_TIME));
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_PLAYED_TIME));
        assertEquals(0, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(0, b.remaining());
    }

    /**
     * CMSG_SHOWING_HELM — ToggleFlag PLAYER_FLAGS_HIDE_HELM (0x400) on PLAYER_FLAGS VALUES.
     */
    @Test
    void tpSl04ShowingHelmTogglesHideHelm() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Helmer");
        Player p = client.session().player();
        client.clear();
        client.handle(world, Opcodes.CMSG_SHOWING_HELM, new byte[0]);
        int hidden = client.valuesField(p.guid, UpdateFields.PLAYER_FLAGS);
        assertEquals(Player.PLAYER_FLAGS_HIDE_HELM, hidden & Player.PLAYER_FLAGS_HIDE_HELM);
        client.clear();
        client.handle(world, Opcodes.CMSG_SHOWING_HELM, new byte[0]);
        int shown = client.valuesField(p.guid, UpdateFields.PLAYER_FLAGS);
        assertEquals(0, shown & Player.PLAYER_FLAGS_HIDE_HELM);
    }

    /**
     * CMSG_SHOWING_CLOAK — ToggleFlag PLAYER_FLAGS_HIDE_CLOAK (0x800) on PLAYER_FLAGS VALUES.
     */
    @Test
    void tpSl04ShowingCloakTogglesHideCloak() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Cloaker");
        Player p = client.session().player();
        client.clear();
        client.handle(world, Opcodes.CMSG_SHOWING_CLOAK, new byte[0]);
        int hidden = client.valuesField(p.guid, UpdateFields.PLAYER_FLAGS);
        assertEquals(Player.PLAYER_FLAGS_HIDE_CLOAK, hidden & Player.PLAYER_FLAGS_HIDE_CLOAK);
        client.clear();
        client.handle(world, Opcodes.CMSG_SHOWING_CLOAK, new byte[0]);
        int shown = client.valuesField(p.guid, UpdateFields.PLAYER_FLAGS);
        assertEquals(0, shown & Player.PLAYER_FLAGS_HIDE_CLOAK);
    }

    /**
     * CMSG_REALM_SPLIT → SMSG_REALM_SPLIT unk echo, state 0 (normal), date "01/01/01".
     */
    @Test
    void tpSl04RealmSplitNormal() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Splitter");
        client.clear();
        WowBuffer req = new WowBuffer(4);
        req.putU32(0x12345678);
        client.handle(world, Opcodes.CMSG_REALM_SPLIT, req.array());
        assertTrue(client.saw(Opcodes.SMSG_REALM_SPLIT));
        WowBuffer r = new WowBuffer(client.payload(Opcodes.SMSG_REALM_SPLIT));
        assertEquals(0x12345678, r.getU32());
        assertEquals(0, r.getU32());
        assertEquals("01/01/01", r.getCString());
        assertEquals(0, r.remaining());
    }

    /**
     * TP-SL04-009 / TP-SL04-016 — CMSG_UPDATE_ACCOUNT_DATA then CMSG_REQUEST_ACCOUNT_DATA
     * returns the same decompressed string (session-misc.md).
     */
    @Test
    void tpSl04AccountDataRoundTrip() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Macros");
        client.clear();
        byte[] raw = "layout-v1\0".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        WowBuffer upd = new WowBuffer(8 + 64);
        upd.putU32(6);
        upd.putU32(raw.length);
        upd.putBytes(deflate(raw));
        client.handle(world, Opcodes.CMSG_UPDATE_ACCOUNT_DATA, upd.array());
        WowBuffer req = new WowBuffer(4);
        req.putU32(6);
        client.handle(world, Opcodes.CMSG_REQUEST_ACCOUNT_DATA, req.array());
        assertTrue(client.saw(Opcodes.SMSG_UPDATE_ACCOUNT_DATA));
        WowBuffer out = new WowBuffer(client.payload(Opcodes.SMSG_UPDATE_ACCOUNT_DATA));
        assertEquals(6, out.getU32());
        int len = out.getU32();
        assertEquals(9, len);
        byte[] inflated = inflate(out.remainingBytes(), len);
        assertEquals("layout-v1", new String(inflated, java.nio.charset.StandardCharsets.UTF_8));
    }

    /**
     * TP-SL04-021 — CMSG_UPDATE_ACCOUNT_DATA (per-char layout) survives logout/relog:
     * SMSG_ACCOUNT_DATA_TIMES MD5 of the blob, then CMSG_REQUEST returns the same string.
     */
    @Test
    void tpSl04AccountDataSurvivesRelog() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "UiPref");
        long guid = client.session().player().guid;
        client.clear();
        byte[] raw = "layout-persist\0".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        WowBuffer upd = new WowBuffer(8 + 64);
        upd.putU32(6);
        upd.putU32(raw.length);
        upd.putBytes(deflate(raw));
        client.handle(world, Opcodes.CMSG_UPDATE_ACCOUNT_DATA, upd.array());
        client.session().logout(world, true);

        WowClientDouble relog = new WowClientDouble();
        relog.connect(ACC);
        relog.login(world, guid);

        byte[] times = relog.payload(Opcodes.SMSG_ACCOUNT_DATA_TIMES);
        assertEquals(128, times.length);
        byte[] expectedMd5 = java.security.MessageDigest.getInstance("MD5")
                .digest("layout-persist".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        byte[] slot6 = java.util.Arrays.copyOfRange(times, 6 * 16, 7 * 16);
        assertTrue(java.util.Arrays.equals(expectedMd5, slot6));

        relog.clear();
        WowBuffer req = new WowBuffer(4);
        req.putU32(6);
        relog.handle(world, Opcodes.CMSG_REQUEST_ACCOUNT_DATA, req.array());
        assertTrue(relog.saw(Opcodes.SMSG_UPDATE_ACCOUNT_DATA));
        WowBuffer out = new WowBuffer(relog.payload(Opcodes.SMSG_UPDATE_ACCOUNT_DATA));
        assertEquals(6, out.getU32());
        int len = out.getU32();
        assertEquals(14, len);
        byte[] inflated = inflate(out.remainingBytes(), len);
        assertEquals("layout-persist", new String(inflated, java.nio.charset.StandardCharsets.UTF_8));
    }

    /**
     * CMSG_SET_ACTIONBAR_TOGGLES — SetByteValue PLAYER_FIELD_BYTES offset 2.
     */
    @Test
    void tpSl04ActionBarToggles() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Bars");
        Player p = client.session().player();
        client.clear();
        WowBuffer in = new WowBuffer(1);
        in.putU8(0x07);
        client.handle(world, Opcodes.CMSG_SET_ACTIONBAR_TOGGLES, in.array());
        int bytes = client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_BYTES);
        assertEquals(0x07, (bytes >>> 16) & 0xFF);
    }

    /**
     * TP-SL04-022 — action-bar toggles survive logout/relog (characters.actionBars /
     * PLAYER_FIELD_BYTES byte 2 on create-self).
     */
    @Test
    void tpSl04ActionBarTogglesSurviveRelog() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "BarRelog");
        long guid = client.session().player().guid;
        client.clear();
        WowBuffer in = new WowBuffer(1);
        in.putU8(0x07);
        client.handle(world, Opcodes.CMSG_SET_ACTIONBAR_TOGGLES, in.array());
        client.session().logout(world, true);

        WowClientDouble relog = new WowClientDouble();
        relog.connect(ACC);
        relog.login(world, guid);
        Integer bytes = relog.selfCreateValues().get(UpdateFields.PLAYER_FIELD_BYTES);
        assertEquals(0x07, ((bytes != null ? bytes : 0) >>> 16) & 0xFF);
    }

    /**
     * CMSG_TUTORIAL_CLEAR — SetTutorialInt all 0xFFFFFFFF; next login SMSG_TUTORIAL_FLAGS.
     */
    @Test
    void tpSl04TutorialClear() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Tutor");
        Player p = client.session().player();
        long guid = p.guid;
        client.handle(world, Opcodes.CMSG_TUTORIAL_CLEAR, new byte[0]);
        client.session().logout(world, true);
        WowClientDouble relog = new WowClientDouble();
        relog.connect(ACC);
        relog.login(world, guid);
        WowBuffer flags = new WowBuffer(relog.payload(Opcodes.SMSG_TUTORIAL_FLAGS));
        for (int i = 0; i < 8; i++) {
            assertEquals(0xFFFFFFFF, flags.getU32());
        }
        assertEquals(0, flags.remaining());
    }

    /**
     * TP-SL04-024 — CMaNGOS SendTutorialsData at char select: after CLEAR, next AUTH
     * (before CMSG_PLAYER_LOGIN) must deliver SMSG_TUTORIAL_FLAGS so Display Tips stays off.
     */
    @Test
    void tpSl04TutorialClearSurvivesAuthCharSelectBeforeLogin() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "TipOff");
        client.handle(world, Opcodes.CMSG_TUTORIAL_CLEAR, new byte[0]);
        client.session().logout(world, true);

        Srp6.Verifier v = Srp6.makeVerifier("PLAYER", "PLAYER");
        Srp6.Session sess = Srp6.serverChallenge(v.salt(), v.vLe());
        Srp6.Client c = Srp6.clientRespond("PLAYER", "PLAYER", v.salt(), sess.bPubLe);
        Srp6.serverSessionKey(sess, c.aPubLe);
        world.accounts.testAccounts.put("PLAYER", new Account(1, "PLAYER", sess.k, 0, 1, "Win", "x86"));

        CaptureSink sink = new CaptureSink();
        int seed = 0x55AA55AA;
        WorldSession authed = new WorldSession(sink, seed);
        authed.handle(world, Opcodes.CMSG_AUTH_SESSION, authSession("PLAYER", seed, sess.k).array());
        assertEquals(Codes.AUTH_OK, sink.payload(Opcodes.SMSG_AUTH_RESPONSE)[0] & 0xFF);
        assertTrue(sink.saw(Opcodes.SMSG_TUTORIAL_FLAGS),
                "char-select needs SMSG_TUTORIAL_FLAGS or Display Tips resets");
        WowBuffer flags = new WowBuffer(sink.payload(Opcodes.SMSG_TUTORIAL_FLAGS));
        for (int i = 0; i < 8; i++) {
            assertEquals(0xFFFFFFFF, flags.getU32());
        }
        assertEquals(0, flags.remaining());
        assertEquals(WorldSession.STATUS_AUTHED, authed.status());
    }

    /**
     * TP-SL04-022 — CMaNGOS character_tutorial is account-scoped: CLEAR on one character
     * survives login on another character of the same account.
     */
    @Test
    void tpSl04TutorialClearSurvivesAcrossAccountCharacters() {
        World world = World.inMemory();
        WowClientDouble first = enter(world, ACC, "TutorA");
        Player alt = world.characters.create(ACC.id(), "TutorB", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        first.handle(world, Opcodes.CMSG_TUTORIAL_CLEAR, new byte[0]);
        first.session().logout(world, true);

        WowClientDouble second = new WowClientDouble();
        second.connect(ACC);
        second.login(world, alt.guid);
        WowBuffer flags = new WowBuffer(second.payload(Opcodes.SMSG_TUTORIAL_FLAGS));
        for (int i = 0; i < 8; i++) {
            assertEquals(0xFFFFFFFF, flags.getU32());
        }
        assertEquals(0, flags.remaining());
    }

    /**
     * CMSG_TUTORIAL_RESET — SetTutorialInt all 0; next login SMSG_TUTORIAL_FLAGS.
     * Clear first so the default zeros cannot fake a pass.
     */
    @Test
    void tpSl04TutorialReset() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "ResetTut");
        Player p = client.session().player();
        long guid = p.guid;
        client.handle(world, Opcodes.CMSG_TUTORIAL_CLEAR, new byte[0]);
        client.handle(world, Opcodes.CMSG_TUTORIAL_RESET, new byte[0]);
        client.session().logout(world, true);
        WowClientDouble relog = new WowClientDouble();
        relog.connect(ACC);
        relog.login(world, guid);
        WowBuffer flags = new WowBuffer(relog.payload(Opcodes.SMSG_TUTORIAL_FLAGS));
        for (int i = 0; i < 8; i++) {
            assertEquals(0, flags.getU32());
        }
        assertEquals(0, flags.remaining());
    }

    /**
     * CMSG_SET_TAXI_BENCHMARK_MODE — SetFlag/RemoveFlag PLAYER_FLAGS_TAXI_BENCHMARK (0x20000).
     */
    @Test
    void tpSl04TaxiBenchmarkMode() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Timetest");
        Player p = client.session().player();
        client.clear();
        WowBuffer on = new WowBuffer(1);
        on.putU8(1);
        client.handle(world, Opcodes.CMSG_SET_TAXI_BENCHMARK_MODE, on.array());
        int flagged = client.valuesField(p.guid, UpdateFields.PLAYER_FLAGS);
        assertEquals(Player.PLAYER_FLAGS_TAXI_BENCHMARK, flagged & Player.PLAYER_FLAGS_TAXI_BENCHMARK);
        client.clear();
        WowBuffer off = new WowBuffer(1);
        off.putU8(0);
        client.handle(world, Opcodes.CMSG_SET_TAXI_BENCHMARK_MODE, off.array());
        int cleared = client.valuesField(p.guid, UpdateFields.PLAYER_FLAGS);
        assertEquals(0, cleared & Player.PLAYER_FLAGS_TAXI_BENCHMARK);
    }

    /**
     * CMSG_KEEP_ALIVE — WorldSocket.cpp OnRead consumes the packet (log size) and does not QueuePacket.
     * STATUS_NEVER / Handle_EarlyProccess; no SMSG. The 8606 client sends this before AUTH and in-world.
     */
    @Test
    void tpSl04KeepAliveIsConsumedOnSocketWithoutQueue() throws Exception {
        World world = World.inMemory();
        WorldSocket socket = new WorldSocket(world);
        EmbeddedChannel ch = new EmbeddedChannel(socket);
        try {
            var inbound = sessionInbound(socket);
            ch.writeInbound(Unpooled.copiedBuffer(WorldHeader.clientPacket(Opcodes.CMSG_KEEP_ALIVE, new byte[0])));
            assertTrue(inbound.isEmpty(), "WorldSocket must not queue CMSG_KEEP_ALIVE");
            assertTrue(ch.isActive());
            WowBuffer ping = new WowBuffer(4);
            ping.putU32(1);
            ch.writeInbound(Unpooled.copiedBuffer(WorldHeader.clientPacket(Opcodes.CMSG_PING, ping.array())));
            assertTrue(inbound.isEmpty(), "CMSG_PING is also OnRead-immediate");
            assertTrue(ch.isActive());
        } finally {
            ch.finishAndReleaseAll();
        }
    }

    /**
     * CMSG_OPT_OUT_OF_LOOT — STATUS_AUTHED HandleOptOutOfLootOpcode: uint32, no SMSG.
     * Nonzero is “activation not implemented” in this CMaNGOS tree (group.md). Character-screen
     * (player not loaded) must not NPE; CHAR_ENUM still works.
     */
    @Test
    void tpSl04OptOutOfLootAtCharacterScreenConsumesUint32() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        assertEquals(WorldSession.STATUS_AUTHED, client.session().status());
        client.clear();
        WowBuffer opt = new WowBuffer(4);
        opt.putU32(1);
        client.handle(world, Opcodes.CMSG_OPT_OUT_OF_LOOT, opt.array());
        assertTrue(client.opcodes.isEmpty(), "HandleOptOutOfLootOpcode sends no SMSG");
        assertEquals(WorldSession.STATUS_AUTHED, client.session().status());
        client.handle(world, Opcodes.CMSG_CHAR_ENUM, new byte[0]);
        assertTrue(client.saw(Opcodes.SMSG_CHAR_ENUM));
    }

    /**
     * CMSG_EMOTE WAVE (3) — HandleEmoteCommand SMSG_EMOTE emote u32 + raw guid to self and nearby.
     * chat.md: dance (10) is ignored; only NONE and WAVE are accepted.
     */
    @Test
    void tpSl04EmoteBroadcast() {
        World world = World.inMemory();
        WowClientDouble a = enter(world, ACC, "Waver");
        Account accB = new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86");
        WowClientDouble b = enter(world, accB, "Watcher");
        Player waver = a.session().player();
        a.clear();
        b.clear();
        WowBuffer in = new WowBuffer(4);
        in.putU32(3);
        a.handle(world, Opcodes.CMSG_EMOTE, in.array());
        assertTrue(a.saw(Opcodes.SMSG_EMOTE));
        assertTrue(b.saw(Opcodes.SMSG_EMOTE));
        WowBuffer self = new WowBuffer(a.payload(Opcodes.SMSG_EMOTE));
        assertEquals(3, self.getU32());
        assertEquals(waver.guid, self.getU64());
        assertEquals(0, self.remaining());
        WowBuffer near = new WowBuffer(b.payload(Opcodes.SMSG_EMOTE));
        assertEquals(3, near.getU32());
        assertEquals(waver.guid, near.getU64());
        assertEquals(0, near.remaining());
    }

    private static byte[] deflate(byte[] raw) {
        java.util.zip.Deflater def = new java.util.zip.Deflater();
        def.setInput(raw);
        def.finish();
        byte[] z = new byte[128];
        int n = def.deflate(z);
        def.end();
        return java.util.Arrays.copyOf(z, n);
    }

    private static byte[] inflate(byte[] z, int size) {
        byte[] raw = new byte[size];
        java.util.zip.Inflater inf = new java.util.zip.Inflater();
        inf.setInput(z);
        try {
            assertEquals(size, inf.inflate(raw));
        } catch (java.util.zip.DataFormatException e) {
            throw new AssertionError(e);
        } finally {
            inf.end();
        }
        return raw;
    }

    /**
     * TP-SL04-023 — CMSG_ZONEUPDATE with AreaTable id → PLAYER_EXPLORED_ZONES bit (map fog uncover).
     */
    @Test
    void tpSl04ZoneUpdateShouldUncoverExploredZonesBit() {
        World world = World.inMemory();
        WowClientDouble client = enter(world, ACC, "Scout");
        Player p = client.session().player();
        client.clear();
        WowBuffer z = new WowBuffer(4);
        z.putU32(12); // Elwynn Forest — seeded exploreFlag 10
        client.handle(world, Opcodes.CMSG_ZONEUPDATE, z.array());
        int field = UpdateFields.PLAYER_EXPLORED_ZONES_1;
        int bit = 1 << 10;
        assertEquals(bit, client.valuesField(p.guid, field) & bit);
        assertEquals(bit, p.getInt(field) & bit);
    }

    /** WorldSocket.session.inbound — the QueuePacket destination in WorldSocket.cpp OnRead. */
    @SuppressWarnings("unchecked")
    private static java.util.Queue<Object> sessionInbound(WorldSocket socket) throws Exception {
        var sessionF = WorldSocket.class.getDeclaredField("session");
        sessionF.setAccessible(true);
        WorldSession session = (WorldSession) sessionF.get(socket);
        var inboundF = WorldSession.class.getDeclaredField("inbound");
        inboundF.setAccessible(true);
        return (java.util.Queue<Object>) inboundF.get(session);
    }

    private static WowClientDouble enter(World world, Account acc, String name) {
        WowClientDouble client = new WowClientDouble();
        client.connect(acc);
        Player created = world.characters.create(acc.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        return client;
    }

    private static WowBuffer authSession(String user, int serverSeed, byte[] k) {
        int clientSeed = 7;
        WowBuffer proof = new WowBuffer(user.length() + 4 + 4 + 4 + 40);
        proof.putBytes(user.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        proof.putU32(0);
        proof.putU32(clientSeed);
        proof.putU32(serverSeed);
        proof.putBytes(k);
        byte[] digest = Sha1.hash(proof.array());
        WowBuffer in = new WowBuffer(128);
        in.putU32(8606);
        in.putU32(0);
        in.putCString(user);
        in.putU32(clientSeed);
        in.putBytes(digest);
        WowBuffer add = new WowBuffer(16);
        add.putCString("Blizzard");
        add.putU32(AddonInfo.STANDARD_CRC);
        add.putU32(0);
        add.putU8(0);
        byte[] uncompressed = add.array();
        Deflater def = new Deflater();
        def.setInput(uncompressed);
        def.finish();
        byte[] z = new byte[128];
        int n = def.deflate(z);
        def.end();
        in.putU32(uncompressed.length);
        in.putBytes(Arrays.copyOf(z, n));
        return in;
    }

    private static final class CaptureSink implements PacketSink {
        final List<Integer> opcodes = new ArrayList<>();
        final List<byte[]> payloads = new ArrayList<>();

        @Override
        public void send(int opcode, byte[] payload) {
            opcodes.add(opcode);
            payloads.add(payload);
        }

        @Override
        public void close() {
        }

        boolean saw(int opcode) {
            return opcodes.contains(opcode);
        }

        byte[] payload(int opcode) {
            for (int i = opcodes.size() - 1; i >= 0; i--) {
                if (opcodes.get(i) == opcode) {
                    return payloads.get(i);
                }
            }
            return new byte[0];
        }
    }
}
