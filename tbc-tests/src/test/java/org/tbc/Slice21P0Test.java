package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.GuildBankHandler;
import org.tbc.world.session.GuildHandler;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL21-* from guild.md / group.md */
class Slice21P0Test {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @Test
    void tpSl21GuildQueryResponse() {
        World world = World.inMemory();
        WowClientDouble client = login(world, "Guilded");
        Player p = client.session().player();
        p.guildId = 1;
        p.guildName = "Plates";
        client.clear();
        WowBuffer q = new WowBuffer(4);
        q.putU32(1);
        client.handle(world, Opcodes.CMSG_GUILD_QUERY, q.array());
        WowBuffer g = new WowBuffer(lastPayload(client, Opcodes.SMSG_GUILD_QUERY_RESPONSE));
        assertEquals(1, g.getU32());
        assertEquals("Plates", g.getCString());
    }

    @Test
    void tpSl21GuildBankTabPermissions() {
        World world = World.inMemory();
        WowClientDouble client = login(world, "Guilded");
        Player p = client.session().player();
        client.guildCreate(world, "Plates");
        p.setMoney(GuildBankHandler.TAB_PRICE + 7);
        client.clear();
        client.handle(world, Opcodes.CMSG_GUILD_BANK_BUY_TAB, new byte[9]);
        assertEquals(GuildBankHandler.TAB_PRICE + 7 - GuildBankHandler.TAB_PRICE, p.money);
        byte[] perm = lastPayload(client, Opcodes.MSG_GUILD_PERMISSIONS);
        assertEquals(1, perm[12] & 0xFF);
        assertTrue(perm.length >= 13 + GuildBankHandler.GUILD_BANK_MAX_TABS * 8);
    }

    @Test
    void tpSl21RollAndPing() {
        World world = World.inMemory();
        WowClientDouble client = login(world, "Guilded");
        Player p = client.session().player();
        client.clear();
        WowBuffer roll = new WowBuffer(8);
        roll.putU32(1);
        roll.putU32(100);
        client.handle(world, Opcodes.MSG_RANDOM_ROLL, roll.array());
        byte[] r = lastPayload(client, Opcodes.MSG_RANDOM_ROLL);
        assertEquals(1, WowClientDouble.u32le(r, 0));
        assertEquals(100, WowClientDouble.u32le(r, 4));
        int rolled = WowClientDouble.u32le(r, 8);
        assertTrue(rolled >= 1 && rolled <= 100);
        assertEquals(p.guid, WowClientDouble.u64le(r, 12));
        WowBuffer ping = new WowBuffer(8);
        ping.putFloat(1.5f);
        ping.putFloat(2.5f);
        client.handle(world, Opcodes.MSG_MINIMAP_PING, ping.array());
        byte[] pingP = lastPayload(client, Opcodes.MSG_MINIMAP_PING);
        assertEquals(p.guid, WowClientDouble.u64le(pingP, 0));
        assertEquals(1.5f, WowClientDouble.floatle(pingP, 8), 0.01);
        assertEquals(2.5f, WowClientDouble.floatle(pingP, 12), 0.01);
    }

    @Test
    void tpSl21PetitionShowList() {
        World world = World.inMemory();
        WowClientDouble client = login(world, "Buyer");
        Player p = client.session().player();
        org.tbc.world.entity.Creature npc = null;
        for (org.tbc.world.entity.Creature c : world.map(0, 0).creatures.values()) {
            if (c.entry == org.tbc.world.content.Content.NPC_REBECCA_LAUGHLIN) {
                npc = c;
                break;
            }
        }
        assertTrue(npc != null);
        p.relocate(npc.x, npc.y, npc.z, npc.o);
        client.clear();
        WowBuffer in = new WowBuffer(8);
        in.putU64(npc.guid);
        client.handle(world, Opcodes.CMSG_PETITION_SHOWLIST, in.array());
        WowBuffer out = new WowBuffer(lastPayload(client, Opcodes.SMSG_PETITION_SHOWLIST));
        assertEquals(npc.guid, out.getU64());
        assertEquals(1, out.getU8());
        assertEquals(1, out.getU32());
        assertEquals(org.tbc.world.content.Content.ITEM_GUILD_CHARTER, out.getU32());
        assertEquals(org.tbc.world.content.Content.CHARTER_DISPLAY_ID, out.getU32());
        assertEquals(org.tbc.world.content.Content.GUILD_CHARTER_COST, out.getU32());
        assertEquals(0, out.getU32());
        assertEquals(9, out.getU32());
    }

    @Test
    void tpSl21PetitionShowSignatures() {
        World world = World.inMemory();
        WowClientDouble a = login(world, "Owner");
        WowClientDouble b = new WowClientDouble();
        b.connect(new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"));
        Player pb = world.characters.create(2, "Signer", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        b.login(world, pb.guid);
        Player owner = a.session().player();
        owner.setMoney(org.tbc.world.content.Content.GUILD_CHARTER_COST);
        org.tbc.world.entity.Creature npc = petitioner(world);
        owner.relocate(npc.x, npc.y, npc.z, npc.o);
        b.session().player().relocate(npc.x, npc.y, npc.z, npc.o);
        a.petitionBuy(world, npc.guid, "SignList", 1);
        long petition = charterGuid(owner);
        b.petitionSign(world, petition);
        a.clear();
        WowBuffer show = new WowBuffer(8);
        show.putU64(petition);
        a.handle(world, Opcodes.CMSG_PETITION_SHOW_SIGNATURES, show.array());
        WowBuffer out = new WowBuffer(lastPayload(a, Opcodes.SMSG_PETITION_SHOW_SIGNATURES));
        assertEquals(petition, out.getU64());
        assertEquals(owner.guid, out.getU64());
        assertEquals((int) petition, out.getU32());
        assertEquals(1, out.getU8());
        assertEquals(b.session().player().guid, out.getU64());
        assertEquals(0, out.getU32());
    }

    @Test
    void tpSl21GuildPromote() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        mate.guildAccept(world);
        lead.clear();
        mate.clear();
        WowBuffer in = new WowBuffer(16);
        in.putCString("Mate");
        lead.handle(world, Opcodes.CMSG_GUILD_PROMOTE, in.array());
        WowBuffer g = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(0, g.getU8());
        assertEquals(3, g.getU8());
        assertEquals("Lead", g.getCString());
        assertEquals("Mate", g.getCString());
        assertEquals("Member", g.getCString());
        assertEquals(0, g.remaining());
        WowBuffer b = new WowBuffer(lastPayload(mate, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(0, b.getU8());
        assertEquals(3, b.getU8());
        assertEquals("Lead", b.getCString());
        assertEquals("Mate", b.getCString());
        assertEquals("Member", b.getCString());
        assertEquals(0, b.remaining());
    }

    /**
     * TP-SL21-018 — HandleGuildDeclineOpcode. After SMSG_GUILD_INVITE, CMSG_GUILD_DECLINE
     * sends SMSG_GUILD_DECLINE (decliner name) to the online inviter and clears the invite (guild.md).
     */
    @Test
    void tpSl21GuildDecline() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        assertTrue(mate.saw(Opcodes.SMSG_GUILD_INVITE));
        assertEquals(lead.session().player().guildId, mate.session().player().guildIdInvited);
        lead.clear();
        mate.clear();
        mate.handle(world, Opcodes.CMSG_GUILD_DECLINE, new byte[0]);
        WowBuffer d = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_DECLINE));
        assertEquals("Mate", d.getCString());
        assertEquals(0, d.remaining());
        assertFalse(mate.saw(Opcodes.SMSG_GUILD_DECLINE));
        assertEquals(0, mate.session().player().guildIdInvited);
        assertEquals(0, mate.session().player().guildId);
    }

    /**
     * TP-SL21-018 — HandleGuildInfoOpcode. CMSG_GUILD_INFO sends SMSG_GUILD_INFO:
     * name, created day/month/year, member count, account count (guild.md).
     */
    @Test
    void tpSl21GuildInfo() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        java.time.LocalDate today = java.time.LocalDate.now();
        lead.clear();
        lead.handle(world, Opcodes.CMSG_GUILD_INFO, new byte[0]);
        WowBuffer g = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_INFO));
        assertEquals("Plates", g.getCString());
        assertEquals(today.getDayOfMonth(), g.getU32());
        assertEquals(today.getMonthValue(), g.getU32());
        assertEquals(today.getYear(), g.getU32());
        assertEquals(1, g.getU32());
        assertEquals(1, g.getU32());
        assertEquals(0, g.remaining());
    }

    /**
     * TP-SL21-018 — HandleGuildRosterOpcode. After the motd is set, CMSG_GUILD_ROSTER
     * sends SMSG_GUILD_ROSTER with that motd and the member name (guild.md).
     */
    @Test
    void tpSl21GuildRoster() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        WowBuffer motd = new WowBuffer(16);
        motd.putCString("Stay grouped");
        lead.handle(world, Opcodes.CMSG_GUILD_MOTD, motd.array());
        lead.clear();
        lead.handle(world, Opcodes.CMSG_GUILD_ROSTER, new byte[0]);
        WowBuffer r = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_ROSTER));
        assertEquals(1, r.getU32());
        assertEquals("Stay grouped", r.getCString());
        assertEquals("", r.getCString());
        int ranks = r.getU32();
        assertTrue(ranks >= 1);
        for (int i = 0; i < ranks; i++) {
            r.getU32();
            r.getU32();
            for (int t = 0; t < 6; t++) {
                r.getU32();
                r.getU32();
            }
        }
        assertEquals(lead.session().player().guid, r.getU64());
        assertEquals(1, r.getU8());
        assertEquals("Lead", r.getCString());
    }

    /**
     * TP-SL21-018 — HandleGuildDemoteOpcode. After a promote off the lowest rank,
     * CMSG_GUILD_DEMOTE broadcasts GE_DEMOTION with the new rank name (guild.md).
     */
    @Test
    void tpSl21GuildDemote() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        mate.guildAccept(world);
        WowBuffer up = new WowBuffer(16);
        up.putCString("Mate");
        lead.handle(world, Opcodes.CMSG_GUILD_PROMOTE, up.array());
        lead.clear();
        mate.clear();
        WowBuffer in = new WowBuffer(16);
        in.putCString("Mate");
        lead.handle(world, Opcodes.CMSG_GUILD_DEMOTE, in.array());
        WowBuffer g = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(1, g.getU8());
        assertEquals(3, g.getU8());
        assertEquals("Lead", g.getCString());
        assertEquals("Mate", g.getCString());
        assertEquals("Initiate", g.getCString());
        assertEquals(0, g.remaining());
        WowBuffer b = new WowBuffer(lastPayload(mate, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(1, b.getU8());
        assertEquals(3, b.getU8());
        assertEquals("Lead", b.getCString());
        assertEquals("Mate", b.getCString());
        assertEquals("Initiate", b.getCString());
        assertEquals(0, b.remaining());
    }

    /**
     * TP-SL21-018 — HandleGuildLeaveOpcode. A non-leader CMSG_GUILD_LEAVE gets
     * GUILD_QUIT_S and the remaining members see GE_LEFT with the leaver guid (guild.md).
     */
    @Test
    void tpSl21GuildLeave() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        mate.guildAccept(world);
        lead.clear();
        mate.clear();
        mate.handle(world, Opcodes.CMSG_GUILD_LEAVE, new byte[0]);
        WowBuffer quit = new WowBuffer(lastPayload(mate, Opcodes.SMSG_GUILD_COMMAND_RESULT));
        assertEquals(3, quit.getU32());
        assertEquals("Plates", quit.getCString());
        assertEquals(0, quit.getU32());
        assertEquals(0, quit.remaining());
        assertEquals(0, mate.session().player().guildId);
        WowBuffer ev = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(4, ev.getU8());
        assertEquals(1, ev.getU8());
        assertEquals("Mate", ev.getCString());
        assertEquals(mate.session().player().guid, ev.getU64());
        assertEquals(0, ev.remaining());
        assertFalse(mate.saw(Opcodes.SMSG_GUILD_EVENT));
    }

    /**
     * TP-SL21-018 — HandleGuildRemoveOpcode. Kicking a lower rank broadcasts
     * GE_REMOVED (kicked name, kicker name) to members who remain (guild.md).
     */
    @Test
    void tpSl21GuildRemove() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        mate.guildAccept(world);
        lead.clear();
        mate.clear();
        WowBuffer in = new WowBuffer(16);
        in.putCString("Mate");
        lead.handle(world, Opcodes.CMSG_GUILD_REMOVE, in.array());
        WowBuffer ev = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(5, ev.getU8());
        assertEquals(2, ev.getU8());
        assertEquals("Mate", ev.getCString());
        assertEquals("Lead", ev.getCString());
        assertEquals(0, ev.remaining());
        assertEquals(0, mate.session().player().guildId);
        assertFalse(mate.saw(Opcodes.SMSG_GUILD_EVENT));
    }

    /**
     * TP-SL21-018 — HandleGuildDisbandOpcode. The leader's CMSG_GUILD_DISBAND
     * broadcasts GE_DISBANDED and clears every member (guild.md).
     */
    @Test
    void tpSl21GuildDisband() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        mate.guildAccept(world);
        lead.clear();
        mate.clear();
        lead.handle(world, Opcodes.CMSG_GUILD_DISBAND, new byte[0]);
        WowBuffer ev = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(8, ev.getU8());
        assertEquals(0, ev.getU8());
        assertEquals(0, ev.remaining());
        WowBuffer mateEv = new WowBuffer(lastPayload(mate, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(8, mateEv.getU8());
        assertEquals(0, mateEv.getU8());
        assertEquals(0, mateEv.remaining());
        assertEquals(0, lead.session().player().guildId);
        assertEquals(0, mate.session().player().guildId);
    }

    /**
     * TP-SL21-018 — HandleGuildLeaderOpcode. CMSG_GUILD_LEADER broadcasts
     * GE_LEADER_CHANGED (old name, new name) and the roster ranks follow (guild.md).
     */
    @Test
    void tpSl21GuildLeader() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        mate.guildAccept(world);
        lead.clear();
        mate.clear();
        WowBuffer in = new WowBuffer(16);
        in.putCString("Mate");
        lead.handle(world, Opcodes.CMSG_GUILD_LEADER, in.array());
        WowBuffer ev = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(7, ev.getU8());
        assertEquals(2, ev.getU8());
        assertEquals("Lead", ev.getCString());
        assertEquals("Mate", ev.getCString());
        assertEquals(0, ev.remaining());
        WowBuffer mateEv = new WowBuffer(lastPayload(mate, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(7, mateEv.getU8());
        assertEquals(2, mateEv.getU8());
        assertEquals("Lead", mateEv.getCString());
        assertEquals("Mate", mateEv.getCString());
        assertEquals(0, mateEv.remaining());
        lead.clear();
        lead.handle(world, Opcodes.CMSG_GUILD_ROSTER, new byte[0]);
        WowBuffer r = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_ROSTER));
        assertEquals(2, r.getU32());
        r.getCString();
        r.getCString();
        int ranks = r.getU32();
        for (int i = 0; i < ranks; i++) {
            r.getU32();
            r.getU32();
            for (int t = 0; t < 6; t++) {
                r.getU32();
                r.getU32();
            }
        }
        assertEquals(lead.session().player().guid, r.getU64());
        r.getU8();
        assertEquals("Lead", r.getCString());
        assertEquals(1, r.getU32());
        r.getU8();
        r.getU8();
        r.getU8();
        r.getU32();
        r.getCString();
        r.getCString();
        assertEquals(mate.session().player().guid, r.getU64());
        r.getU8();
        assertEquals("Mate", r.getCString());
        assertEquals(0, r.getU32());
    }

    /**
     * TP-SL21-018 — HandleGuildSetPublicNoteOpcode. The note is the member's public
     * note on the SMSG_GUILD_ROSTER sent back to the officer (guild.md).
     */
    @Test
    void tpSl21GuildPublicNote() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        mate.guildAccept(world);
        lead.clear();
        WowBuffer in = new WowBuffer(32);
        in.putCString("Mate");
        in.putCString("Tank");
        lead.handle(world, Opcodes.CMSG_GUILD_SET_PUBLIC_NOTE, in.array());
        WowBuffer r = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_ROSTER));
        assertEquals(2, r.getU32());
        r.getCString();
        r.getCString();
        int ranks = r.getU32();
        for (int i = 0; i < ranks; i++) {
            r.getU32();
            r.getU32();
            for (int t = 0; t < 6; t++) {
                r.getU32();
                r.getU32();
            }
        }
        r.getU64();
        r.getU8();
        r.getCString();
        r.getU32();
        r.getU8();
        r.getU8();
        r.getU8();
        r.getU32();
        r.getCString();
        r.getCString();
        assertEquals(mate.session().player().guid, r.getU64());
        r.getU8();
        assertEquals("Mate", r.getCString());
        r.getU32();
        r.getU8();
        r.getU8();
        r.getU8();
        r.getU32();
        assertEquals("Tank", r.getCString());
        assertEquals("", r.getCString());
    }

    /**
     * TP-SL21-018 — HandleGuildSetOfficerNoteOpcode. A viewer with VIEWOFFNOTE
     * sees the officer note on the roster sent back (guild.md / Guild::Roster).
     */
    @Test
    void tpSl21GuildOfficerNote() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.guildCreate(world, "Plates");
        lead.guildInvite(world, "Mate");
        mate.guildAccept(world);
        lead.clear();
        WowBuffer in = new WowBuffer(32);
        in.putCString("Mate");
        in.putCString("Raid lead");
        lead.handle(world, Opcodes.CMSG_GUILD_SET_OFFICER_NOTE, in.array());
        WowBuffer r = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_ROSTER));
        assertEquals(2, r.getU32());
        r.getCString();
        r.getCString();
        int ranks = r.getU32();
        for (int i = 0; i < ranks; i++) {
            r.getU32();
            r.getU32();
            for (int t = 0; t < 6; t++) {
                r.getU32();
                r.getU32();
            }
        }
        r.getU64();
        r.getU8();
        r.getCString();
        r.getU32();
        r.getU8();
        r.getU8();
        r.getU8();
        r.getU32();
        r.getCString();
        r.getCString();
        assertEquals(mate.session().player().guid, r.getU64());
        r.getU8();
        assertEquals("Mate", r.getCString());
        r.getU32();
        r.getU8();
        r.getU8();
        r.getU8();
        r.getU32();
        assertEquals("", r.getCString());
        assertEquals("Raid lead", r.getCString());
    }

    /**
     * TP-SL21-018 — HandleGuildChangeInfoTextOpcode. CMSG_GUILD_INFO_TEXT is the
     * ginfo string on the next SMSG_GUILD_ROSTER (guild.md).
     */
    @Test
    void tpSl21GuildInfoText() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.clear();
        WowBuffer in = new WowBuffer(32);
        in.putCString("Raids on Friday");
        lead.handle(world, Opcodes.CMSG_GUILD_INFO_TEXT, in.array());
        lead.handle(world, Opcodes.CMSG_GUILD_ROSTER, new byte[0]);
        WowBuffer r = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_ROSTER));
        assertEquals(1, r.getU32());
        assertEquals("", r.getCString());
        assertEquals("Raids on Friday", r.getCString());
    }

    /**
     * TP-SL21-018 — HandleGuildBankQueryTab. After one purchased tab, querying tab 0
     * sends SMSG_GUILD_BANK_LIST with 98 empty slots (guild.md).
     */
    @Test
    void tpSl21GuildBankQueryTab() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.session().player().setMoney(GuildBankHandler.TAB_PRICE);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_BUY_TAB, new byte[9]);
        lead.clear();
        WowBuffer q = new WowBuffer(10);
        q.putU64(1);
        q.putU8(0);
        q.putU8(0);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_QUERY_TAB, q.array());
        WowBuffer list = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_BANK_LIST));
        assertEquals(0L, list.getU64());
        assertEquals(0, list.getU8());
        assertEquals(0xFFFFFFFF, list.getU32());
        assertEquals(0, list.getU8());
        assertEquals(98, list.getU8());
        assertEquals(0, list.getU8());
        assertEquals(0, list.getU32());
    }

    /**
     * TP-SL21-018 — HandleGuildBankUpdateTab. The first SMSG_GUILD_BANK_LIST is tab info
     * with the new name and icon (guild.md).
     */
    @Test
    void tpSl21GuildBankUpdateTab() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.session().player().setMoney(GuildBankHandler.TAB_PRICE);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_BUY_TAB, new byte[9]);
        lead.clear();
        WowBuffer in = new WowBuffer(32);
        in.putU64(1);
        in.putU8(0);
        in.putCString("Vault");
        in.putCString("INV_Misc_Coin_01");
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_UPDATE_TAB, in.array());
        byte[] tabInfo = null;
        for (int i = 0; i < lead.opcodes.size(); i++) {
            if (lead.opcodes.get(i) == Opcodes.SMSG_GUILD_BANK_LIST) {
                tabInfo = lead.payloads.get(i);
                break;
            }
        }
        assertTrue(tabInfo != null);
        WowBuffer list = new WowBuffer(tabInfo);
        assertEquals(0L, list.getU64());
        assertEquals(0, list.getU8());
        assertEquals(0xFFFFFFFF, list.getU32());
        assertEquals(1, list.getU8());
        assertEquals(1, list.getU8());
        assertEquals("Vault", list.getCString());
        assertEquals("INV_Misc_Coin_01", list.getCString());
        assertEquals(0, list.getU8());
        assertEquals(0, list.remaining());
    }

    /**
     * TP-SL21-018 — HandleGuildBankDepositMoney. Copper leaves the player and
     * shows as guild-bank money on SMSG_GUILD_BANK_LIST (guild.md).
     */
    @Test
    void tpSl21GuildBankDepositMoney() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.session().player().setMoney(GuildBankHandler.TAB_PRICE);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_BUY_TAB, new byte[9]);
        Player p = lead.session().player();
        p.setMoney(500);
        lead.clear();
        WowBuffer in = new WowBuffer(12);
        in.putU64(1);
        in.putU32(40);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_DEPOSIT_MONEY, in.array());
        WowBuffer list = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_BANK_LIST));
        assertEquals(40L, list.getU64());
        assertEquals(460, lead.valuesField(p.guid, org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COINAGE));
    }

    /**
     * TP-SL21-018 — HandleGuildBankWithdrawMoney. The guild master takes copper back
     * and the bank list shows the remainder (guild.md).
     */
    @Test
    void tpSl21GuildBankWithdrawMoney() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.session().player().setMoney(GuildBankHandler.TAB_PRICE);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_BUY_TAB, new byte[9]);
        Player p = lead.session().player();
        p.setMoney(500);
        WowBuffer deposit = new WowBuffer(12);
        deposit.putU64(1);
        deposit.putU32(40);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_DEPOSIT_MONEY, deposit.array());
        lead.clear();
        WowBuffer withdraw = new WowBuffer(12);
        withdraw.putU64(1);
        withdraw.putU32(15);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_WITHDRAW_MONEY, withdraw.array());
        WowBuffer list = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_BANK_LIST));
        assertEquals(25L, list.getU64());
        assertEquals(475, lead.valuesField(p.guid, org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COINAGE));
    }

    @Test
    void tpSl21GuildMotd() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.clear();
        WowBuffer in = new WowBuffer(16);
        in.putCString("Stay grouped");
        lead.handle(world, Opcodes.CMSG_GUILD_MOTD, in.array());
        WowBuffer g = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_EVENT));
        assertEquals(2, g.getU8());
        assertEquals(1, g.getU8());
        assertEquals("Stay grouped", g.getCString());
        assertEquals(0, g.remaining());
    }

    @Test
    void tpSl21GuildEmblem() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        Player p = lead.session().player();
        lead.guildCreate(world, "Plates");
        org.tbc.world.entity.Creature npc = petitioner(world);
        p.relocate(npc.x, npc.y, npc.z, npc.o);
        p.setMoney(100000);
        lead.clear();
        WowBuffer in = new WowBuffer(32);
        in.putU64(npc.guid);
        in.putU32(1);
        in.putU32(2);
        in.putU32(3);
        in.putU32(4);
        in.putU32(5);
        lead.handle(world, Opcodes.MSG_SAVE_GUILD_EMBLEM, in.array());
        assertEquals(0, WowClientDouble.u32le(lastPayload(lead, Opcodes.MSG_SAVE_GUILD_EMBLEM), 0));
        assertEquals(0, p.money);
        WowBuffer q = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_QUERY_RESPONSE));
        assertEquals(p.guildId, q.getU32());
        assertEquals("Plates", q.getCString());
        for (int i = 0; i < 10; i++) {
            q.getCString();
        }
        assertEquals(1, q.getU32());
        assertEquals(2, q.getU32());
        assertEquals(3, q.getU32());
        assertEquals(4, q.getU32());
        assertEquals(5, q.getU32());
    }

    @Test
    void tpSl21GuildBankLog() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.clear();
        lead.handle(world, Opcodes.MSG_GUILD_BANK_LOG_QUERY, new byte[]{6});
        WowBuffer g = new WowBuffer(lastPayload(lead, Opcodes.MSG_GUILD_BANK_LOG_QUERY));
        assertEquals(6, g.getU8());
        assertEquals(0, g.getU8());
        assertEquals(0, g.remaining());
    }

    @Test
    void tpSl21GuildBankText() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        Player p = lead.session().player();
        lead.guildCreate(world, "Plates");
        p.setMoney(GuildBankHandler.TAB_PRICE);
        lead.session().player().setMoney(GuildBankHandler.TAB_PRICE);
        lead.handle(world, Opcodes.CMSG_GUILD_BANK_BUY_TAB, new byte[9]);
        lead.clear();
        WowBuffer set = new WowBuffer(16);
        set.putU8(0);
        set.putCString("Rules");
        lead.handle(world, Opcodes.CMSG_SET_GUILD_BANK_TEXT, set.array());
        WowBuffer g = new WowBuffer(lastPayload(lead, Opcodes.MSG_QUERY_GUILD_BANK_TEXT));
        assertEquals(0, g.getU8());
        assertEquals("Rules", g.getCString());
        assertEquals(0, g.remaining());
    }

    @Test
    void tpSl21RaidInfo() {
        World world = World.inMemory();
        WowClientDouble client = login(world, "Lead");
        client.clear();
        client.handle(world, Opcodes.CMSG_REQUEST_RAID_INFO, new byte[0]);
        WowBuffer g = new WowBuffer(lastPayload(client, Opcodes.SMSG_RAID_INSTANCE_INFO));
        assertEquals(0, g.getU32());
        assertEquals(0, g.remaining());
    }

    @Test
    void tpSl21RaidAssistant() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.groupInvite(world, "Mate");
        mate.groupAccept(world);
        lead.handle(world, Opcodes.CMSG_GROUP_RAID_CONVERT, new byte[0]);
        lead.clear();
        mate.clear();
        WowBuffer in = new WowBuffer(9);
        in.putU64(mate.session().player().guid);
        in.putU8(1);
        lead.handle(world, Opcodes.CMSG_GROUP_ASSISTANT_LEADER, in.array());
        WowBuffer list = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GROUP_LIST));
        assertEquals(1, list.getU8());
        list.getU8();
        list.getU8();
        list.getU8();
        list.getU64();
        assertEquals(1, list.getU32());
        assertEquals("Mate", list.getCString());
        assertEquals(mate.session().player().guid, list.getU64());
        list.getU8();
        list.getU8();
        assertEquals(1, list.getU8());
    }

    @Test
    void tpSl21SubgroupSwap() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        WowClientDouble mate = loginOther(world, "Mate");
        lead.groupInvite(world, "Mate");
        mate.groupAccept(world);
        lead.handle(world, Opcodes.CMSG_GROUP_RAID_CONVERT, new byte[0]);
        WowBuffer move = new WowBuffer(16);
        move.putCString("Mate");
        move.putU8(1);
        lead.handle(world, Opcodes.CMSG_GROUP_CHANGE_SUB_GROUP, move.array());
        lead.clear();
        WowBuffer swap = new WowBuffer(16);
        swap.putCString("Lead");
        swap.putCString("Mate");
        lead.handle(world, Opcodes.CMSG_GROUP_SWAP_SUB_GROUP, swap.array());
        WowBuffer list = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GROUP_LIST));
        assertEquals(1, list.getU8());
        list.getU8();
        assertEquals(1, list.getU8());
        list.getU8();
        list.getU64();
        assertEquals(1, list.getU32());
        assertEquals("Mate", list.getCString());
        list.getU64();
        list.getU8();
        assertEquals(0, list.getU8());
    }

    @Test
    void tpSl21PetitionRename() {
        World world = World.inMemory();
        WowClientDouble client = login(world, "Renamer");
        Player p = client.session().player();
        p.setMoney(org.tbc.world.content.Content.GUILD_CHARTER_COST);
        org.tbc.world.entity.Creature npc = petitioner(world);
        p.relocate(npc.x, npc.y, npc.z, npc.o);
        client.petitionBuy(world, npc.guid, "OldName", 1);
        long petition = charterGuid(p);
        client.clear();
        WowBuffer rename = new WowBuffer(24);
        rename.putU64(petition);
        rename.putCString("NewName");
        client.handle(world, Opcodes.MSG_PETITION_RENAME, rename.array());
        WowBuffer out = new WowBuffer(lastPayload(client, Opcodes.MSG_PETITION_RENAME));
        assertEquals(petition, out.getU64());
        assertEquals("NewName", out.getCString());
    }

    @Test
    void tpSl21GuildRankWhenMasterRenamesShouldQueryResponse() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.clear();
        int rankId = 4; // Initiate
        WowBuffer in = new WowBuffer(128);
        in.putU32(rankId);
        in.putU32(GuildHandler.GR_RIGHT_GCHATLISTEN | GuildHandler.GR_RIGHT_GCHATSPEAK);
        in.putCString("Recruit");
        in.putU32(0);
        for (int t = 0; t < GuildBankHandler.GUILD_BANK_MAX_TABS; t++) {
            in.putU32(0);
            in.putU32(0);
        }
        lead.handle(world, Opcodes.CMSG_GUILD_RANK, in.array());
        WowBuffer q = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_QUERY_RESPONSE));
        assertEquals(lead.session().player().guildId, q.getU32());
        assertEquals("Plates", q.getCString());
        String[] ranks = new String[10];
        for (int i = 0; i < 10; i++) {
            ranks[i] = q.getCString();
        }
        assertEquals("Recruit", ranks[rankId]);
        assertTrue(lead.saw(Opcodes.SMSG_GUILD_ROSTER));
    }

    @Test
    void tpSl21GuildAddRankWhenMasterShouldAppendRank() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        lead.clear();
        WowBuffer in = new WowBuffer(16);
        in.putCString("Scout");
        lead.handle(world, Opcodes.CMSG_GUILD_ADD_RANK, in.array());
        WowBuffer q = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_QUERY_RESPONSE));
        q.getU32();
        q.getCString();
        String[] ranks = new String[10];
        for (int i = 0; i < 10; i++) {
            ranks[i] = q.getCString();
        }
        assertEquals("Scout", ranks[5]);
        assertTrue(lead.saw(Opcodes.SMSG_GUILD_ROSTER));
    }

    @Test
    void tpSl21GuildDelRankWhenAboveMinShouldRemoveLast() {
        World world = World.inMemory();
        WowClientDouble lead = login(world, "Lead");
        lead.guildCreate(world, "Plates");
        WowBuffer add = new WowBuffer(16);
        add.putCString("Scout");
        lead.handle(world, Opcodes.CMSG_GUILD_ADD_RANK, add.array());
        lead.clear();
        lead.handle(world, Opcodes.CMSG_GUILD_DEL_RANK, new byte[0]);
        WowBuffer q = new WowBuffer(lastPayload(lead, Opcodes.SMSG_GUILD_QUERY_RESPONSE));
        q.getU32();
        q.getCString();
        String[] ranks = new String[10];
        for (int i = 0; i < 10; i++) {
            ranks[i] = q.getCString();
        }
        assertEquals("Initiate", ranks[4]);
        assertEquals("", ranks[5]);
        assertTrue(lead.saw(Opcodes.SMSG_GUILD_ROSTER));
    }

    private static org.tbc.world.entity.Creature petitioner(World world) {
        for (org.tbc.world.entity.Creature c : world.map(0, 0).creatures.values()) {
            if (c.entry == org.tbc.world.content.Content.NPC_REBECCA_LAUGHLIN) {
                return c;
            }
        }
        throw new AssertionError("no petitioner");
    }

    private static long charterGuid(Player p) {
        for (org.tbc.world.entity.Item it : p.items.values()) {
            if (it.entry == org.tbc.world.content.Content.ITEM_GUILD_CHARTER) {
                return it.guid;
            }
        }
        throw new AssertionError("no charter");
    }

    private static WowClientDouble login(World world, String name) {
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        return client;
    }

    private static WowClientDouble loginOther(World world, String name) {
        WowClientDouble client = new WowClientDouble();
        client.connect(new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"));
        Player created = world.characters.create(2, name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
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
