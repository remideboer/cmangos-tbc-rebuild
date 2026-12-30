package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.CrossFaction;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.PlayerNames;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.world.World;

import java.util.List;

/**
 * Joining a party and leaving it: inviting, accepting, removing a member, handing over the lead, and what the others see
 * of a member. Layout: spec/03-protocol/packets/group.md
 *
 * <p>Changes when: the rules for who may join or be removed change. Raid groups and what a party does together are in
 * {@link GroupHandler}.
 * <p>Works with: {@link Group} (who is in it), {@link GroupHandler} (hands over the lead, and tells the rest of the raid),
 * {@code CompanionService} (brings the companions of whoever joins), {@link SocialState} (who invited).
 */
public final class PartyHandler {
    public static final int PARTY_OP_INVITE = 0;
    public static final int PARTY_OP_LEAVE = 2;
    public static final int ERR_PARTY_OK = 0;
    public static final int ERR_BAD_PLAYER_NAME = 1;
    public static final int ERR_TARGET_NOT_IN_GROUP = 2;
    public static final int ERR_GROUP_FULL = 4;
    public static final int ERR_ALREADY_IN_GROUP = 5;
    public static final int ERR_NOT_IN_GROUP = 6;
    public static final int ERR_NOT_LEADER = 7;
    public static final int ERR_WRONG_FACTION = 8;
    public static final int GROUP_UPDATE_FLAG_STATUS = 0x00000001;
    /** HandleRequestPartyMemberStatsOpcode no-pet mask (group.md 0x00040BFF). */
    public static final int GROUP_UPDATE_FULL_NO_PET = 0x00040BFF;

    private PartyHandler() {
    }

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_GROUP_INVITE, PartyHandler::groupInvite)
                .register(Opcodes.CMSG_GROUP_ACCEPT, (s, w, in) -> groupAccept(s, w))
                .register(Opcodes.CMSG_GROUP_DECLINE, (s, w, in) -> groupDecline(s))
                .register(Opcodes.CMSG_GROUP_UNINVITE, (s, w, in) -> groupUninvite(s, in))
                .register(Opcodes.CMSG_GROUP_UNINVITE_GUID, (s, w, in) -> groupUninviteGuid(s, in))
                .register(Opcodes.CMSG_GROUP_SET_LEADER, PartyHandler::groupSetLeader)
                .register(Opcodes.CMSG_GROUP_DISBAND, (s, w, in) -> groupDisband(s))
                .register(Opcodes.CMSG_REQUEST_PARTY_MEMBER_STATS, PartyHandler::requestPartyMemberStats);
    }

    public static void groupInvite(WorldSession s, World world, WowBuffer in) {
        String name = in.getCString();
        Player t = world.maps.playerByName(name);
        if (t == null || t.session == null) {
            partyResult(s, PARTY_OP_INVITE, name, ERR_BAD_PLAYER_NAME);
            return;
        }
        Player p = s.player();
        if (t.group != null) {
            partyResult(s, PARTY_OP_INVITE, name, ERR_ALREADY_IN_GROUP);
            return;
        }
        if (p.group != null && !p.group.manages(p)) {
            partyResult(s, PARTY_OP_INVITE, name, ERR_NOT_LEADER);
            return;
        }
        if (p.group != null && p.group.full()) {
            partyResult(s, PARTY_OP_INVITE, name, ERR_GROUP_FULL);
            return;
        }
        if (CrossFaction.keepsApart(p, t)) {
            partyResult(s, PARTY_OP_INVITE, name, ERR_WRONG_FACTION);
            return;
        }
        t.session.social().invite(p);
        WowBuffer inv = new WowBuffer(16);
        inv.putCString(p.name);
        t.session.send(Opcodes.SMSG_GROUP_INVITE, inv.array());
        partyResult(s, PARTY_OP_INVITE, name, ERR_PARTY_OK);
    }

    public static void groupAccept(WorldSession s, World world) {
        Player from = s.social().takePendingInvite();
        if (from == null || from.session == null) {
            return;
        }
        Player p = s.player();
        if (p.group != null) {
            partyResult(s, PARTY_OP_INVITE, "", ERR_ALREADY_IN_GROUP);
            return;
        }
        if (from.group == null) {
            Group made = new Group();
            made.leaderGuid = from.guid;
            made.looterGuid = from.guid;
            made.turnGuid = from.guid;
            made.leaderLastOnlineMs = world.nowMs();
            made.difficulty = from.difficulty;
            made.add(from);
        }
        if (from.group.full()) {
            partyResult(s, PARTY_OP_INVITE, "", ERR_GROUP_FULL);
            return;
        }
        from.group.add(p);
        world.companions.joinedGroup(world, from);
        world.companions.joinedGroup(world, p);
        InstanceHandler.takeGroupDifficulty(p);
        sendGroupList(from.group);
    }

    public static void groupDecline(WorldSession s) {
        Player from = s.social().takePendingInvite();
        if (from == null || from.session == null) {
            return;
        }
        Player p = s.player();
        WowBuffer out = new WowBuffer(16);
        out.putCString(p.name);
        from.session.send(Opcodes.SMSG_GROUP_DECLINE, out.array());
    }

    /**
     * HandleGroupUninviteOpcode — name C-string. CanUninviteFromGroup then RemoveMember.
     * Spec/YAML: empty SMSG_GROUP_UNINVITE to the kicked player (C++ only sends that when method==1).
     */
    public static void groupUninvite(WorldSession s, WowBuffer in) {
        String raw = in.getCString();
        String name = PlayerNames.normalize(raw);
        if (name == null) {
            return;
        }
        Player p = s.player();
        if (p.name.equalsIgnoreCase(name)) {
            return;
        }
        if (!canUninvite(s)) {
            return;
        }
        Group g = p.group;
        Player leader = memberByGuid(g, g.leaderGuid);
        if (leader != null && leader.name.equalsIgnoreCase(name)) {
            partyResult(s, PARTY_OP_LEAVE, "", ERR_NOT_LEADER);
            return;
        }
        Player kicked = null;
        for (Player m : g.members) {
            if (m.name.equalsIgnoreCase(name)) {
                kicked = m;
                break;
            }
        }
        if (kicked == null) {
            partyResult(s, PARTY_OP_LEAVE, name, ERR_TARGET_NOT_IN_GROUP);
            return;
        }
        removeMember(g, kicked);
    }

    /** HandleGroupUninviteGuidOpcode — raw guid. Same kick S2C as the name opcode. */
    public static void groupUninviteGuid(WorldSession s, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Player p = s.player();
        if (p.guid == guid) {
            return;
        }
        if (!canUninvite(s)) {
            return;
        }
        Group g = p.group;
        if (g.leaderGuid == guid) {
            partyResult(s, PARTY_OP_LEAVE, "", ERR_NOT_LEADER);
            return;
        }
        Player kicked = memberByGuid(g, guid);
        if (kicked == null) {
            partyResult(s, PARTY_OP_LEAVE, "", ERR_TARGET_NOT_IN_GROUP);
            return;
        }
        removeMember(g, kicked);
    }

    private static boolean canUninvite(WorldSession s) {
        Player p = s.player();
        Group g = p.group;
        if (g == null) {
            partyResult(s, PARTY_OP_LEAVE, "", ERR_NOT_IN_GROUP);
            return false;
        }
        if (!g.manages(p)) {
            partyResult(s, PARTY_OP_LEAVE, "", ERR_NOT_LEADER);
            return false;
        }
        return true;
    }

    private static Player memberByGuid(Group g, long guid) {
        for (Player m : g.members) {
            if (m.guid == guid) {
                return m;
            }
        }
        return null;
    }

    /** Group::RemoveMember on a kick. The spec sends SMSG_GROUP_UNINVITE, also when the party falls apart. */
    private static void removeMember(Group g, Player kicked) {
        if (kicked.session != null) {
            kicked.session.send(Opcodes.SMSG_GROUP_UNINVITE, new byte[0]);
        }
        takeOut(g, kicked);
    }

    /** HandleGroupDisbandOpcode: only who asks leaves. */
    public static void groupDisband(WorldSession s) {
        Player p = s.player();
        if (p.group == null) {
            return;
        }
        partyResult(s, PARTY_OP_LEAVE, p.name, ERR_PARTY_OK);
        if (p.group.members.size() <= 2) {
            GroupHandler.broadcast(p.group, Opcodes.SMSG_GROUP_DESTROYED, new byte[0]);
        }
        takeOut(p.group, p);
    }

    /** Group::RemoveMember: a party of two ends, and somebody else leads when the leader goes. */
    static void takeOut(Group g, Player leaver) {
        for (Player m : g.members.size() > 2 ? List.of(leaver) : List.copyOf(g.members)) {
            g.remove(m);
            if (m.session != null) {
                m.session.send(Opcodes.SMSG_GROUP_LIST, Group.emptyList());
            }
        }
        if (g.leads(leaver) && !g.members.isEmpty()) {
            Player next = g.members.stream().filter(m -> m.session != null).findFirst().orElse(g.members.get(0));
            GroupHandler.lead(g, next);
        }
        sendGroupList(g);
    }

    /** HandleGroupSetLeaderOpcode — raw guid. Leader only; target online and in this group. */
    public static void groupSetLeader(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Player p = s.player();
        Group g = p.group;
        if (g == null || g.leaderGuid != p.guid) {
            return;
        }
        Player next = memberByGuid(g, guid);
        if (next == null || next.session == null || next.group != g) {
            return;
        }
        g.leaderLastOnlineMs = world.nowMs();
        GroupHandler.lead(g, next);
        sendGroupList(g);
    }

    /** HandleRequestPartyMemberStatsOpcode — raw guid → SMSG_PARTY_MEMBER_STATS_FULL. */
    public static void requestPartyMemberStats(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Player target = world.maps.playerByGuid(guid);
        if (target == null || target.session == null) {
            WowBuffer offline = new WowBuffer(16);
            offline.putPackedGuid(guid);
            offline.putU32(GROUP_UPDATE_FLAG_STATUS);
            offline.putU16(0);
            s.send(Opcodes.SMSG_PARTY_MEMBER_STATS_FULL, offline.array());
            return;
        }
        WowBuffer out = new WowBuffer(256);
        out.putPackedGuid(target.guid);
        out.putU32(GROUP_UPDATE_FULL_NO_PET);
        out.putU16(Group.MEMBER_ONLINE);
        out.putU16(target.health());
        out.putU16(target.maxHealth());
        out.putU8(target.powerType);
        out.putU16(target.power());
        out.putU16(target.maxPower());
        out.putU16(target.level);
        out.putU16(target.zoneId);
        out.putU16((int) target.x);
        out.putU16((int) target.y);
        long auramask = 0;
        int[] auras = new int[AuraSlots.MAX_AURAS];
        int n = 0;
        for (int i = 0; i < AuraSlots.MAX_AURAS; i++) {
            int aura = target.getInt(UpdateFields.UNIT_FIELD_AURA + i);
            if (aura != 0) {
                auramask |= 1L << i;
                auras[n++] = aura;
            }
        }
        out.putU64(auramask);
        for (int i = 0; i < n; i++) {
            out.putU16(auras[i]);
            out.putU8(1);
        }
        out.putU8(0);
        out.putU64(0);
        s.send(Opcodes.SMSG_PARTY_MEMBER_STATS_FULL, out.array());
    }

    private static void sendGroupList(Group g) {
        for (Player m : g.members) {
            if (m.session != null) {
                m.session.send(Opcodes.SMSG_GROUP_LIST, g.listFor(m));
            }
        }
    }

    static void partyResult(WorldSession s, int op, String name, int result) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(op);
        b.putCString(name == null ? "" : name);
        b.putU32(result);
        s.send(Opcodes.SMSG_PARTY_COMMAND_RESULT, b.array());
    }
}
