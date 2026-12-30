package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.pvp.Honor;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL22-* from honor.md / inspect-duel.md */
class Slice22P0Test {
    private static final Account ACC_A =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account ACC_B =
            new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86");

    @Test
    void tpSl22HonorCapAndMidnight() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Killer");
        WowClientDouble b = login(world, ACC_B, "Victim");
        Player killer = a.session().player();
        Player victim = b.session().player();
        killer.honorPoints = 74990;
        a.clear();
        Honor.reward(killer, a.session(), victim.guid, 20);
        byte[] credit = lastPayload(a, Opcodes.SMSG_PVP_CREDIT);
        assertEquals(20, WowClientDouble.u32le(credit, 0));
        assertEquals(victim.guid, WowClientDouble.u64le(credit, 4));
        assertEquals(Honor.MAX_HONOR_POINTS, killer.honorPoints);
        Honor.midnightRoll(killer);
        assertEquals(0, killer.honorToday);
        assertEquals(20, killer.honorYesterday);
    }

    @Test
    void tpSl22InspectPackedGuid() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Killer");
        WowClientDouble b = login(world, ACC_B, "Victim");
        Player victim = b.session().player();
        a.clear();
        WowBuffer insp = new WowBuffer(8);
        insp.putU64(victim.guid);
        a.handle(world, Opcodes.CMSG_INSPECT, insp.array());
        WowBuffer tal = new WowBuffer(lastPayload(a, Opcodes.SMSG_INSPECT_TALENT));
        assertEquals(victim.guid, tal.getPackedGuid());
        assertEquals(0x3D, tal.getU32());
        WowBuffer hon = new WowBuffer(8);
        hon.putU64(victim.guid);
        a.handle(world, Opcodes.MSG_INSPECT_HONOR_STATS, hon.array());
        WowBuffer hs = new WowBuffer(lastPayload(a, Opcodes.MSG_INSPECT_HONOR_STATS));
        assertEquals(victim.guid, hs.getU64());
    }

    @Test
    void tpSl22DuelCountdownOutOfBounds() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Killer");
        WowClientDouble b = login(world, ACC_B, "Victim");
        a.session().player().selection = b.session().player().guid;
        WowBuffer go = new WowBuffer(8);
        go.putU64(7);
        a.handle(world, Opcodes.CMSG_GAMEOBJ_USE, go.array());
        assertTrue(b.saw(Opcodes.SMSG_DUEL_REQUESTED));
        a.clear();
        a.handle(world, Opcodes.CMSG_DUEL_ACCEPTED, new byte[0]);
        assertEquals(3000, WowClientDouble.u32le(lastPayload(a, Opcodes.SMSG_DUEL_COUNTDOWN), 0));
        a.clear();
        a.heartbeat(world, 1000, 1000, 0, 0);
        assertTrue(a.saw(Opcodes.SMSG_DUEL_OUTOFBOUNDS));
    }

    /**
     * TP-SL22-008 — HandleDuelCancelledOpcode when startTime is 0.
     * After SMSG_DUEL_REQUESTED, the target CMSG_DUEL_CANCELLED sends SMSG_DUEL_COMPLETE
     * uint8 0 to both and no SMSG_DUEL_WINNER (DuelComplete DUEL_INTERRUPTED).
     */
    @Test
    void tpSl22DuelDeclined() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Killer");
        WowClientDouble b = login(world, ACC_B, "Victim");
        Player initiator = a.session().player();
        Player target = b.session().player();
        initiator.selection = target.guid;
        WowBuffer go = new WowBuffer(8);
        go.putU64(7);
        a.handle(world, Opcodes.CMSG_GAMEOBJ_USE, go.array());
        assertTrue(b.saw(Opcodes.SMSG_DUEL_REQUESTED));
        a.clear();
        b.clear();
        WowBuffer cancel = new WowBuffer(8);
        cancel.putU64(initiator.guid);
        b.handle(world, Opcodes.CMSG_DUEL_CANCELLED, cancel.array());
        assertEquals(0, lastPayload(a, Opcodes.SMSG_DUEL_COMPLETE)[0] & 0xFF);
        assertEquals(0, lastPayload(b, Opcodes.SMSG_DUEL_COMPLETE)[0] & 0xFF);
        assertFalse(a.saw(Opcodes.SMSG_DUEL_WINNER));
        assertFalse(b.saw(Opcodes.SMSG_DUEL_WINNER));
        assertNull(initiator.duel.duelOpponent);
        assertNull(target.duel.duelOpponent);
    }

    /**
     * TP-SL22-008 — HandleDuelCancelledOpcode after startTime. Accept, wait 3 seconds,
     * then cancel: SMSG_DUEL_COMPLETE 1 and SMSG_DUEL_WINNER (inspect-duel.md).
     */
    @Test
    void tpSl22DuelForfeit() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Killer");
        WowClientDouble b = login(world, ACC_B, "Victim");
        Player initiator = a.session().player();
        Player target = b.session().player();
        initiator.selection = target.guid;
        WowBuffer go = new WowBuffer(8);
        go.putU64(7);
        a.handle(world, Opcodes.CMSG_GAMEOBJ_USE, go.array());
        WowBuffer accept = new WowBuffer(8);
        accept.putU64(initiator.guid);
        b.handle(world, Opcodes.CMSG_DUEL_ACCEPTED, accept.array());
        world.advanceMs(3000);
        world.tick(3000);
        a.clear();
        b.clear();
        WowBuffer cancel = new WowBuffer(8);
        cancel.putU64(initiator.guid);
        b.handle(world, Opcodes.CMSG_DUEL_CANCELLED, cancel.array());
        assertEquals(1, lastPayload(a, Opcodes.SMSG_DUEL_COMPLETE)[0] & 0xFF);
        assertEquals(1, lastPayload(b, Opcodes.SMSG_DUEL_COMPLETE)[0] & 0xFF);
        WowBuffer win = new WowBuffer(lastPayload(a, Opcodes.SMSG_DUEL_WINNER));
        assertEquals(0, win.getU8());
        assertEquals("Killer", win.getCString());
        assertEquals("Victim", win.getCString());
        assertNull(initiator.duel.duelOpponent);
        assertNull(target.duel.duelOpponent);
    }

    /**
     * TP-SL22-008 — HandleDuelCancelledOpcode after startTime casts Beg 7267 on the forfeiter
     * before DuelComplete (inspect-duel.md; DuelHandler.cpp CastSpell 7267 TRIGGERED).
     */
    @Test
    void tpSl22DuelForfeitCastsBegSpell() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Killer");
        WowClientDouble b = login(world, ACC_B, "Victim");
        Player initiator = a.session().player();
        Player target = b.session().player();
        initiator.selection = target.guid;
        WowBuffer go = new WowBuffer(8);
        go.putU64(7);
        a.handle(world, Opcodes.CMSG_GAMEOBJ_USE, go.array());
        WowBuffer accept = new WowBuffer(8);
        accept.putU64(initiator.guid);
        b.handle(world, Opcodes.CMSG_DUEL_ACCEPTED, accept.array());
        world.advanceMs(3000);
        world.tick(3000);
        a.clear();
        b.clear();
        WowBuffer cancel = new WowBuffer(8);
        cancel.putU64(initiator.guid);
        b.handle(world, Opcodes.CMSG_DUEL_CANCELLED, cancel.array());
        WowBuffer spellGo = new WowBuffer(lastPayload(b, Opcodes.SMSG_SPELL_GO));
        spellGo.getPackedGuid();
        spellGo.getPackedGuid();
        assertEquals(7267, spellGo.getU32());
    }

    /**
     * TP-SL22-008 — Player::DuelComplete removes the arbiter GO.
     * SMSG_DESTROY_OBJECT is the raw guid from SMSG_DUEL_REQUESTED (update-object.md).
     */
    @Test
    void tpSl22DuelArbiterDespawn() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Killer");
        WowClientDouble b = login(world, ACC_B, "Victim");
        Player initiator = a.session().player();
        Player target = b.session().player();
        initiator.selection = target.guid;
        WowBuffer go = new WowBuffer(8);
        go.putU64(7);
        a.handle(world, Opcodes.CMSG_GAMEOBJ_USE, go.array());
        assertEquals(7L, WowClientDouble.u64le(lastPayload(b, Opcodes.SMSG_DUEL_REQUESTED), 0));
        a.clear();
        b.clear();
        WowBuffer cancel = new WowBuffer(8);
        cancel.putU64(initiator.guid);
        b.handle(world, Opcodes.CMSG_DUEL_CANCELLED, cancel.array());
        assertEquals(7L, WowClientDouble.u64le(lastPayload(a, Opcodes.SMSG_DESTROY_OBJECT), 0));
        assertEquals(7L, WowClientDouble.u64le(lastPayload(b, Opcodes.SMSG_DESTROY_OBJECT), 0));
    }

    @Test
    void tpSl22SetTitleWhenKnownShouldSetChosenTitle() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "Titled");
        Player p = client.session().player();
        p.knownTitles.add(1);
        client.clear();
        WowBuffer in = new WowBuffer(4);
        in.putU32(1);
        client.handle(world, Opcodes.CMSG_SET_TITLE, in.array());
        assertEquals(1, p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_CHOSEN_TITLE));
        assertTrue(client.saw(Opcodes.SMSG_UPDATE_OBJECT) || client.saw(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT));
    }

    @Test
    void tpSl22InspectArenaTeams() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "Viewer");
        WowClientDouble b = login(world, ACC_B, "Target");
        Player target = b.session().player();
        org.tbc.world.entity.ArenaTeam team = new org.tbc.world.entity.ArenaTeam();
        team.id = 42;
        team.slot = 0;
        team.rating = 1600;
        team.gamesSeason = 20;
        team.winsSeason = 12;
        org.tbc.world.entity.ArenaTeam.Member mem = new org.tbc.world.entity.ArenaTeam.Member();
        mem.gamesSeason = 10;
        mem.personalRating = 1500;
        team.members.put(target.guid, mem);
        world.objectMgr.arenaTeams.put(team.id, team);
        target.arenaTeam = team.id;
        a.clear();
        WowBuffer in = new WowBuffer(8);
        in.putU64(target.guid);
        a.handle(world, Opcodes.MSG_INSPECT_ARENA_TEAMS, in.array());
        WowBuffer out = new WowBuffer(lastPayload(a, Opcodes.MSG_INSPECT_ARENA_TEAMS));
        assertEquals(target.guid, out.getU64());
        assertEquals(0, out.getU8());
        assertEquals(42, out.getU32());
        assertEquals(1600, out.getU32());
        assertEquals(20, out.getU32());
        assertEquals(12, out.getU32());
        assertEquals(10, out.getU32());
        assertEquals(1500, out.getU32());
    }

    @Test
    void tpSl22TogglePvpWhenEmptyShouldSetDesiredAndUnitPvp() {
        World world = World.inMemory();
        WowClientDouble client = login(world, ACC_A, "Pvper");
        Player p = client.session().player();
        client.clear();
        client.handle(world, Opcodes.CMSG_TOGGLE_PVP, new byte[0]);
        int flags = p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS);
        assertEquals(Player.PLAYER_FLAGS_PVP_DESIRED, flags & Player.PLAYER_FLAGS_PVP_DESIRED);
        int unitFlags = p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_FLAGS);
        assertEquals(org.tbc.world.entity.Unit.UNIT_FLAG_PVP, unitFlags & org.tbc.world.entity.Unit.UNIT_FLAG_PVP);
        assertTrue(client.saw(Opcodes.SMSG_UPDATE_OBJECT) || client.saw(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT));
    }

    /**
     * TP-SL22-007 — after duel countdown, CMSG_ATTACKSWING the opponent deals packed
     * SMSG_ATTACKERSTATEUPDATE + UNIT_FIELD_HEALTH to both; a killing blow stops at 1 HP
     * with SMSG_DUEL_COMPLETE 1 and SMSG_DUEL_WINNER 0 (inspect-duel.md; Unit.cpp duel_hasEnded).
     */
    @Test
    void tpSl22DuelMeleeDamageAndWinner() {
        World world = World.inMemory();
        WowClientDouble a = login(world, ACC_A, "DuelistA");
        WowClientDouble b = login(world, ACC_B, "DuelistB");
        Player attacker = a.session().player();
        Player opponent = b.session().player();
        opponent.relocate(attacker.x, attacker.y, attacker.z, attacker.o);
        attacker.selection = opponent.guid;
        WowBuffer go = new WowBuffer(8);
        go.putU64(7);
        a.handle(world, Opcodes.CMSG_GAMEOBJ_USE, go.array());
        a.handle(world, Opcodes.CMSG_DUEL_ACCEPTED, new byte[0]);
        world.advanceMs(3000);
        opponent.setHealth(2);
        a.clear();
        b.clear();
        a.attackSwing(world, opponent.guid);
        int delay = attacker.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        if (delay <= 0) {
            delay = 2000;
        }
        for (int i = 0; i < 20 && !a.saw(Opcodes.SMSG_DUEL_COMPLETE); i++) {
            world.advanceMs(delay);
            a.session().tick(world, delay);
        }
        byte[] log = lastPayload(a, Opcodes.SMSG_ATTACKERSTATEUPDATE);
        long packedAttacker = packedGuid(log, 4);
        int afterAttacker = packedGuidEnd(log, 4);
        long packedVictim = packedGuid(log, afterAttacker);
        assertEquals(attacker.guid, packedAttacker);
        assertEquals(opponent.guid, packedVictim);
        assertTrue(WowClientDouble.u32le(log, packedGuidEnd(log, afterAttacker)) > 0);
        assertTrue(b.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE));
        assertEquals(1, a.valuesField(opponent.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(1, b.valuesField(opponent.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(1, opponent.health());
        assertFalse(opponent.ghost);
        assertEquals(1, lastPayload(a, Opcodes.SMSG_DUEL_COMPLETE)[0] & 0xFF);
        assertEquals(1, lastPayload(b, Opcodes.SMSG_DUEL_COMPLETE)[0] & 0xFF);
        WowBuffer win = new WowBuffer(lastPayload(a, Opcodes.SMSG_DUEL_WINNER));
        assertEquals(0, win.getU8());
        assertEquals("DuelistA", win.getCString());
        assertEquals("DuelistB", win.getCString());
        assertTrue(b.saw(Opcodes.SMSG_DUEL_WINNER));
        assertFalse(attacker.inCombat);
        assertFalse(opponent.inCombat);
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

    private static long packedGuid(byte[] p, int off) {
        int mask = p[off] & 0xFF;
        long guid = 0;
        int i = off + 1;
        for (int bit = 0; bit < 8; bit++) {
            if ((mask & (1 << bit)) != 0) {
                guid |= ((long) (p[i++] & 0xFF)) << (8 * bit);
            }
        }
        return guid;
    }

    private static int packedGuidEnd(byte[] p, int off) {
        int mask = p[off] & 0xFF;
        int i = off + 1;
        for (int bit = 0; bit < 8; bit++) {
            if ((mask & (1 << bit)) != 0) {
                i++;
            }
        }
        return i;
    }
}
