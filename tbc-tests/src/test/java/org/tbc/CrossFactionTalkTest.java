package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.CrossFaction;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.ChannelHandler;
import org.tbc.world.session.PartyHandler;
import org.tbc.world.world.Account;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-836..839 — talking and grouping with the other team in the neutral mode. spec/05-domain/neutral-mode.md */
class CrossFactionTalkTest {
    private static final int SAY = 0x01;
    private static final int PARTY = 0x02;
    private static final int YELL = 0x06;
    private static final int WHISPER = 0x07;
    private static final int UNIVERSAL = 0;
    private static final int COMMON = 7;
    private static final int ADDON = 0xFFFFFFFF;
    private static final int HUMAN = 1;
    private static final int ORC = 2;

    private World world;
    private WowClientDouble human;
    private WowClientDouble orc;

    @BeforeEach
    void loginBothTeamsAtOnePlace() {
        world = World.inMemory();
        human = login(1, "Commoner", HUMAN);
        orc = login(2, "Orcspeaker", ORC);
        clear();
    }

    @AfterEach
    void restore() {
        CrossFaction.setEnabled(true);
    }

    /** TP-SL34-836 */
    @ParameterizedTest
    @ValueSource(ints = {SAY, YELL})
    void talkWhenNeutralShouldReachTheOtherTeamInTheUniversalLanguage(int type) {
        chat(human, type, COMMON, "", "Hail, friend");
        assertLine(orc, type, UNIVERSAL, "Hail, friend");
    }

    /** TP-SL34-836 */
    @Test
    void addonMessageWhenNeutralShouldKeepItsLanguage() {
        chat(human, WHISPER, ADDON, "Orcspeaker", "Addon\tdata");
        assertLine(orc, WHISPER, ADDON, "Addon\tdata");
    }

    /** TP-SL34-836, 837 */
    @Test
    void partyWhenNeutralShouldTakeBothTeamsAndLetThemTalk() {
        human.groupInvite(world, "Orcspeaker");
        assertTrue(orc.saw(Opcodes.SMSG_GROUP_INVITE));
        assertEquals(0, inviteResult());
        orc.groupAccept(world);
        assertSame(player(human).group, player(orc).group);
        assertTrue(human.saw(Opcodes.SMSG_GROUP_LIST));
        assertTrue(orc.saw(Opcodes.SMSG_GROUP_LIST));
        clear();
        chat(orc, PARTY, 1, "", "For the party");
        assertLine(human, PARTY, UNIVERSAL, "For the party");
    }

    /** TP-SL34-837 */
    @Test
    void channelInviteWhenNeutralShouldReachTheOtherTeam() {
        inviteToChannel();
        WowBuffer invite = new WowBuffer(orc.payload(Opcodes.SMSG_CHANNEL_NOTIFY));
        assertEquals(ChannelHandler.INVITE, invite.getU8());
        assertEquals("Neutral", invite.getCString());
        assertEquals(player(human).guid, invite.getU64());
    }

    /** TP-SL34-838 */
    @Test
    void attackWhenInOneGroupShouldNotBePossible() {
        assertTrue(Relations.canAttack(player(human), player(orc), world.factions));
        human.groupInvite(world, "Orcspeaker");
        orc.groupAccept(world);
        assertTrue(world.factions.isFriend(player(human), player(orc)));
        assertFalse(Relations.canAttack(player(human), player(orc), world.factions));
    }

    /** TP-SL34-839 */
    @Test
    void talkWhenNotNeutralShouldKeepTheLanguageOfTheSender() {
        CrossFaction.setEnabled(false);
        chat(human, SAY, COMMON, "", "Hail, friend");
        assertLine(orc, SAY, COMMON, "Hail, friend");
    }

    /** TP-SL34-839 */
    @Test
    void groupInviteWhenNotNeutralShouldBeRefused() {
        CrossFaction.setEnabled(false);
        human.groupInvite(world, "Orcspeaker");
        assertEquals(PartyHandler.ERR_WRONG_FACTION, inviteResult());
        assertFalse(orc.saw(Opcodes.SMSG_GROUP_INVITE));
        assertNull(player(orc).group);
    }

    private void inviteToChannel() {
        WowBuffer join = new WowBuffer(32);
        join.putU32(0);
        join.putU8(0);
        join.putU8(0);
        join.putCString("Neutral");
        join.putCString("");
        human.handle(world, Opcodes.CMSG_JOIN_CHANNEL, join.array());
        clear();
        WowBuffer invite = new WowBuffer(32);
        invite.putCString("Neutral");
        invite.putCString("Orcspeaker");
        human.handle(world, Opcodes.CMSG_CHANNEL_INVITE, invite.array());
    }

    private int inviteResult() {
        WowBuffer result = new WowBuffer(human.payload(Opcodes.SMSG_PARTY_COMMAND_RESULT));
        result.getU32();
        result.getCString();
        return result.getU32();
    }

    private void chat(WowClientDouble from, int type, int lang, String to, String text) {
        WowBuffer b = new WowBuffer(64);
        b.putU32(type);
        b.putU32(lang);
        if (type == WHISPER) {
            b.putCString(to);
        }
        b.putCString(text);
        from.handle(world, Opcodes.CMSG_MESSAGECHAT, b.array());
    }

    /** The packet as the client reads it: type, language, sender, extra, target, length, text, tag. */
    private void assertLine(WowClientDouble reader, int type, int lang, String text) {
        assertTrue(reader.saw(Opcodes.SMSG_MESSAGECHAT));
        WowBuffer line = new WowBuffer(reader.payload(Opcodes.SMSG_MESSAGECHAT));
        assertEquals(type, line.getU8());
        assertEquals(lang, line.getU32());
        line.getU64();
        line.getU32();
        line.getU64();
        byte[] expected = (text + "\0").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(expected.length, line.getU32());
        byte[] got = new byte[expected.length];
        for (int i = 0; i < got.length; i++) {
            got[i] = (byte) line.getU8();
        }
        assertArrayEquals(expected, got);
    }

    private void clear() {
        human.clear();
        orc.clear();
    }

    private static Player player(WowClientDouble client) {
        return client.session().player();
    }

    private WowClientDouble login(int account, String name, int race) {
        WowClientDouble client = new WowClientDouble();
        client.connect(new Account(account, "ACCOUNT" + account, new byte[40], 0, 1, "Win", "x86"));
        Player created = world.characters.create(account, name, race, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player in = player(client);
        Player first = human == null ? in : player(human);
        Teleports.teleport(world, in, first.mapId, first.x, first.y, first.z, first.o);
        client.worldportAck(world);
        return client;
    }
}
