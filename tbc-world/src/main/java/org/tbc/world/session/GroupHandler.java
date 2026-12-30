package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The parts of a party or raid beyond joining it: the lead, raid groups and assistants, ready check, target icons,
 * random rolls and pings on the map. Layout: spec/03-protocol/packets/group.md
 *
 * <p>Changes when: a raid or party command or its packet changes. Invite, accept and leave are in
 * {@link PartyHandler}.
 * <p>Works with: {@link Group} (who is in it, and in which role), {@link PartyHandler} (joining and leaving, which
 * ends with a new list from here), {@link WorldSession} (the player who asks, and the way back).
 */
public final class GroupHandler {
    /** World.cpp Group.OfflineLeaderDelay default 300 s. */
    public static final int OFFLINE_LEADER_DELAY_MS = 300_000;

    private GroupHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_GROUP_RAID_CONVERT, (s, w, in) -> raidConvert(s))
                .register(Opcodes.CMSG_GROUP_ASSISTANT_LEADER, (s, w, in) -> assistantLeader(s, in))
                .register(Opcodes.CMSG_GROUP_CHANGE_SUB_GROUP, (s, w, in) -> changeSubGroup(s, in))
                .register(Opcodes.CMSG_GROUP_SWAP_SUB_GROUP, (s, w, in) -> swapSubGroup(s, in))
                .register(Opcodes.CMSG_REQUEST_RAID_INFO, (s, w, in) -> requestRaidInfo(s))
                .register(Opcodes.MSG_RAID_READY_CHECK, (s, w, in) -> readyCheck(s, in))
                .register(Opcodes.MSG_RAID_READY_CHECK_FINISHED, (s, w, in) -> readyCheckFinished(s))
                .register(Opcodes.MSG_PARTY_ASSIGNMENT, (s, w, in) -> partyAssignment(s, in))
                .register(Opcodes.MSG_RAID_TARGET_UPDATE, (s, w, in) -> raidTargetUpdate(s, in))
                .register(Opcodes.MSG_RANDOM_ROLL, (s, w, in) -> randomRoll(s, in))
                .register(Opcodes.MSG_MINIMAP_PING, (s, w, in) -> minimapPing(s, in));
    }

    /** Group.cpp UpdateOfflineLeader. world-loop.md WUPDATE_GROUPS. */
    public static void updateOfflineLeaders(World world) {
        long now = world.nowMs();
        Set<Group> groups = new HashSet<>();
        for (Player p : world.maps.playersOnline()) {
            if (p.group != null) {
                groups.add(p.group);
            }
        }
        for (Group g : groups) {
            updateOfflineLeader(g, now);
        }
    }

    static void updateOfflineLeader(Group g, long now) {
        Player leader = null;
        for (Player m : g.members) {
            if (m.guid == g.leaderGuid) {
                leader = m;
                break;
            }
        }
        if (leader != null && leader.session != null) {
            g.leaderLastOnlineMs = now;
            return;
        }
        if (now - g.leaderLastOnlineMs < OFFLINE_LEADER_DELAY_MS) {
            return;
        }
        Player chosen = null;
        for (Player m : g.members) {
            if (m.guid != g.leaderGuid && m.session != null) {
                chosen = m;
                break;
            }
        }
        if (chosen == null) {
            return;
        }
        g.leaderLastOnlineMs = now;
        lead(g, chosen);
        sendList(g);
    }

    /** Group::ChangeLeader, without the list. */
    static void lead(Group g, Player next) {
        g.leaderGuid = next.guid;
        WowBuffer data = new WowBuffer(16);
        data.putCString(next.name);
        broadcast(g, Opcodes.SMSG_GROUP_SET_LEADER, data.array());
    }

    public static void raidConvert(WorldSession s) {
        Player p = s.player();
        if (p.group == null || !p.group.leads(p) || p.group.members.size() < 2) {
            return;
        }
        PartyHandler.partyResult(s, PartyHandler.PARTY_OP_INVITE, "", PartyHandler.ERR_PARTY_OK);
        p.group.raid = true;
        sendList(p.group);
    }

    /** HandleRaidReadyCheckOpcode: empty asks everyone, a byte is the answer for who may ask. */
    public static void readyCheck(WorldSession s, WowBuffer in) {
        Player p = s.player();
        Group g = p.group;
        if (g == null) {
            return;
        }
        if (in.remaining() != 0) {
            confirm(g, p.guid, in.getU8());
            return;
        }
        if (!g.manages(p)) {
            return;
        }
        WowBuffer req = new WowBuffer(8);
        req.putU64(p.guid);
        broadcast(g, Opcodes.MSG_RAID_READY_CHECK, req.array());
        g.members.stream().filter(m -> m.session == null).forEach(m -> confirm(g, m.guid, 0));
    }

    /** Group::BroadcastReadyCheck. */
    private static void confirm(Group g, long who, int state) {
        WowBuffer out = new WowBuffer(9);
        out.putU64(who);
        out.putU8(state);
        for (Player m : g.members) {
            if (m.session != null && g.manages(m)) {
                m.session.send(Opcodes.MSG_RAID_READY_CHECK_CONFIRM, out.array());
            }
        }
    }

    static void readyCheckFinished(WorldSession s) {
        Player p = s.player();
        if (p.group != null && p.group.manages(p)) {
            broadcast(p.group, Opcodes.MSG_RAID_READY_CHECK_FINISHED, new byte[0]);
        }
    }

    /** HandlePartyAssignmentOpcode: one main tank and one main assist, never the same person. */
    static void partyAssignment(WorldSession s, WowBuffer in) {
        Player p = s.player();
        Group g = p.group;
        if (g == null || !g.leads(p) || in.remaining() < 10) {
            return;
        }
        int role = in.getU8();
        boolean apply = in.getU8() != 0;
        long guid = in.getU64();
        if (role > 1 || g.members.stream().noneMatch(m -> m.guid == guid)) {
            return;
        }
        int flag = role == 0 ? Group.FLAG_MAIN_TANK : Group.FLAG_MAIN_ASSISTANT;
        if (apply) {
            g.members.forEach(m -> g.setFlag(m.guid, flag, false));
            g.setFlag(guid, Group.FLAG_MAIN_TANK | Group.FLAG_MAIN_ASSISTANT, false);
        }
        g.setFlag(guid, flag, apply);
        sendList(g);
    }

    static void broadcast(Group g, int opcode, byte[] payload) {
        for (Player m : g.members) {
            if (m.session != null) {
                m.session.send(opcode, payload);
            }
        }
    }

    /** GroupHandler.cpp HandleRaidTargetUpdateOpcode (group.md). */
    public static void raidTargetUpdate(WorldSession s, WowBuffer in) {
        Player p = s.player();
        Group g = p.group;
        if (g == null || in.remaining() < 1) {
            return;
        }
        int x = in.getU8() & 0xFF;
        if (x == 0xFF) {
            sendTargetIconList(s, g);
            return;
        }
        if (!g.manages(p)) {
            return;
        }
        if (in.remaining() < 8) {
            return;
        }
        long target = in.getU64();
        setTargetIcon(g, x, target);
    }

    private static void setTargetIcon(Group g, int id, long targetGuid) {
        if (id < 0 || id >= g.icons.length) {
            return;
        }
        if (targetGuid != 0) {
            for (int i = 0; i < g.icons.length; i++) {
                if (i != id && g.icons[i] == targetGuid) {
                    setTargetIcon(g, i, 0);
                }
            }
        }
        g.icons[id] = targetGuid;
        WowBuffer data = new WowBuffer(10);
        data.putU8(0);
        data.putU8(id);
        data.putU64(targetGuid);
        byte[] payload = data.array();
        for (Player m : g.members) {
            if (m.session != null) {
                m.session.send(Opcodes.MSG_RAID_TARGET_UPDATE, payload);
            }
        }
    }

    private static void sendTargetIconList(WorldSession s, Group g) {
        WowBuffer data = new WowBuffer(1 + g.icons.length * 9);
        data.putU8(1);
        for (int i = 0; i < g.icons.length; i++) {
            if (g.icons[i] == 0) {
                continue;
            }
            data.putU8(i);
            data.putU64(g.icons[i]);
        }
        s.send(Opcodes.MSG_RAID_TARGET_UPDATE, data.array());
    }

    public static void requestRaidInfo(WorldSession s) {
        WowBuffer data = new WowBuffer(4);
        data.putU32(0);
        s.send(Opcodes.SMSG_RAID_INSTANCE_INFO, data.array());
    }

    public static void assistantLeader(WorldSession s, WowBuffer in) {
        if (in.remaining() < 9) {
            return;
        }
        long guid = in.getU64();
        int flag = in.getU8();
        Player p = s.player();
        Group g = p.group;
        if (g == null || g.leaderGuid != p.guid) {
            return;
        }
        g.setFlag(guid, Group.FLAG_ASSISTANT, flag != 0);
        sendList(g);
    }

    public static void changeSubGroup(WorldSession s, WowBuffer in) {
        String name = in.remaining() > 0 ? in.getCString() : "";
        int groupNr = in.remaining() > 0 ? in.getU8() : 0;
        if (groupNr >= Group.RAID_SUBGROUPS) {
            return;
        }
        Player p = s.player();
        Group g = p.group;
        if (g == null || !g.raid || !g.manages(p) || !g.hasRoomIn(groupNr)) {
            return;
        }
        Player t = memberNamed(g, name);
        if (t == null || g.subgroupOf(t) == groupNr) {
            return;
        }
        g.subgroups.put(t.guid, groupNr);
        sendList(g);
    }

    public static void swapSubGroup(WorldSession s, WowBuffer in) {
        String n1 = in.remaining() > 0 ? in.getCString() : "";
        String n2 = in.remaining() > 0 ? in.getCString() : "";
        Player p = s.player();
        Group g = p.group;
        if (g == null || !g.raid || !g.manages(p)) {
            return;
        }
        Player a = memberNamed(g, n1);
        Player b = memberNamed(g, n2);
        if (a == null || b == null) {
            return;
        }
        int s1 = g.subgroups.getOrDefault(a.guid, 0);
        int s2 = g.subgroups.getOrDefault(b.guid, 0);
        if (s1 == s2) {
            return;
        }
        g.subgroups.put(a.guid, s2);
        g.subgroups.put(b.guid, s1);
        sendList(g);
    }

    static Player memberNamed(Group g, String name) {
        for (Player m : g.members) {
            if (m.name.equalsIgnoreCase(name)) {
                return m;
            }
        }
        return null;
    }

    static void sendList(Group g) {
        for (Player m : g.members) {
            if (m.session != null) {
                m.session.send(Opcodes.SMSG_GROUP_LIST, g.listFor(m));
            }
        }
    }

    public static void randomRoll(WorldSession s, WowBuffer in) {
        Player p = s.player();
        int min = in.remaining() >= 4 ? in.getU32() : 1;
        int max = in.remaining() >= 4 ? in.getU32() : 100;
        if (min < 0 || min > max || max > 10000) {
            return;
        }
        int roll = ThreadLocalRandom.current().nextInt(min, max + 1);
        WowBuffer out = new WowBuffer(24);
        out.putU32(min);
        out.putU32(max);
        out.putU32(roll);
        out.putU64(p.guid);
        byte[] payload = out.array();
        if (p.group != null) {
            for (Player m : p.group.members) {
                if (m.session != null) {
                    m.session.send(Opcodes.MSG_RANDOM_ROLL, payload);
                }
            }
        } else {
            s.send(Opcodes.MSG_RANDOM_ROLL, payload);
        }
    }

    public static void minimapPing(WorldSession s, WowBuffer in) {
        Player p = s.player();
        float x = in.remaining() >= 4 ? in.getFloat() : 0;
        float y = in.remaining() >= 4 ? in.getFloat() : 0;
        WowBuffer out = new WowBuffer(16);
        out.putU64(p.guid);
        out.putFloat(x);
        out.putFloat(y);
        byte[] payload = out.array();
        if (p.group != null) {
            for (Player m : p.group.members) {
                if (m.session != null) {
                    m.session.send(Opcodes.MSG_MINIMAP_PING, payload);
                }
            }
        } else {
            s.send(Opcodes.MSG_MINIMAP_PING, payload);
        }
    }

    /**
     * HandleOptOutOfLootOpcode — STATUS_AUTHED uint32. Nonzero is not implemented in this tree.
     * No SMSG. Player may still be null (character screen).
     */
    public static void optOutOfLoot(WowBuffer in) {
        if (in.remaining() >= 4) {
            in.getU32();
        }
    }
}
