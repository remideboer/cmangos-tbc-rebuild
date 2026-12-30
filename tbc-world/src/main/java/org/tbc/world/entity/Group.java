package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.loot.SharedLoot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A party or a raid: its members, its leader, their subgroups and roles, and how they share the loot. Companions are
 * no members; they stand next to their player and take no place.
 *
 * <p>Changes when: the composition or the settings of a group change.
 * <p>Works with: {@code GroupHandler} (invites, removes and tells the clients), {@link SharedLoot} (divides the loot),
 * {@code Instances} (keeps one copy of a dungeon for the whole group).
 */
public final class Group {
    private static final AtomicInteger NEXT = new AtomicInteger(1);
    public static final int MAX_PARTY = 5;
    public static final int MEMBER_ONLINE = 0x01;
    /** GroupFlagMask. */
    public static final int FLAG_ASSISTANT = 0x01;
    public static final int FLAG_MAIN_ASSISTANT = 0x02;
    public static final int FLAG_MAIN_TANK = 0x04;
    public static final int MAX_RAID = 40;
    public static final int RAID_SUBGROUPS = MAX_RAID / MAX_PARTY;

    public long id;
    public long guid;
    public long leaderGuid;
    public long leaderLastOnlineMs;
    public boolean raid;
    /** Group::Create: need or greed for what is green or better. */
    public int lootMethod = SharedLoot.GROUP_LOOT;
    public int lootThreshold = 2;
    /** The master looter. */
    public long looterGuid;
    /** Whose turn it is to take what nobody rolls for. */
    public long turnGuid;
    public int difficulty;
    public final List<Player> members = new ArrayList<>();
    public final long[] icons = new long[8];
    public int instanceId;
    public int bindMap;
    public final Map<Long, Integer> subgroups = new HashMap<>();
    public final Map<Long, Integer> flags = new HashMap<>();

    public Group() {
        id = NEXT.getAndIncrement();
        guid = Guid.HIGH_GROUP | (id & 0xFFFFFFFFL);
    }

    public boolean contains(Player p) {
        return members.contains(p);
    }

    /** Companions stand next to their player and take no place. */
    public boolean full() {
        return members.size() >= (raid ? MAX_RAID : MAX_PARTY);
    }

    public int subgroupOf(Player p) {
        return subgroups.getOrDefault(p.guid, 0);
    }

    /** Group::HasFreeSlotSubGroup. */
    public boolean hasRoomIn(int subgroup) {
        return members.stream().filter(m -> subgroupOf(m) == subgroup).count() < MAX_PARTY;
    }

    /** Group::_addMember: the first subgroup with room, in a party always the first. */
    public void add(Player p) {
        int subgroup = 0;
        while (raid && subgroup < RAID_SUBGROUPS - 1 && !hasRoomIn(subgroup)) {
            subgroup++;
        }
        subgroups.put(p.guid, subgroup);
        members.add(p);
        p.group = this;
    }

    public void remove(Player p) {
        members.remove(p);
        subgroups.remove(p.guid);
        flags.remove(p.guid);
        p.group = null;
    }

    /** {@code to} takes the place of {@code from}: the same character after a login, or another one that is played now. */
    public void replace(Player from, Player to) {
        members.set(members.indexOf(from), to);
        subgroups.put(to.guid, subgroupOf(from));
        flags.put(to.guid, flags.getOrDefault(from.guid, 0));
        if (from.guid != to.guid) {
            leaderGuid = leads(from) ? to.guid : leaderGuid;
            looterGuid = looterGuid == from.guid ? to.guid : looterGuid;
            turnGuid = turnGuid == from.guid ? to.guid : turnGuid;
            subgroups.remove(from.guid);
            flags.remove(from.guid);
        }
        from.group = null;
        to.group = this;
    }

    public boolean leads(Player p) {
        return leaderGuid == p.guid;
    }

    /** The leader or an assistant. */
    public boolean manages(Player p) {
        return leads(p) || hasFlag(p, FLAG_ASSISTANT);
    }

    public boolean hasFlag(Player p, int flag) {
        return (flags.getOrDefault(p.guid, 0) & flag) != 0;
    }

    public void setFlag(long member, int flag, boolean on) {
        flags.merge(member, on ? flag : 0, (now, set) -> on ? now | flag : now & ~flag);
    }

    /** SMSG_GROUP_LIST for one member; that member is omitted from the rows. */
    public byte[] listFor(Player recipient) {
        WowBuffer b = new WowBuffer(128);
        b.putU8(raid ? 1 : 0);
        b.putU8(0);
        b.putU8(subgroups.getOrDefault(recipient.guid, 0));
        b.putU8(flags.getOrDefault(recipient.guid, 0));
        b.putU64(guid);
        int others = Math.max(0, members.size() - 1);
        b.putU32(others);
        for (Player m : members) {
            if (m == recipient) {
                continue;
            }
            b.putCString(m.name);
            b.putU64(m.guid);
            b.putU8(m.session != null ? MEMBER_ONLINE : 0);
            b.putU8(subgroups.getOrDefault(m.guid, 0));
            b.putU8(flags.getOrDefault(m.guid, 0));
        }
        b.putU64(leaderGuid);
        if (others != 0) {
            b.putU8(lootMethod);
            b.putU64(looterGuid);
            b.putU8(lootThreshold);
            b.putU8(difficulty);
        }
        return b.array();
    }

    /** Left / no group: three raw uint64 zeros. */
    public static byte[] emptyList() {
        WowBuffer b = new WowBuffer(24);
        b.putU64(0);
        b.putU64(0);
        b.putU64(0);
        return b.array();
    }
}
