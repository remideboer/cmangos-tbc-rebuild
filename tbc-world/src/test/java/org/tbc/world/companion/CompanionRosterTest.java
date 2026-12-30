package org.tbc.world.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-COMP-UI-005 / TP-COMP-UI-006 — companion summon roster via CompanionBar.
 */
class CompanionRosterTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @BeforeEach
    void resetConfig() {
        CompanionConfig.reset();
    }

    @AfterEach
    void reset() {
        CompanionConfig.reset();
    }

    @Test
    void listSummonableWhenAccountHasAltsShouldExcludeSelfOnlineAndDead() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();

        Player ok = world.characters.create(ACC.id(), "Acantha", 1, Player.CLASS_MAGE, 0,
                1, 1, 1, 1, 0, world.objectMgr);
        ok.level = 12;
        world.characters.save(ok);

        Player dead = world.characters.create(ACC.id(), "DeadAlt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        dead.setGhost(true);
        dead.setHealth(0);
        world.characters.save(dead);

        Player busy = world.characters.create(ACC.id(), "BusyAlt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(busy);
        Sink busySink = new Sink();
        WorldSession busySession = new WorldSession(busySink, ACC.id());
        busySession.injectAccount(ACC);
        WowBuffer loginGuid = new WowBuffer(8);
        loginGuid.putU64(busy.guid);
        busySession.handle(world, Opcodes.CMSG_PLAYER_LOGIN, loginGuid.array());
        assertNotNull(world.maps.playerByName("BusyAlt"));

        List<CompanionService.SummonableAlt> list = world.companions.listSummonable(world, owner);
        assertEquals(1, list.size());
        assertEquals("Acantha", list.get(0).name());
        assertEquals(1, list.get(0).race());
        assertEquals(Player.CLASS_MAGE, list.get(0).clazz());
        assertEquals(0, list.get(0).gender());
        assertEquals(12, list.get(0).level());
    }

    @Test
    void tpCompUi005RosterWhenEnabledShouldListSummonableAlts() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player alt = world.characters.create(ACC.id(), "Acantha", 2, Player.CLASS_WARRIOR, 1,
                1, 1, 1, 1, 0, world.objectMgr);
        alt.level = 20;
        world.characters.save(alt);

        sink.last.clear();
        sink.ops.clear();
        sendAddon(sink, world, "enable");

        String roster = lastAddonBody(sink, "Roster;");
        assertNotNull(roster);
        assertTrue(roster.startsWith("Roster;1;Acantha,2," + Player.CLASS_WARRIOR + ",1,20"),
                roster);
        assertFalse(roster.contains("Owner"));
    }

    @Test
    void tpCompUi006SummonViaAddonShouldSummonAndPushState() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Acantha", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0, world.objectMgr);

        sendAddon(sink, world, "enable");
        sink.last.clear();
        sink.ops.clear();
        sendAddon(sink, world, "Summon;Acantha");

        assertNotNull(owner.companion);
        assertEquals("Acantha", owner.pet.name);
        String state = lastAddonBody(sink, "State;1;");
        assertNotNull(state);
        assertTrue(state.startsWith("State;1;1;Acantha;"), state);
        String roster = lastAddonBody(sink, "Roster;");
        assertNotNull(roster);
        assertTrue(roster.startsWith("Roster;"), roster);
    }

    @Test
    void dismissAllViaAddonShouldClearEveryCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Left", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Right", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        sendAddon(sink, world, "enable");
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Left", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Right", 1));

        sendAddon(sink, world, "DismissAll");

        assertNull(owner.companions[0]);
        assertNull(owner.companions[1]);
        assertNull(owner.companion);
    }

    @Test
    void dismissViaAddonShouldClearCompanionAndPushInactiveState() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Acantha", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        sendAddon(sink, world, "enable");
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Acantha"));

        sink.last.clear();
        sendAddon(sink, world, "Dismiss");

        assertNull(owner.companion);
        assertEquals("State;1;0", lastAddonBody(sink, "State;1;"));
    }

    private static void sendAddon(Sink sink, World world, String body) {
        WowBuffer packet = new WowBuffer(96);
        packet.putU32(0x07);
        packet.putU32(CompanionPartyAddon.LANG_ADDON);
        packet.putCString(sink.session.player().name);
        packet.putCString(CompanionPartyAddon.PREFIX + "\t" + body);
        sink.session.handle(world, Opcodes.CMSG_MESSAGECHAT, packet.array());
    }

    private static String lastAddonBody(Sink sink, String bodyPrefix) {
        String needle = CompanionPartyAddon.PREFIX + "\t" + bodyPrefix;
        for (int i = sink.ops.size() - 1; i >= 0; i--) {
            if (sink.ops.get(i) != Opcodes.SMSG_MESSAGECHAT) {
                continue;
            }
            byte[] payload = sink.payloads.get(i);
            WowBuffer packet = new WowBuffer(payload);
            packet.getU8();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            String msg = packet.getCString();
            if (msg.startsWith(needle)) {
                return msg.substring(CompanionPartyAddon.PREFIX.length() + 1);
            }
        }
        return null;
    }

    private static Sink login(World world, String name) {
        return login(world, ACC, name);
    }

    private static Sink login(World world, Account account, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, account.id());
        s.injectAccount(account);
        Player created = world.characters.create(account.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.last.clear();
        sink.payloads.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> payloads = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            payloads.add(payload);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
