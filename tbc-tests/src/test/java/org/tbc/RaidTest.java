package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-878 and 990 to 999: raids of players, and a raid of ten for one player with companions. */
class RaidTest extends NpcScriptFixture {
    private static final int PARTY_CHAT = 0x02;
    private static final int RAID_CHAT = 0x03;
    private static final int LEADER_CHAT = 0x27;
    private static final int WARNING_CHAT = 0x28;
    private static final List<String> ALTS = List.of("Altone", "Alttwo", "Altthree", "Altfour", "Altfive", "Altsix",
            "Altseven", "Alteight", "Altnine");

    private final List<WowClientDouble> others = new ArrayList<>();

    /** What the client shows of its group. */
    private record Row(String name, int subgroup, int flags) {
    }

    private record Shown(boolean raid, int subgroup, long leader, List<Row> rows) {
    }

    @BeforeEach
    void online() {
        world.addSession(client.session());
    }

    private WowClientDouble other(int number) {
        String name = "Mate" + (char) ('a' + number / 26) + (char) ('a' + number % 26);
        WowClientDouble c = enter(new Account(number + 10, "ACCOUNT" + number, new byte[40], 3, 1, "Win", "x86"),
                name, 1);
        world.addSession(c.session());
        others.add(c);
        return c;
    }

    private WowClientDouble join(int number) {
        WowClientDouble c = other(number);
        client.groupInvite(world, c.session().player().name);
        c.groupAccept(world);
        return c;
    }

    /** The leader with {@code size} - 1 others, a raid from the second player on. */
    private void raidOf(int size) {
        join(0);
        client.handle(world, Opcodes.CMSG_GROUP_RAID_CONVERT, new byte[0]);
        IntStream.range(1, size - 1).forEach(this::join);
        client.clear();
        others.forEach(WowClientDouble::clear);
    }

    private static Shown shown(WowClientDouble c) {
        WowBuffer in = new WowBuffer(c.payload(Opcodes.SMSG_GROUP_LIST));
        boolean raid = in.getU8() == 1;
        in.getU8();
        int subgroup = in.getU8();
        in.getU8();
        in.getU64();
        List<Row> rows = new ArrayList<>();
        for (int i = in.getU32(); i > 0; i--) {
            String name = in.getCString();
            in.getU64();
            in.getU8();
            rows.add(new Row(name, in.getU8(), in.getU8()));
        }
        return new Shown(raid, subgroup, in.getU64(), rows);
    }

    private int resultOf(WowClientDouble c) {
        WowBuffer in = new WowBuffer(c.payload(Opcodes.SMSG_PARTY_COMMAND_RESULT));
        in.getU32();
        in.getCString();
        return in.getU32();
    }

    private static byte[] move(String name, int subgroup) {
        WowBuffer out = new WowBuffer(32);
        out.putCString(name);
        out.putU8(subgroup);
        return out.array();
    }

    /** TP-SL34-990. */
    @Test
    void aRaidHasRoomForFortyInPartiesOfFive() {
        IntStream.range(0, 4).forEach(this::join);
        WowClientDouble sixth = other(4);
        client.groupInvite(world, "Mateae");
        assertEquals(4, resultOf(client), "a party of five is full");
        assertFalse(sixth.saw(Opcodes.SMSG_GROUP_INVITE));

        client.handle(world, Opcodes.CMSG_GROUP_RAID_CONVERT, new byte[0]);
        client.groupInvite(world, "Mateae");
        sixth.groupAccept(world);
        Shown mine = shown(client);
        assertTrue(mine.raid());
        assertEquals(5, mine.rows().size());
        assertEquals(new Row("Mateae", 1, 0), mine.rows().get(4), "the sixth starts the second party");
        assertEquals(1, shown(sixth).subgroup());

        IntStream.range(5, 39).forEach(this::join);
        assertEquals(39, shown(client).rows().size());
        assertEquals(7, shown(client).rows().get(38).subgroup());
        other(39);
        client.groupInvite(world, "Matebn");
        assertEquals(4, resultOf(client), "forty is the most");
    }

    /** TP-SL34-991. */
    @Test
    void assistantsInviteAndMovePeopleToAPartyWithRoom() {
        raidOf(6);
        WowClientDouble mate = others.get(0);
        other(20);
        mate.groupInvite(world, "Mateau");
        assertEquals(7, resultOf(mate), "only the leader and assistants invite");
        mate.handle(world, Opcodes.CMSG_GROUP_CHANGE_SUB_GROUP, move("Matead", 4));
        assertEquals(0, p.group.subgroupOf(others.get(3).session().player()));

        WowBuffer assist = new WowBuffer(9);
        assist.putU64(mate.session().player().guid);
        assist.putU8(1);
        client.handle(world, Opcodes.CMSG_GROUP_ASSISTANT_LEADER, assist.array());
        assertEquals(Group.FLAG_ASSISTANT, shown(client).rows().get(0).flags());
        mate.groupInvite(world, "Mateau");
        others.get(5).groupAccept(world);
        assertSame(p.group, others.get(5).session().player().group);

        mate.handle(world, Opcodes.CMSG_GROUP_CHANGE_SUB_GROUP, move("Mateae", 0));
        assertEquals(1, shown(client).rows().get(4).subgroup(), "the first party is full");
        mate.handle(world, Opcodes.CMSG_GROUP_CHANGE_SUB_GROUP, move("Mateae", 4));
        assertEquals(4, shown(client).rows().get(4).subgroup());
    }

    /** TP-SL34-992. */
    @Test
    void whoLeavesLeavesAloneAndSomebodyElseLeads() {
        raidOf(6);
        others.get(4).handle(world, Opcodes.CMSG_GROUP_DISBAND, new byte[0]);
        assertNull(others.get(4).session().player().group);
        assertEquals(24, others.get(4).payload(Opcodes.SMSG_GROUP_LIST).length, "three zeros: no group");
        assertEquals(4, shown(client).rows().size());

        Group raid = p.group;
        client.handle(world, Opcodes.CMSG_GROUP_DISBAND, new byte[0]);
        assertNull(p.group);
        assertEquals(4, raid.members.size());
        assertEquals("Mateaa", new WowBuffer(others.get(1).payload(Opcodes.SMSG_GROUP_SET_LEADER)).getCString());
        assertEquals(others.get(0).session().player().guid, shown(others.get(1)).leader());
        assertTrue(shown(others.get(1)).raid());

        others.get(0).handle(world, Opcodes.CMSG_GROUP_DISBAND, new byte[0]);
        others.get(1).handle(world, Opcodes.CMSG_GROUP_DISBAND, new byte[0]);
        assertFalse(others.get(3).saw(Opcodes.SMSG_GROUP_DESTROYED));
        others.get(2).handle(world, Opcodes.CMSG_GROUP_DISBAND, new byte[0]);
        assertTrue(others.get(3).saw(Opcodes.SMSG_GROUP_DESTROYED), "one player is no group");
        assertNull(others.get(3).session().player().group);
    }

    /** TP-SL34-993. */
    @Test
    void raidChatReachesTheRaidAndPartyChatTheParty() {
        raidOf(6);
        WowClientDouble near = others.get(0);
        WowClientDouble far = others.get(4);
        say(client, PARTY_CHAT, "party");
        assertTrue(heard(near, PARTY_CHAT, "party"));
        assertFalse(heard(far, PARTY_CHAT, "party"), "another party of the raid");
        say(far, RAID_CHAT, "raid");
        assertTrue(heard(client, RAID_CHAT, "raid") && heard(far, RAID_CHAT, "raid"));
        say(client, LEADER_CHAT, "lead");
        assertTrue(heard(far, LEADER_CHAT, "lead"));
        say(client, WARNING_CHAT, "warn");
        assertTrue(heard(far, WARNING_CHAT, "warn"));
        say(near, LEADER_CHAT, "fake");
        say(near, WARNING_CHAT, "fake");
        assertFalse(heard(far, LEADER_CHAT, "fake") || heard(far, WARNING_CHAT, "fake"));
    }

    private void say(WowClientDouble who, int type, String words) {
        WowBuffer out = new WowBuffer(64);
        out.putU32(type);
        out.putU32(7);
        out.putCString(words);
        who.handle(world, Opcodes.CMSG_MESSAGECHAT, out.array());
    }

    private static boolean heard(WowClientDouble who, int type, String words) {
        return packets(who, Opcodes.SMSG_MESSAGECHAT).stream()
                .anyMatch(b -> b[0] == type && new String(b, StandardCharsets.UTF_8).contains(words));
    }

    private static List<byte[]> packets(WowClientDouble who, int opcode) {
        return IntStream.range(0, who.opcodes.size()).filter(i -> who.opcodes.get(i) == opcode)
                .mapToObj(i -> who.payloads.get(i)).toList();
    }

    /** TP-SL34-994. */
    @Test
    void aReadyCheckTellsTheLeaderWhoIsReady() {
        raidOf(6);
        WowClientDouble mate = others.get(0);
        mate.handle(world, Opcodes.MSG_RAID_READY_CHECK, new byte[0]);
        assertFalse(client.saw(Opcodes.MSG_RAID_READY_CHECK), "not everyone may ask");
        client.handle(world, Opcodes.MSG_RAID_READY_CHECK, new byte[0]);
        assertTrue(others.get(4).saw(Opcodes.MSG_RAID_READY_CHECK));
        mate.handle(world, Opcodes.MSG_RAID_READY_CHECK, new byte[] {1});
        WowBuffer answer = new WowBuffer(client.payload(Opcodes.MSG_RAID_READY_CHECK_CONFIRM));
        assertEquals(mate.session().player().guid, answer.getU64());
        assertEquals(1, answer.getU8());
        assertFalse(others.get(4).saw(Opcodes.MSG_RAID_READY_CHECK_CONFIRM), "only for who may ask");
        client.handle(world, Opcodes.MSG_RAID_READY_CHECK_FINISHED, new byte[0]);
        assertTrue(mate.saw(Opcodes.MSG_RAID_READY_CHECK_FINISHED));

        client.handle(world, Opcodes.MSG_PARTY_ASSIGNMENT, assign(0, 1, mate));
        assertEquals(Group.FLAG_MAIN_TANK, shown(client).rows().get(0).flags());
        client.handle(world, Opcodes.MSG_PARTY_ASSIGNMENT, assign(0, 1, others.get(1)));
        assertEquals(0, shown(client).rows().get(0).flags(), "there is one main tank");
        client.handle(world, Opcodes.MSG_PARTY_ASSIGNMENT, assign(1, 1, others.get(1)));
        assertEquals(Group.FLAG_MAIN_ASSISTANT, shown(client).rows().get(1).flags());
        client.handle(world, Opcodes.MSG_PARTY_ASSIGNMENT, assign(1, 0, others.get(1)));
        assertEquals(0, shown(client).rows().get(1).flags());
    }

    private static byte[] assign(int role, int apply, WowClientDouble who) {
        WowBuffer out = new WowBuffer(10);
        out.putU8(role);
        out.putU8(apply);
        out.putU64(who.session().player().guid);
        return out.array();
    }

    /** TP-SL34-995. */
    @Test
    void aRaidKeepsThePlaceOfWhoLogsOutAndAPartyDoesNot() {
        raidOf(6);
        WowClientDouble mate = others.get(4);
        long guid = mate.session().player().guid;
        mate.session().logout(world, true);
        assertEquals(5, shown(client).rows().size());
        mate.login(world, guid);
        assertSame(p.group, mate.session().player().group);
        assertTrue(p.group.members.contains(mate.session().player()));
        assertEquals(1, shown(mate).subgroup(), "in the same party as before");

        p.group.raid = false;
        mate.session().logout(world, true);
        assertEquals(4, shown(client).rows().size());
        mate.login(world, guid);
        assertNull(mate.session().player().group);
    }

    /** TP-SL34-996. */
    @Test
    void aRollIsRandomWithinItsLimits() {
        WowBuffer out = new WowBuffer(8);
        out.putU32(5);
        out.putU32(8);
        for (int i = 0; i < 200; i++) {
            client.handle(world, Opcodes.MSG_RANDOM_ROLL, out.array());
        }
        List<Integer> rolls = packets(client, Opcodes.MSG_RANDOM_ROLL).stream()
                .map(b -> WowClientDouble.u32le(b, 8)).distinct().sorted().toList();
        assertEquals(List.of(5, 6, 7, 8), rolls);
    }

    private void alts() {
        ALTS.forEach(name -> world.characters.save(world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr)));
    }

    private Creature body(int slot) {
        return p.companions[slot].worldBody();
    }

    private String command(String... words) {
        // The whole line as the player types it: D-78 was in reading it.
        return world.gm.handle(world, p, String.join(" ", words));
    }

    /** TP-SL34-997. */
    @Test
    void onePlayerLeadsARaidOfTenWithCompanions() {
        alts();
        ALTS.subList(0, 4).forEach(name -> assertEquals(CompanionService.OK_SUMMON, command(".companion", "summon", name)));
        assertEquals(CompanionService.ERR_ALREADY, command(".companion", "summon", ALTS.get(4)), "a party stays five");

        assertEquals(CompanionService.OK_RAID, command(".companion", "raid", "on"));
        ALTS.subList(4, 9).forEach(name -> assertEquals(CompanionService.OK_SUMMON, command(".companion", "summon", name)));
        assertEquals(9, CompanionService.companionCount(p));
        assertEquals(9, IntStream.range(0, 9).mapToObj(slot -> body(slot).x + "," + body(slot).y).distinct().count(),
                "nobody stands inside another");
        assertTrue(IntStream.range(0, 9).allMatch(slot -> map.creatures.containsKey(body(slot).guid)));

        Creature fifth = body(4);
        assertEquals(CompanionService.OK_RAID_END, command(".companion", "raid", "off"));
        assertEquals(4, CompanionService.companionCount(p));
        assertFalse(map.creatures.containsKey(fifth.guid));

        command(".companion", "raid", "on");
        command(".companion", "summon", ALTS.get(4));
        join(0);
        assertEquals(4, CompanionService.companionCount(p), "with other players each brings four");
        assertEquals(CompanionService.ERR_RAID_GROUP, command(".companion", "raid", "on"));
    }

    /** TP-SL34-998. */
    @Test
    void aRaidWithCompanionsIsTwoParties() {
        alts();
        command(".companion", "raid", "on");
        ALTS.forEach(name -> command(".companion", "summon", name));
        IntStream.range(0, 9).forEach(slot -> body(slot).relocate(p.x + 1, p.y, p.z, 0));
        world.spells.apply(p, p, world.spells.catalog.info(SpellEngine.DEVOTION_AURA), world.nowMs());
        run(1_000);
        assertEquals(List.of(0, 1, 2, 3), with(p));

        Creature paladin = body(6);
        p.auras.clear();
        run(1_000);
        assertEquals(List.of(), with(p));
        world.spells.apply(paladin, paladin, world.spells.catalog.info(SpellEngine.DEVOTION_AURA), world.nowMs());
        run(1_000);
        assertEquals(List.of(4, 5, 6, 7, 8), with(paladin));
        assertFalse(p.hasAura(SpellEngine.DEVOTION_AURA));
    }

    private List<Integer> with(Unit from) {
        return IntStream.range(0, 9).filter(slot -> body(slot).auras.stream().anyMatch(a ->
                a.spellId() == SpellEngine.DEVOTION_AURA && a.casterGuid() == from.guid)).boxed().toList();
    }

    /** TP-SL34-999. */
    @Test
    void aSavedRaidComesBackAndGoesAlongWithPlay() {
        alts();
        command(".companion", "raid", "on");
        ALTS.forEach(name -> command(".companion", "summon", name));
        world.companions.saveParty(world, p);
        command(".companion", "raid", "off");
        command(".companion", "dismiss");
        assertEquals(0, CompanionService.companionCount(p));
        world.companions.summonParty(world, p);
        assertEquals(9, CompanionService.companionCount(p));

        assertEquals("Playing as companion.",
                org.tbc.world.companion.CompanionIdentityTransfer.begin(world, client.session(), 5));
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);
        Player played = client.session().player();
        assertEquals(ALTS.get(5), played.name);
        assertNotNull(played.companions[8]);
        assertEquals(9, CompanionService.companionCount(played), "the former player is the ninth");
    }

    /** TP-SL34-878. */
    @Test
    void companionsLearnFromAKillInAGroupWithOtherPlayers() {
        alts();
        command(".companion", "summon", ALTS.get(0));
        join(0);
        Creature foe = npc(MONSTER, 5);
        foe.level = 1;
        foe.taggedBy = p.guid;
        int before = p.companions[0].snapshot().experience.xp;
        int mine = p.experience.xp;
        world.onCreatureKilled(p, foe);
        assertTrue(p.experience.xp > mine);
        assertEquals(p.experience.xp - mine, p.companions[0].snapshot().experience.xp - before);
    }
}
