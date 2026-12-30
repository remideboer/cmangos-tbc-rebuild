package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.pvp.PvpObjectives;
import org.tbc.world.world.Account;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL23-* from battleground.md */
class Slice23P0Test {
    private static final Account ACC_A =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account ACC_B =
            new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86");
    private static final Account ACC_C =
            new Account(3, "THIRD", new byte[40], 3, 1, "Win", "x86");

    @Test
    void tpSl23PetitionRosterRating() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "Arena");
        Player p = client.session().player();
        client.clear();
        client.handle(world, Opcodes.CMSG_TURN_IN_PETITION, new byte[8]);
        assertEquals(1, p.arenaTeam);
        WowBuffer r = new WowBuffer(lastPayload(client, Opcodes.SMSG_ARENA_TEAM_ROSTER));
        r.getU32();
        r.getU32();
        r.getU32();
        assertEquals(p.guid, r.getU64());
        r.getU8();
        assertEquals(p.name, r.getCString());
        r.getU32();
        r.getU8();
        r.getU8();
        r.getU32();
        r.getU32();
        r.getU32();
        r.getU32();
        assertEquals(0, r.getU32(), "personalRating");
    }

    @Test
    void tpSl23PvpLogTypeBg() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "Arena");
        Player p = client.session().player();
        Teleports.teleport(world, p, 489, 0, 0, 0, 0);
        client.clear();
        client.handle(world, Opcodes.MSG_PVP_LOG_DATA, new byte[0]);
        byte[] log = lastPayload(client, Opcodes.MSG_PVP_LOG_DATA);
        assertEquals(0, log[0] & 0xFF, "BG type");
        assertEquals(0, log[1] & 0xFF, "not ended");
        assertEquals(0, WowClientDouble.u32le(log, 2), "scoreCount");
    }

    @Test
    void tpSl23PvpLogWhenNotInBgShouldIgnore() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "World");
        client.clear();
        client.handle(world, Opcodes.MSG_PVP_LOG_DATA, new byte[0]);
        assertTrue(client.opcodes.stream().noneMatch(op -> op == Opcodes.MSG_PVP_LOG_DATA));
    }

    @Test
    void tpSl23AfkThreeUniqueReporters() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Afk");
        WowClientDouble b = login(world, ACC_B, "Rep1");
        WowClientDouble c = login(world, ACC_C, "Rep2");
        Player target = a.session().player();
        WowBuffer report = new WowBuffer(8);
        report.putU64(target.guid);
        b.handle(world, Opcodes.CMSG_REPORT_PVP_AFK, report.array());
        c.handle(world, Opcodes.CMSG_REPORT_PVP_AFK, report.array());
        a.handle(world, Opcodes.CMSG_REPORT_PVP_AFK, report.array());
        assertTrue(target.auras.stream().anyMatch(aura -> aura.spellId() == PvpObjectives.IDLE_AFK));
    }

    @Test
    void tpSl23ArenaTeamInviteShouldSendInvitePacket() {
        World world = World.inMemory();
        WowClientDouble captain = login(world, ACC_A, "Captain");
        WowClientDouble invitee = login(world, ACC_B, "Invitee");
        Player cap = captain.session().player();
        Player inv = invitee.session().player();
        inv.level = 70;
        org.tbc.world.entity.ArenaTeam team = new org.tbc.world.entity.ArenaTeam();
        team.id = 7;
        team.slot = 0;
        team.name = "Glads";
        team.captainGuid = cap.guid;
        team.members.put(cap.guid, new org.tbc.world.entity.ArenaTeam.Member());
        world.objectMgr.arenaTeams.put(team.id, team);
        cap.arenaTeam = team.id;
        invitee.clear();
        WowBuffer in = new WowBuffer(32);
        in.putU32(team.id);
        in.putCString("Invitee");
        captain.handle(world, Opcodes.CMSG_ARENA_TEAM_INVITE, in.array());
        WowBuffer out = new WowBuffer(lastPayload(invitee, Opcodes.SMSG_ARENA_TEAM_INVITE));
        assertEquals("Captain", out.getCString());
        assertEquals("Glads", out.getCString());
        assertEquals(team.id, inv.arenaTeamIdInvited);
    }

    @Test
    void tpSl23ArenaTeamAcceptShouldJoinAndBroadcastEvent() {
        World world = World.inMemory();
        WowClientDouble captain = login(world, ACC_A, "Captain");
        WowClientDouble invitee = login(world, ACC_B, "Invitee");
        Player cap = captain.session().player();
        Player inv = invitee.session().player();
        inv.level = 70;
        org.tbc.world.entity.ArenaTeam team = new org.tbc.world.entity.ArenaTeam();
        team.id = 7;
        team.slot = 0;
        team.name = "Glads";
        team.captainGuid = cap.guid;
        team.members.put(cap.guid, new org.tbc.world.entity.ArenaTeam.Member());
        world.objectMgr.arenaTeams.put(team.id, team);
        cap.arenaTeam = team.id;
        inv.arenaTeamIdInvited = team.id;
        captain.clear();
        invitee.clear();
        invitee.handle(world, Opcodes.CMSG_ARENA_TEAM_ACCEPT, new byte[0]);
        assertEquals(team.id, inv.arenaTeam);
        assertEquals(0, inv.arenaTeamIdInvited);
        assertTrue(team.members.containsKey(inv.guid));
        WowBuffer ev = new WowBuffer(lastPayload(captain, Opcodes.SMSG_ARENA_TEAM_EVENT));
        assertEquals(3, ev.getU8());
        assertEquals(2, ev.getU8());
        assertEquals("Invitee", ev.getCString());
        assertEquals("Glads", ev.getCString());
        assertEquals(inv.guid, ev.getU64());
    }

    @Test
    void tpSl23ArenaTeamLeaveWhenMemberShouldBroadcastLeave() {
        World world = World.inMemory();
        WowClientDouble captain = login(world, ACC_A, "Captain");
        WowClientDouble member = login(world, ACC_B, "Member");
        Player cap = captain.session().player();
        Player mem = member.session().player();
        org.tbc.world.entity.ArenaTeam team = new org.tbc.world.entity.ArenaTeam();
        team.id = 7;
        team.slot = 0;
        team.name = "Glads";
        team.captainGuid = cap.guid;
        team.members.put(cap.guid, new org.tbc.world.entity.ArenaTeam.Member());
        team.members.put(mem.guid, new org.tbc.world.entity.ArenaTeam.Member());
        world.objectMgr.arenaTeams.put(team.id, team);
        cap.arenaTeam = team.id;
        mem.arenaTeam = team.id;
        captain.clear();
        member.clear();
        WowBuffer in = new WowBuffer(4);
        in.putU32(team.id);
        member.handle(world, Opcodes.CMSG_ARENA_TEAM_LEAVE, in.array());
        assertEquals(0, mem.arenaTeam);
        assertTrue(!team.members.containsKey(mem.guid));
        WowBuffer cmd = new WowBuffer(lastPayload(member, Opcodes.SMSG_ARENA_TEAM_COMMAND_RESULT));
        assertEquals(3, cmd.getU32());
        assertEquals("Glads", cmd.getCString());
        assertEquals("", cmd.getCString());
        assertEquals(0, cmd.getU32());
        WowBuffer ev = new WowBuffer(lastPayload(captain, Opcodes.SMSG_ARENA_TEAM_EVENT));
        assertEquals(4, ev.getU8());
        assertEquals(2, ev.getU8());
        assertEquals("Member", ev.getCString());
        assertEquals("Glads", ev.getCString());
        assertEquals(mem.guid, ev.getU64());
    }

    @Test
    void tpSl23ArenaTeamRemoveWhenCaptainShouldBroadcastRemove() {
        World world = World.inMemory();
        WowClientDouble captain = login(world, ACC_A, "Captain");
        WowClientDouble member = login(world, ACC_B, "Member");
        Player cap = captain.session().player();
        Player mem = member.session().player();
        org.tbc.world.entity.ArenaTeam team = new org.tbc.world.entity.ArenaTeam();
        team.id = 7;
        team.slot = 0;
        team.name = "Glads";
        team.captainGuid = cap.guid;
        team.members.put(cap.guid, new org.tbc.world.entity.ArenaTeam.Member());
        team.members.put(mem.guid, new org.tbc.world.entity.ArenaTeam.Member());
        world.objectMgr.arenaTeams.put(team.id, team);
        cap.arenaTeam = team.id;
        mem.arenaTeam = team.id;
        captain.clear();
        member.clear();
        WowBuffer in = new WowBuffer(32);
        in.putU32(team.id);
        in.putCString("Member");
        captain.handle(world, Opcodes.CMSG_ARENA_TEAM_REMOVE, in.array());
        assertEquals(0, mem.arenaTeam);
        assertTrue(!team.members.containsKey(mem.guid));
        WowBuffer ev = new WowBuffer(lastPayload(captain, Opcodes.SMSG_ARENA_TEAM_EVENT));
        assertEquals(5, ev.getU8());
        assertEquals(3, ev.getU8());
        assertEquals("Member", ev.getCString());
        assertEquals("Glads", ev.getCString());
        assertEquals("Captain", ev.getCString());
    }

    @Test
    void tpSl23ArenaTeamDisbandWhenCaptainShouldBroadcastDisbanded() {
        World world = World.inMemory();
        WowClientDouble captain = login(world, ACC_A, "Captain");
        WowClientDouble member = login(world, ACC_B, "Member");
        Player cap = captain.session().player();
        Player mem = member.session().player();
        org.tbc.world.entity.ArenaTeam team = new org.tbc.world.entity.ArenaTeam();
        team.id = 7;
        team.slot = 0;
        team.name = "Glads";
        team.captainGuid = cap.guid;
        team.members.put(cap.guid, new org.tbc.world.entity.ArenaTeam.Member());
        team.members.put(mem.guid, new org.tbc.world.entity.ArenaTeam.Member());
        world.objectMgr.arenaTeams.put(team.id, team);
        cap.arenaTeam = team.id;
        mem.arenaTeam = team.id;
        captain.clear();
        member.clear();
        WowBuffer in = new WowBuffer(4);
        in.putU32(team.id);
        captain.handle(world, Opcodes.CMSG_ARENA_TEAM_DISBAND, in.array());
        assertEquals(0, cap.arenaTeam);
        assertEquals(0, mem.arenaTeam);
        assertTrue(!world.objectMgr.arenaTeams.containsKey(7));
        WowBuffer ev = new WowBuffer(lastPayload(captain, Opcodes.SMSG_ARENA_TEAM_EVENT));
        assertEquals(8, ev.getU8());
        assertEquals(2, ev.getU8());
        assertEquals("Captain", ev.getCString());
        assertEquals("Glads", ev.getCString());
    }

    @Test
    void tpSl23ArenaTeamLeaderWhenCaptainShouldBroadcastLeaderChanged() {
        World world = World.inMemory();
        WowClientDouble captain = login(world, ACC_A, "Captain");
        WowClientDouble member = login(world, ACC_B, "Member");
        Player cap = captain.session().player();
        Player mem = member.session().player();
        org.tbc.world.entity.ArenaTeam team = new org.tbc.world.entity.ArenaTeam();
        team.id = 7;
        team.slot = 0;
        team.name = "Glads";
        team.captainGuid = cap.guid;
        team.members.put(cap.guid, new org.tbc.world.entity.ArenaTeam.Member());
        team.members.put(mem.guid, new org.tbc.world.entity.ArenaTeam.Member());
        world.objectMgr.arenaTeams.put(team.id, team);
        cap.arenaTeam = team.id;
        mem.arenaTeam = team.id;
        captain.clear();
        member.clear();
        WowBuffer in = new WowBuffer(32);
        in.putU32(team.id);
        in.putCString("Member");
        captain.handle(world, Opcodes.CMSG_ARENA_TEAM_LEADER, in.array());
        assertEquals(mem.guid, team.captainGuid);
        WowBuffer ev = new WowBuffer(lastPayload(captain, Opcodes.SMSG_ARENA_TEAM_EVENT));
        assertEquals(7, ev.getU8());
        assertEquals(3, ev.getU8());
        assertEquals("Captain", ev.getCString());
        assertEquals("Member", ev.getCString());
        assertEquals("Glads", ev.getCString());
    }

    @Test
    void tpSl23BgPlayerPositionsOnWsgShouldSendEmptyCarriers() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "Wsg");
        Player p = client.session().player();
        Teleports.teleport(world, p, 489, 0, 0, 0, 0);
        client.clear();
        client.handle(world, Opcodes.MSG_BATTLEGROUND_PLAYER_POSITIONS, new byte[0]);
        byte[] pos = lastPayload(client, Opcodes.MSG_BATTLEGROUND_PLAYER_POSITIONS);
        assertEquals(0, WowClientDouble.u32le(pos, 0));
        assertEquals(0, WowClientDouble.u32le(pos, 4));
    }

    @Test
    void tpSl23BattlefieldListShouldUsePlayerGuid() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "Lister");
        Player p = client.session().player();
        client.clear();
        WowBuffer in = new WowBuffer(4);
        in.putU32(2);
        client.handle(world, Opcodes.CMSG_BATTLEFIELD_LIST, in.array());
        WowBuffer out = new WowBuffer(lastPayload(client, Opcodes.SMSG_BATTLEFIELD_LIST));
        assertEquals(p.guid, out.getU64());
        assertEquals(2, out.getU32());
        assertEquals(0, out.getU8());
        assertEquals(0, out.getU32());
    }

    /**
     * TP-SL23-014 — HandleBattlemasterHelloOpcode. CMSG_BATTLEMASTER_HELLO raw creature guid
     * of WSG battlemaster 2302 → SMSG_BATTLEFIELD_LIST with that guid and bgTypeId 2
     * (battleground.md; battlemaster_entry).
     */
    @Test
    void tpSl23BattlemasterHelloSendsBattlefieldList() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "HelloBm");
        Player p = client.session().player();
        Creature bm = world.objectMgr.spawnCreature(2302, p.mapId, p.x, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(bm);
        client.clear();
        WowBuffer in = new WowBuffer(8);
        in.putU64(bm.guid);
        client.handle(world, Opcodes.CMSG_BATTLEMASTER_HELLO, in.array());
        WowBuffer out = new WowBuffer(lastPayload(client, Opcodes.SMSG_BATTLEFIELD_LIST));
        assertEquals(bm.guid, out.getU64());
        assertEquals(2, out.getU32());
        assertEquals(0, out.getU8());
        assertEquals(0, out.getU32());
    }

    @Test
    void tpSl23AreaSpiritHealerQueryShouldSendTime() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "Ghost");
        Player p = client.session().player();
        Teleports.teleport(world, p, 489, 0, 0, 0, 0);
        Creature healer = world.objectMgr.spawnCreature(6, 489, p.x, p.y, p.z, p.o, world.scripts);
        healer.npcFlags = 0x00008000;
        healer.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_NPC_FLAGS, healer.npcFlags);
        world.map(p.mapId, p.instanceId).add(healer);
        client.clear();
        WowBuffer in = new WowBuffer(8);
        in.putU64(healer.guid);
        client.handle(world, Opcodes.CMSG_AREA_SPIRIT_HEALER_QUERY, in.array());
        WowBuffer out = new WowBuffer(lastPayload(client, Opcodes.SMSG_AREA_SPIRIT_HEALER_TIME));
        assertEquals(healer.guid, out.getU64());
        assertEquals(0, out.getU32());
    }

    /**
     * TP-SL23-014 — HandleBattlefieldStatusOpcode. Empty C2S resends the occupied
     * queue slot (battleground.md SMSG_BATTLEFIELD_STATUS).
     */
    @Test
    void tpSl23BattlefieldStatusResendsQueue() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "Queued");
        client.battlemasterJoin(world);
        client.clear();
        client.handle(world, Opcodes.CMSG_BATTLEFIELD_STATUS, new byte[0]);
        WowBuffer out = new WowBuffer(lastPayload(client, Opcodes.SMSG_BATTLEFIELD_STATUS));
        assertEquals(0, out.getU32());
        assertEquals((0x0DL << 8) | (2L << 16) | (0x1F90L << 48), out.getU64());
        assertEquals(0, out.getU32());
        assertEquals(0, out.getU8());
        assertEquals(2, out.getU32());
        assertEquals(489, out.getU32());
        assertEquals(80_000, out.getU32());
    }

    private static WowClientDouble login(World world, Account acc, String name) {
        WowClientDouble client = new WowClientDouble();
        client.connect(acc);
        Player created = world.characters.create(acc.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        return client;
    }

    private static byte[] lastPayload(WowClientDouble client, int opcode) {
        for (int i = client.opcodes.size() - 1; i >= 0; i--) {
            if (client.opcodes.get(i) == opcode) {
                return client.payloads.get(i);
            }
        }
        throw new AssertionError("missing opcode " + opcode);
    }
}
