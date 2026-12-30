package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.CrossFaction;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionPartyAddon;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.PlayerNames;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.List;

/**
 * What players do with each other: friends and ignored players, who is online, inviting to a party and leaving it,
 * trade, and mail.
 *
 * <p>Changes when: the rules or packets for the friends list, for joining a party, for trade or for mail change
 * (docs/split-candidates.md).
 * <p>Works with: {@link Group} (the party), {@link Mail} (a letter and what is in it), {@link Companion} and
 * {@link CompanionPartyAddon} (companions as members of the party), {@link Item} (what is traded or sent),
 * {@link WorldSession} (the player who asks, and the way back).
 */
public final class SocialHandler {
    public static final float TRADE_DISTANCE = 11.11f;
    public static final int TRADE_SLOTS = 7;
    public static final int TRADE_TRADED = 6;
    /** Addon companion deposit offer slots (not stock TradeFrame). */
    public static final int COMPANION_DEPOSIT_SLOTS = 10;
    public static final int WHO_DISPLAY_CAP = 49;
    public static final int FRIEND_LIMIT = 50;
    public static final int IGNORE_LIMIT = 25;
    public static final int FRIEND_LIST = 0x1;
    public static final int IGNORE_LIST = 0x2;
    public static final int SOCIAL_FLAG_FRIEND = 0x01;
    public static final int SOCIAL_FLAG_IGNORED = 0x02;
    public static final int CONTACT_NOTE_LIMIT = 48;
    /** For a letter, and for every item in a parcel. */
    public static final int MAIL_POSTAGE = 30;
    /** MailDeliveryDelay: a parcel for another account is an hour on its way. */
    private static final int PARCEL_DELAY_SEC = 3600;
    public static final int MAX_MAIL_ITEMS = 12;
    public static final int MAIL_SEND = 0;
    public static final int MAIL_MONEY_TAKEN = 1;
    public static final int MAIL_ITEM_TAKEN = 2;
    public static final int MAIL_RETURNED_TO_SENDER = 3;
    public static final int MAIL_DELETED = 4;
    public static final int MAIL_MADE_PERMANENT = 5;
    public static final int MAIL_OK = 0;
    public static final int MAIL_ERR_EQUIP = 1;
    static final int EQUIP_ERR_INVENTORY_FULL = 50;
    /** ERR_MAIL_BOUND_ITEM. */
    static final int EQUIP_ERR_MAIL_BOUND_ITEM = 72;
    public static final int MAIL_ERR_SELF = 2;
    public static final int MAIL_ERR_MONEY = 3;
    public static final int MAIL_ERR_NOT_FOUND = 4;
    public static final int MAIL_ERR_INTERNAL = 6;
    public static final int MAIL_ERR_TOO_MANY = 18;
    public static final int MAIL_ERR_ATTACH = 19;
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
    public static final int FRIEND_NOT_FOUND = 0x04;
    public static final int FRIEND_ADDED_ONLINE = 0x06;
    public static final int FRIEND_ADDED_OFFLINE = 0x07;
    public static final int FRIEND_ALREADY = 0x08;
    public static final int FRIEND_SELF = 0x09;
    public static final int FRIEND_REMOVED = 0x05;
    public static final int FRIEND_LIST_FULL = 0x01;
    public static final int FRIEND_IGNORE_FULL = 0x0B;
    public static final int FRIEND_IGNORE_SELF = 0x0C;
    public static final int FRIEND_IGNORE_NOT_FOUND = 0x0D;
    public static final int FRIEND_IGNORE_ALREADY = 0x0E;
    public static final int FRIEND_IGNORE_ADDED = 0x0F;
    public static final int FRIEND_IGNORE_REMOVED = 0x10;
    public static final int TRADE_BUSY = 0;
    public static final int TRADE_BEGIN = 1;
    public static final int TRADE_OPEN = 2;
    public static final int TRADE_CANCELED = 3;
    public static final int TRADE_ACCEPT = 4;
    public static final int TRADE_NO_TARGET = 6;
    public static final int TRADE_COMPLETE = 8;
    public static final int TRADE_TOO_FAR = 10;
    public static final int TRADE_WRONG_FACTION = 11;

    private SocialHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_CONTACT_LIST, (s, w, in) -> contactList(s, w))
                .register(Opcodes.CMSG_GROUP_INVITE, SocialHandler::groupInvite)
                .register(Opcodes.CMSG_GROUP_ACCEPT, (s, w, in) -> groupAccept(s, w))
                .register(Opcodes.CMSG_GROUP_DECLINE, (s, w, in) -> groupDecline(s))
                .register(Opcodes.CMSG_GROUP_UNINVITE, (s, w, in) -> groupUninvite(s, in))
                .register(Opcodes.CMSG_GROUP_UNINVITE_GUID, (s, w, in) -> groupUninviteGuid(s, in))
                .register(Opcodes.CMSG_GROUP_SET_LEADER, SocialHandler::groupSetLeader)
                .register(Opcodes.CMSG_GROUP_DISBAND, (s, w, in) -> groupDisband(s))
                .register(Opcodes.CMSG_REQUEST_PARTY_MEMBER_STATS, SocialHandler::requestPartyMemberStats)
                .register(Opcodes.CMSG_INITIATE_TRADE, SocialHandler::initiateTrade)
                .register(Opcodes.CMSG_BEGIN_TRADE, (s, w, in) -> beginTrade(s))
                .register(Opcodes.CMSG_SET_TRADE_ITEM, (s, w, in) -> setTradeItem(s, in))
                .register(Opcodes.CMSG_SET_TRADE_GOLD, (s, w, in) -> setTradeGold(s, in))
                .register(Opcodes.CMSG_ACCEPT_TRADE, SocialHandler::acceptTrade)
                .register(Opcodes.CMSG_CANCEL_TRADE, (s, w, in) -> cancelTrade(s))
                .register(Opcodes.CMSG_WHO, SocialHandler::who)
                .register(Opcodes.CMSG_ADD_FRIEND, SocialHandler::addFriend)
                .register(Opcodes.CMSG_SET_CONTACT_NOTES, SocialHandler::setContactNotes)
                .register(Opcodes.CMSG_ADD_IGNORE, SocialHandler::addIgnore)
                .register(Opcodes.CMSG_DEL_IGNORE, SocialHandler::delIgnore)
                .register(Opcodes.CMSG_DEL_FRIEND, SocialHandler::delFriend)
                .register(Opcodes.CMSG_SEND_MAIL, PacketOperation.together(SocialHandler::sendMail))
                .register(Opcodes.CMSG_GET_MAIL_LIST, SocialHandler::getMailList)
                .register(Opcodes.CMSG_MAIL_TAKE_ITEM, PacketOperation.together(SocialHandler::takeMailItem))
                .register(Opcodes.CMSG_MAIL_TAKE_MONEY, PacketOperation.together(SocialHandler::takeMailMoney))
                .register(Opcodes.CMSG_MAIL_MARK_AS_READ, SocialHandler::markMailRead)
                .register(Opcodes.CMSG_MAIL_RETURN_TO_SENDER, PacketOperation.together(SocialHandler::returnMailToSender))
                .register(Opcodes.CMSG_MAIL_CREATE_TEXT_ITEM, SocialHandler::createMailTextItem)
                .register(Opcodes.MSG_QUERY_NEXT_MAIL_TIME, SocialHandler::queryNextMailTime)
                .register(Opcodes.CMSG_MAIL_DELETE, SocialHandler::deleteMail);
    }

    public static void contactList(WorldSession s, World world) {
        Player p = s.player();
        if (p == null) {
            s.send(Opcodes.SMSG_CONTACT_LIST, u32(0, 0));
            return;
        }
        WowBuffer b = new WowBuffer(64 + p.friends.size() * 32);
        int lists = 0;
        for (Player.Friend f : p.friends) {
            if ((f.flags & SOCIAL_FLAG_FRIEND) != 0) {
                lists |= FRIEND_LIST;
            }
            if ((f.flags & SOCIAL_FLAG_IGNORED) != 0) {
                lists |= IGNORE_LIST;
            }
        }
        b.putU32(lists);
        b.putU32(p.friends.size());
        for (Player.Friend f : p.friends) {
            b.putU64(f.guid);
            b.putU32(f.flags);
            b.putCString(f.note == null ? "" : f.note);
            if ((f.flags & SOCIAL_FLAG_FRIEND) != 0) {
                Player o = world.playerByGuid(f.guid);
                int status = o != null && o.session != null ? 1 : 0;
                b.putU8(status);
                if (status != 0) {
                    b.putU32(o.zoneId);
                    b.putU32(o.level);
                    b.putU32(o.clazz);
                }
            }
        }
        s.send(Opcodes.SMSG_CONTACT_LIST, b.array());
    }

    public static void addFriend(WorldSession s, World world, WowBuffer in) {
        String name = in.getCString();
        String note = in.remaining() > 0 ? in.getCString() : "";
        if (note.length() > 200) {
            return;
        }
        Player p = s.player();
        if (p.name.equalsIgnoreCase(name)) {
            friendStatus(s, FRIEND_SELF, p.guid, "", 0, 0, 0, 0);
            return;
        }
        if (countSocial(p, SOCIAL_FLAG_FRIEND) >= FRIEND_LIMIT) {
            friendStatus(s, FRIEND_LIST_FULL, 0, "", 0, 0, 0, 0);
            return;
        }
        Player t = world.playerByName(name);
        if (t == null) {
            t = world.characters.storedByName(name);
        }
        if (t == null) {
            friendStatus(s, FRIEND_NOT_FOUND, 0, "", 0, 0, 0, 0);
            return;
        }
        for (Player.Friend f : p.friends) {
            if (f.guid == t.guid) {
                friendStatus(s, FRIEND_ALREADY, t.guid, note, 0, 0, 0, 0);
                return;
            }
        }
        Player.Friend row = new Player.Friend();
        row.guid = t.guid;
        row.flags = SOCIAL_FLAG_FRIEND;
        row.note = note;
        world.characters.addFriend(Guid.low(p.guid), row);
        p.friends.add(row);
        boolean online = t.session != null;
        friendStatus(s, online ? FRIEND_ADDED_ONLINE : FRIEND_ADDED_OFFLINE, t.guid, note,
                online ? 1 : 0, t.zoneId, t.level, t.clazz);
    }

    /** MiscHandler.cpp HandleAddIgnoreOpcode — FRIEND_IGNORE_ADDED, SOCIAL_FLAG_IGNORED. */
    public static void addIgnore(WorldSession s, World world, WowBuffer in) {
        String name = in.getCString();
        Player p = s.player();
        if (p.name.equalsIgnoreCase(name)) {
            friendStatus(s, FRIEND_IGNORE_SELF, p.guid, "", 0, 0, 0, 0);
            return;
        }
        Player t = world.playerByName(name);
        if (t == null) {
            t = world.characters.storedByName(name);
        }
        if (t == null) {
            return;
        }
        for (Player.Friend f : p.friends) {
            if (f.guid == t.guid && (f.flags & SOCIAL_FLAG_IGNORED) != 0) {
                friendStatus(s, FRIEND_IGNORE_ALREADY, t.guid, "", 0, 0, 0, 0);
                return;
            }
        }
        if (countSocial(p, SOCIAL_FLAG_IGNORED) >= IGNORE_LIMIT) {
            friendStatus(s, FRIEND_IGNORE_FULL, t.guid, "", 0, 0, 0, 0);
            return;
        }
        Player.Friend existing = null;
        for (Player.Friend f : p.friends) {
            if (f.guid == t.guid) {
                existing = f;
                break;
            }
        }
        if (existing != null) {
            existing.flags |= SOCIAL_FLAG_IGNORED;
        } else {
            Player.Friend row = new Player.Friend();
            row.guid = t.guid;
            row.flags = SOCIAL_FLAG_IGNORED;
            world.characters.addFriend(Guid.low(p.guid), row);
            p.friends.add(row);
        }
        friendStatus(s, FRIEND_IGNORE_ADDED, t.guid, "", 0, 0, 0, 0);
    }

    /** MiscHandler.cpp HandleDelIgnoreOpcode — always FRIEND_IGNORE_REMOVED. */
    public static void delIgnore(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Player p = s.player();
        Player.Friend existing = null;
        for (Player.Friend f : p.friends) {
            if (f.guid == guid) {
                existing = f;
                break;
            }
        }
        if (existing != null) {
            existing.flags &= ~SOCIAL_FLAG_IGNORED;
            if (existing.flags == 0) {
                p.friends.remove(existing);
                world.characters.removeFriend(Guid.low(p.guid), guid);
            }
        }
        friendStatus(s, FRIEND_IGNORE_REMOVED, guid, "", 0, 0, 0, 0);
    }

    /** MiscHandler.cpp HandleSetContactNotesOpcode — no SMSG; utf8truncate 48. */
    public static void setContactNotes(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        String note = in.remaining() > 0 ? in.getCString() : "";
        if (note.length() > CONTACT_NOTE_LIMIT) {
            note = note.substring(0, CONTACT_NOTE_LIMIT);
        }
        Player p = s.player();
        for (Player.Friend f : p.friends) {
            if (f.guid == guid) {
                f.note = note;
                world.characters.setFriendNote(Guid.low(p.guid), guid, note);
                return;
            }
        }
    }

    public static void delFriend(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Player p = s.player();
        p.friends.removeIf(f -> f.guid == guid);
        world.characters.removeFriend(Guid.low(p.guid), guid);
        friendStatus(s, FRIEND_REMOVED, guid, "", 0, 0, 0, 0);
    }

    public static void who(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            emptyWho(s);
            return;
        }
        int levelMin = in.getU32();
        int levelMax = in.getU32();
        if (levelMax == 0 || levelMax == 100) {
            levelMax = 255;
        }
        String name = in.getCString().toLowerCase();
        String guild = in.getCString();
        int raceMask = in.remaining() >= 4 ? in.getU32() : 0;
        int classMask = in.remaining() >= 4 ? in.getU32() : 0;
        int zoneCount = in.remaining() >= 4 ? in.getU32() : 0;
        if (zoneCount > 10) {
            return;
        }
        int[] zones = new int[zoneCount];
        for (int i = 0; i < zoneCount; i++) {
            if (in.remaining() < 4) {
                return;
            }
            zones[i] = in.getU32();
        }
        int strCount = in.remaining() >= 4 ? in.getU32() : 0;
        if (strCount > 4) {
            return;
        }
        String[] extra = new String[strCount];
        for (int i = 0; i < strCount; i++) {
            extra[i] = in.getCString().toLowerCase();
        }
        Player self = s.player();
        java.util.ArrayList<Player> hits = new java.util.ArrayList<>();
        for (Player o : world.playersOnline()) {
            if (o.team != self.team) {
                continue;
            }
            if (o.level < levelMin || o.level > levelMax) {
                continue;
            }
            if (raceMask != 0 && ((1 << o.race) & raceMask) == 0) {
                continue;
            }
            if (classMask != 0 && ((1 << o.clazz) & classMask) == 0) {
                continue;
            }
            if (!name.isEmpty() && !o.name.toLowerCase().contains(name)) {
                continue;
            }
            if (!guild.isEmpty()) {
                continue;
            }
            if (zoneCount > 0) {
                boolean zok = false;
                for (int z : zones) {
                    if (z == o.zoneId) {
                        zok = true;
                        break;
                    }
                }
                if (!zok) {
                    continue;
                }
            }
            if (strCount > 0) {
                boolean sok = false;
                String ln = o.name.toLowerCase();
                for (String e : extra) {
                    if (!e.isEmpty() && ln.contains(e)) {
                        sok = true;
                        break;
                    }
                }
                if (!sok) {
                    continue;
                }
            }
            hits.add(o);
        }
        int match = hits.size();
        int display = Math.min(WHO_DISPLAY_CAP, match);
        WowBuffer out = new WowBuffer(16 + display * 32);
        out.putU32(display);
        out.putU32(match);
        for (int i = 0; i < display; i++) {
            Player o = hits.get(i);
            out.putCString(o.name);
            out.putCString("");
            out.putU32(o.level);
            out.putU32(o.clazz);
            out.putU32(o.race);
            out.putU8(o.gender);
            out.putU32(o.zoneId);
        }
        s.send(Opcodes.SMSG_WHO, out.array());
    }

    public static void groupInvite(WorldSession s, World world, WowBuffer in) {
        String name = in.getCString();
        Player t = world.playerByName(name);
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
        Player target = world.playerByGuid(guid);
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

    public static void initiateTrade(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            tradeStatus(s, TRADE_NO_TARGET, 0, 0);
            return;
        }
        startTrade(s, world, in.getU64());
    }

    /**
     * Open an addon deposit session with the companion CharacterStore snapshot.
     * No stock TradeFrame opcodes — offline alt GUID is not in the client ObjectMgr.
     * @return null on success, else a short status for {@code .companion trade}
     */
    public static String openCompanionTrade(WorldSession s, World world) {
        return openCompanionTrade(s, world, 0);
    }

    public static String openCompanionTrade(WorldSession s, World world, int slot) {
        Player p = s == null ? null : s.player();
        Companion c = CompanionService.companionAt(p, slot);
        if (c == null && p != null) {
            for (int i = 0; i < p.companions.length; i++) {
                if (p.companions[i] != null) {
                    c = p.companions[i];
                    break;
                }
            }
        }
        if (c == null || c.worldBody() == null) {
            return "You have no companion.";
        }
        if (!startTrade(s, world, c.worldBody().guid)) {
            return "Cannot open companion trade.";
        }
        return "Trading with companion.";
    }

    /** @return true if a trade window was opened (or BEGIN sent for live partner). */
    public static boolean startTrade(WorldSession s, World world, long guid) {
        Player p = s.player();
        if (p == null) {
            tradeStatus(s, TRADE_NO_TARGET, 0, 0);
            return false;
        }
        if (p.trade != null) {
            tradeStatus(s, TRADE_BUSY, 0, 0);
            return false;
        }
        Player t = world.playerByGuid(guid);
        Entity distanceTo = t;
        boolean companionTrade = false;
        if (t == null && p.companions != null) {
            for (Companion c : p.companions) {
                if (c == null) {
                    continue;
                }
                Creature body = c.worldBody();
                if (body != null && (guid == body.guid || guid == c.sourceGuid())) {
                    t = c.snapshot();
                    distanceTo = body;
                    companionTrade = true;
                    break;
                }
            }
        }
        if (t == null || (!companionTrade && t.session == null)) {
            tradeStatus(s, TRADE_NO_TARGET, 0, 0);
            return false;
        }
        if (!companionTrade && p.team != t.team) {
            tradeStatus(s, TRADE_WRONG_FACTION, 0, 0);
            return false;
        }
        if (distanceTo == null || p.distance2d(distanceTo) > TRADE_DISTANCE) {
            tradeStatus(s, TRADE_TOO_FAR, 0, 0);
            return false;
        }
        if (t.trade != null) {
            tradeStatus(s, TRADE_BUSY, 0, 0);
            return false;
        }
        p.trade = new Player.TradeData();
        p.trade.partner = t;
        p.trade.companionTrade = companionTrade;
        t.trade = new Player.TradeData();
        t.trade.partner = p;
        t.trade.companionTrade = companionTrade;
        if (companionTrade) {
            // TradeData only — stock BEGIN/OPEN crash or cancel TradeFrame (no live player).
            CompanionPartyAddon.pushTradeUi(s, t);
        } else {
            tradeStatus(t.session, TRADE_BEGIN, p.guid, 0);
        }
        return true;
    }

    /** Owner → companion give slot (addon deposit; no stock EXTENDED). */
    public static boolean setOwnerTradeItem(WorldSession s, int bag, int slot, int tradeSlot) {
        Player p = s == null ? null : s.player();
        if (p == null || p.trade == null || !p.trade.companionTrade
                || tradeSlot < 0 || tradeSlot >= COMPANION_DEPOSIT_SLOTS) {
            return false;
        }
        Item it = p.itemAt(bag, slot);
        if (it == null) {
            return false;
        }
        // Same bag item cannot occupy two deposit slots.
        for (int i = 0; i < COMPANION_DEPOSIT_SLOTS; i++) {
            if (p.trade.slots[i] != null && Guid.low(p.trade.slots[i].guid) == Guid.low(it.guid)) {
                p.trade.slots[i] = null;
                CompanionPartyAddon.pushTradeSlot(s, i, 0, 0);
            }
        }
        p.trade.slots[tradeSlot] = it;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
        }
        CompanionPartyAddon.pushTradeSlot(s, tradeSlot, it.entry, it.count);
        return true;
    }

    /** Remove an owner offer from a companion deposit slot. */
    public static boolean clearOwnerTradeItem(WorldSession s, int tradeSlot) {
        Player p = s == null ? null : s.player();
        if (p == null || p.trade == null || !p.trade.companionTrade
                || tradeSlot < 0 || tradeSlot >= COMPANION_DEPOSIT_SLOTS) {
            return false;
        }
        p.trade.slots[tradeSlot] = null;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
        }
        CompanionPartyAddon.pushTradeSlot(s, tradeSlot, 0, 0);
        return true;
    }

    public static boolean setOwnerTradeGold(WorldSession s, int copper) {
        Player p = s == null ? null : s.player();
        if (p == null || p.trade == null || !p.trade.companionTrade) {
            return false;
        }
        if (copper < 0) {
            copper = 0;
        }
        if (copper > p.money) {
            copper = p.money;
        }
        p.trade.gold = copper;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
        }
        return true;
    }

    public static void beginTrade(WorldSession s) {
        Player p = s.player();
        if (p.trade == null || p.trade.partner == null) {
            return;
        }
        tradeStatus(s, TRADE_OPEN, 0, 0);
        if (p.trade.partner.session != null) {
            tradeStatus(p.trade.partner.session, TRADE_OPEN, 0, 0);
        }
    }

    public static void setTradeItem(WorldSession s, WowBuffer in) {
        if (in.remaining() < 3) {
            return;
        }
        int tradeSlot = in.getU8();
        int bag = in.getU8();
        int slot = in.getU8();
        Player p = s.player();
        if (p.trade == null || tradeSlot >= TRADE_SLOTS) {
            return;
        }
        Item it = p.itemAt(bag, slot);
        if (it == null || it.soulbound && tradeSlot != TRADE_TRADED) {
            cancelTrade(s);
            return;
        }
        p.trade.slots[tradeSlot] = it;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
            if (p.trade.partner.session != null) {
                sendUpdateTrade(p.trade.partner.session, p.trade, true);
            }
        }
    }

    /** TradeHandler.cpp HandleSetTradeGoldOpcode → SendUpdateTrade to the partner. */
    public static void setTradeGold(WorldSession s, WowBuffer in) {
        if (in.remaining() < 4) {
            return;
        }
        int gold = in.getU32();
        Player p = s.player();
        if (p.trade == null) {
            return;
        }
        if (p.trade.gold == gold) {
            return;
        }
        p.trade.gold = gold;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
            if (p.trade.partner.session != null) {
                sendUpdateTrade(p.trade.partner.session, p.trade, true);
            }
        }
    }

    /**
     * Place an item from the companion snapshot bags into the companion trade side
     * (addon deposit — no stock TradeFrame EXTENDED).
     */
    public static boolean setCompanionTradeItem(WorldSession ownerSession, int bag, int slot, int tradeSlot) {
        Player owner = ownerSession == null ? null : ownerSession.player();
        if (owner == null || owner.companion == null || owner.trade == null || !owner.trade.companionTrade) {
            return false;
        }
        Player snap = owner.companion.snapshot();
        if (snap == null || snap.trade == null || tradeSlot < 0 || tradeSlot >= COMPANION_DEPOSIT_SLOTS) {
            return false;
        }
        Item it = snap.itemAt(bag, slot);
        if (it == null) {
            return false;
        }
        snap.trade.slots[tradeSlot] = it;
        snap.trade.accepted = false;
        owner.trade.accepted = false;
        return true;
    }

    public static boolean setCompanionTradeGold(WorldSession ownerSession, int copper) {
        Player owner = ownerSession == null ? null : ownerSession.player();
        if (owner == null || owner.companion == null || owner.trade == null || !owner.trade.companionTrade) {
            return false;
        }
        Player snap = owner.companion.snapshot();
        if (snap == null || snap.trade == null) {
            return false;
        }
        if (snap.trade.gold == copper) {
            return true;
        }
        snap.trade.gold = copper;
        snap.trade.accepted = false;
        owner.trade.accepted = false;
        return true;
    }

    public static boolean clearCompanionTradeItem(WorldSession ownerSession, int tradeSlot) {
        Player owner = ownerSession == null ? null : ownerSession.player();
        if (owner == null || owner.companion == null || owner.trade == null || !owner.trade.companionTrade) {
            return false;
        }
        Player snap = owner.companion.snapshot();
        if (snap == null || snap.trade == null || tradeSlot < 0 || tradeSlot >= COMPANION_DEPOSIT_SLOTS) {
            return false;
        }
        snap.trade.slots[tradeSlot] = null;
        snap.trade.accepted = false;
        owner.trade.accepted = false;
        return true;
    }

    public static void acceptTrade(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() >= 4) {
            in.getU32();
        }
        Player p = s.player();
        if (p.trade == null || p.trade.partner == null || p.trade.partner.trade == null) {
            return;
        }
        Player o = p.trade.partner;
        p.trade.accepted = true;
        if (p.trade.companionTrade && o.session == null) {
            o.trade.accepted = true;
        }
        if (!o.trade.accepted) {
            tradeStatus(o.session, TRADE_ACCEPT, 0, 0);
            return;
        }
        Entity distanceTo = o;
        if (p.trade.companionTrade && p.trade.partner != null && p.companions != null) {
            for (Companion c : p.companions) {
                if (c != null && c.snapshot() == p.trade.partner && c.worldBody() != null) {
                    distanceTo = c.worldBody();
                    break;
                }
            }
        }
        if (p.distance2d(distanceTo) > TRADE_DISTANCE) {
            if (p.trade.companionTrade) {
                CompanionPartyAddon.pushTradeDone(s, false);
            } else {
                tradeStatus(s, TRADE_TOO_FAR, 0, 0);
                tradeStatus(o.session, TRADE_TOO_FAR, 0, 0);
            }
            clearTrade(p);
            clearTrade(o);
            return;
        }
        if (p.trade.companionTrade) {
            java.util.ArrayList<Item> leftOwner = new java.util.ArrayList<>();
            java.util.ArrayList<Integer> leftSlots = new java.util.ArrayList<>();
            java.util.ArrayList<Item> gainedOwner = new java.util.ArrayList<>();
            swapTradedCompanion(p, o, leftOwner, leftSlots, gainedOwner);
            saveTraders(world, p, o);
            syncOwnerAfterCompanionTrade(s, p, leftOwner, leftSlots, gainedOwner);
            CompanionPartyAddon.pushTradeDone(s, true);
            clearTrade(p);
            clearTrade(o);
            return;
        }
        if (!swapTraded(p, o)) {
            return;
        }
        saveTraders(world, p, o);
        tradeStatus(s, TRADE_COMPLETE, 0, 0);
        tradeStatus(o.session, TRADE_COMPLETE, 0, 0);
        clearTrade(p);
        clearTrade(o);
    }

    /** TradeHandler.cpp HandleAcceptTradeOpcode: both sides in one transaction. */
    private static void saveTraders(World world, Player a, Player b) {
        if (world == null || world.characters == null) {
            return;
        }
        world.characters.together(() -> {
            world.characters.save(a);
            world.characters.save(b);
        });
    }

    public static void cancelTrade(WorldSession s) {
        Player p = s == null ? null : s.player();
        if (p == null || p.trade == null) {
            return;
        }
        Player o = p.trade.partner;
        boolean companion = p.trade.companionTrade;
        if (companion) {
            CompanionPartyAddon.pushTradeDone(s, false);
        } else {
            tradeStatus(s, TRADE_CANCELED, 0, 0);
        }
        if (o != null) {
            if (!companion) {
                tradeStatus(o.session, TRADE_CANCELED, 0, 0);
            }
            clearTrade(o);
        }
        clearTrade(p);
    }

    /** Cancel an open companion trade when the companion is dismissed. */
    public static void cancelCompanionTrade(Player owner) {
        if (owner == null || owner.trade == null || !owner.trade.companionTrade) {
            return;
        }
        cancelTrade(owner.session);
    }

    public static void sendMail(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        String receiver = in.getCString();
        String subject = in.getCString();
        String body = in.getCString();
        if (in.remaining() >= 8) {
            in.getU32();
            in.getU32();
        }
        int itemCount = in.remaining() > 0 ? in.getU8() : 0;
        if (itemCount > MAX_MAIL_ITEMS) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_TOO_MANY, 0, 0);
            return;
        }
        java.util.ArrayList<Item> attached = new java.util.ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            if (in.remaining() < 9) {
                mailResult(s, 0, MAIL_SEND, MAIL_ERR_ATTACH, 0, 0);
                return;
            }
            in.getU8();
            long itemGuid = in.getU64();
            Item it = s.player().items.get(Guid.low(itemGuid));
            if (it == null) {
                mailResult(s, 0, MAIL_SEND, MAIL_ERR_ATTACH, 0, 0);
                return;
            }
            ItemTemplate t = world.objectMgr.item(it.entry);
            if (it.soulbound || t != null && ((t.flags & AuctionHandler.ITEM_FLAG_CONJURED) != 0 || t.duration != 0)) {
                mailResult(s, 0, MAIL_SEND, MAIL_ERR_EQUIP, EQUIP_ERR_MAIL_BOUND_ITEM, 0);
                return;
            }
            attached.add(it);
        }
        int money = in.remaining() >= 4 ? in.getU32() : 0;
        int cod = in.remaining() >= 4 ? in.getU32() : 0;
        Player p = s.player();
        if (p.name.equalsIgnoreCase(receiver)) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_SELF, 0, 0);
            return;
        }
        Player dest = world.playerByName(receiver);
        if (dest == null) {
            dest = world.characters.storedByName(receiver);
        }
        if (dest == null) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_NOT_FOUND, 0, 0);
            return;
        }
        if (money != 0 && cod != 0) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        int postage = MAIL_POSTAGE * Math.max(1, attached.size());
        if (p.money < (long) postage + Integer.toUnsignedLong(money)) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_MONEY, 0, 0);
            return;
        }
        ItemHandover.money(p, -postage - money);
        Mail m = new Mail();
        m.id = world.characters.nextMailId();
        m.sender = Guid.low(p.guid);
        m.receiver = Guid.low(dest.guid);
        m.subject = subject;
        m.body = body;
        m.money = money;
        m.cod = cod;
        m.checked = body.isEmpty() ? 0 : 0x10;
        long now = world.nowMs() / 1000;
        m.deliverTime = attached.isEmpty() || dest.accountId == p.accountId ? now : now + PARCEL_DELAY_SEC;
        m.expireTime = m.deliverTime + 30L * 24 * 3600;
        for (Item it : attached) {
            ItemHandover.leave(p, it);
            m.items.add(it);
        }
        world.characters.storeMail(m);
        world.characters.save(p);
        mailResult(s, m.id, MAIL_SEND, MAIL_OK, 0, 0);
        Player live = world.playerByGuid(dest.guid);
        if (live != null && live.session != null && m.deliverTime <= now) {
            live.session.send(Opcodes.SMSG_RECEIVED_MAIL, u32(0));
        }
    }

    /** Cash on delivery: the receiver pays before the first item, and the sender finds the money in the post. */
    private static void payOnDelivery(World world, Player p, Mail parcel) {
        Mail payment = new Mail();
        payment.id = world.characters.nextMailId();
        payment.sender = Guid.low(p.guid);
        payment.receiver = parcel.sender;
        payment.subject = parcel.subject;
        payment.money = parcel.cod;
        payment.checked = Mail.MAIL_CHECK_MASK_COD_PAYMENT;
        payment.deliverTime = world.nowMs() / 1000;
        payment.expireTime = payment.deliverTime + 30L * 24 * 3600;
        world.characters.storeMail(payment);
        ItemHandover.money(p, -parcel.cod);
        parcel.cod = 0;
        Player sender = world.playerByGuid(Guid.player(parcel.sender));
        if (sender != null && sender.session != null) {
            sender.session.send(Opcodes.SMSG_RECEIVED_MAIL, u32(0));
        }
    }

    /** Enchantment slots in a mail or an auction. */
    private static final int MAIL_ENCHANTS = 6;

    public static void getMailList(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() >= 8) {
            in.getU64();
        }
        long now = world.nowMs() / 1000;
        java.util.List<Mail> inbox = world.characters.inbox(Guid.low(s.player().guid), now);
        int n = Math.min(50, inbox.size());
        WowBuffer out = new WowBuffer(8);
        out.putU8(n);
        for (int i = 0; i < n; i++) {
            Mail m = inbox.get(i);
            WowBuffer row = new WowBuffer(128);
            row.putU32(m.id);
            row.putU8(m.messageType);
            if (m.messageType == Mail.MAIL_NORMAL) {
                row.putU64(m.sender);
            } else {
                row.putU32(m.messageType == Mail.MAIL_ITEM ? 0 : m.sender);
            }
            row.putU32(m.cod);
            row.putU32(m.textId);
            if (m.textId != 0) {
                world.objectMgr.itemTexts.put(m.textId, m.body);
            }
            row.putU32(0);
            row.putU32(m.stationery);
            row.putU32(m.money);
            row.putU32(m.checked);
            row.putFloat(Math.max(0f, (m.expireTime - now) / 86400f));
            row.putU32(m.templateId);
            row.putCString(m.subject);
            row.putU8(m.items.size());
            for (int k = 0; k < m.items.size(); k++) {
                Item it = m.items.get(k);
                row.putU8(k);
                row.putU32(Guid.low(it.guid));
                row.putU32(it.entry);
                org.tbc.world.content.RandomProperties.apply(it, world.objectMgr.item(it.entry));
                for (int slot = 0; slot < MAIL_ENCHANTS; slot++) {
                    row.putU32(0);
                    row.putU32(0);
                    row.putU32(it.enchantIn(slot));
                }
                row.putU32(it.randomProperty);
                row.putU32(it.propertySeed);
                row.putU8(it.count);
                row.putU32(0);
                row.putU32(it.durability);
                row.putU32(it.durability);
            }
            byte[] body = row.array();
            out.putU16(body.length);
            out.putBytes(body);
        }
        s.send(Opcodes.SMSG_MAIL_LIST_RESULT, out.array());
    }

    public static void takeMailItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 16) {
            mailResult(s, 0, MAIL_ITEM_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        int itemLow = in.getU32();
        Mail m = world.characters.mail(mailId);
        if (m == null || m.receiver != Guid.low(s.player().guid) || m.state == Mail.MAIL_STATE_DELETED
                || m.deliverTime > world.nowMs() / 1000) {
            mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        Player p = s.player();
        if (Integer.toUnsignedLong(m.cod) > p.money) {
            mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_ERR_MONEY, 0, 0);
            return;
        }
        int bagSlot = p.firstFreeBagSlot();
        if (bagSlot < 0) {
            mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_ERR_EQUIP, EQUIP_ERR_INVENTORY_FULL, 0);
            return;
        }
        Item taken = null;
        for (int i = 0; i < m.items.size(); i++) {
            if (Guid.low(m.items.get(i).guid) == itemLow) {
                taken = m.items.remove(i);
                break;
            }
        }
        if (taken == null) {
            mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        if (m.cod != 0) {
            payOnDelivery(world, p, m);
        }
        taken.ownerGuid = Guid.low(p.guid);
        taken.bag = 0;
        taken.slot = bagSlot;
        if (taken.displayId == 0) {
            int durability = taken.durability;
            org.tbc.world.content.ItemStore.fill(taken, world.objectMgr.item(taken.entry));
            taken.durability = durability > 0 ? durability : taken.durability;
        }
        p.items.put(Guid.low(taken.guid), taken);
        p.dirty = true;
        p.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + bagSlot * 2, UpdateBuilder.itemGuid(taken));
        org.tbc.world.content.StoredItemAnnounce.send(p, taken, s::send);
        world.characters.storeMail(m);
        world.characters.save(p);
        mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_OK, itemLow, taken.count);
    }

    /** MailHandler.cpp HandleMailTakeMoney — result then ModifyMoney + COINAGE. */
    public static void takeMailMoney(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            mailResult(s, 0, MAIL_MONEY_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        Mail m = world.characters.mail(mailId);
        long now = world.nowMs() / 1000;
        if (m == null || m.receiver != Guid.low(s.player().guid) || m.deliverTime > now
                || m.state == Mail.MAIL_STATE_DELETED) {
            mailResult(s, mailId, MAIL_MONEY_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        mailResult(s, mailId, MAIL_MONEY_TAKEN, MAIL_OK, 0, 0);
        Player p = s.player();
        p.setMoney(p.money + m.money);
        m.money = 0;
        world.characters.storeMail(m);
        world.characters.save(p);
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        s.send(pkt.opcode(), pkt.payload());
    }

    /** MailHandler.cpp HandleQueryNextMailTime — unread senders or float -DAY. */
    public static void queryNextMailTime(WorldSession s, World world, WowBuffer in) {
        long now = world.nowMs() / 1000;
        java.util.List<Mail> inbox = world.characters.inbox(Guid.low(s.player().guid), now);
        java.util.ArrayList<Mail> unread = new java.util.ArrayList<>();
        for (Mail m : inbox) {
            if ((m.checked & Mail.MAIL_CHECK_MASK_READ) != 0) {
                continue;
            }
            unread.add(m);
            if (unread.size() == 3) {
                break;
            }
        }
        WowBuffer out = new WowBuffer(8 + unread.size() * 24);
        if (unread.isEmpty()) {
            out.putFloat(-86400f);
            out.putU32(0);
        } else {
            out.putU32(0);
            out.putU32(unread.size());
            for (Mail m : unread) {
                out.putU64(Guid.player(m.sender));
                out.putU32(m.sender);
                out.putU32(0);
                out.putU32(m.stationery);
                out.putFloat(0f);
            }
        }
        s.send(Opcodes.MSG_QUERY_NEXT_MAIL_TIME, out.array());
    }

    /** MailHandler.cpp HandleMailCreateTextItem — Plain Letter 8383 + MAIL_CHECK_MASK_COPIED. */
    public static void createMailTextItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            mailResult(s, 0, MAIL_MADE_PERMANENT, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        if (in.remaining() >= 4) {
            in.getU32();
        }
        Mail m = world.characters.mail(mailId);
        long now = world.nowMs() / 1000;
        if (m == null || m.receiver != Guid.low(s.player().guid)
                || m.state == Mail.MAIL_STATE_DELETED || m.deliverTime > now
                || m.body == null || m.body.isEmpty()) {
            mailResult(s, mailId, MAIL_MADE_PERMANENT, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        Player p = s.player();
        int bagSlot = p.firstFreeBagSlot();
        if (bagSlot < 0) {
            mailResult(s, mailId, MAIL_MADE_PERMANENT, MAIL_ERR_EQUIP, EQUIP_ERR_INVENTORY_FULL, 0);
            return;
        }
        Item it = new Item(world.characters.nextItemGuid(), Mail.MAIL_BODY_ITEM_TEMPLATE);
        it.ownerGuid = Guid.low(p.guid);
        it.bag = 0;
        it.slot = bagSlot;
        p.items.put(Guid.low(it.guid), it);
        m.checked = m.checked | Mail.MAIL_CHECK_MASK_COPIED;
        m.state = Mail.MAIL_STATE_CHANGED;
        world.characters.storeMail(m);
        s.send(Opcodes.SMSG_ITEM_PUSH_RESULT, encodeItemPush(p, it));
        mailResult(s, mailId, MAIL_MADE_PERMANENT, MAIL_OK, 0, 0);
    }

    /** MailHandler.cpp HandleMailReturnToSender — delete inbox row, mail the original sender. */
    public static void returnMailToSender(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            mailResult(s, 0, MAIL_RETURNED_TO_SENDER, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        if (in.remaining() >= 8) {
            in.getU64();
        }
        Mail m = world.characters.mail(mailId);
        long now = world.nowMs() / 1000;
        if (m == null || m.receiver != Guid.low(s.player().guid)
                || m.state == Mail.MAIL_STATE_DELETED || m.deliverTime > now) {
            mailResult(s, mailId, MAIL_RETURNED_TO_SENDER, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        m.state = Mail.MAIL_STATE_DELETED;
        world.characters.storeMail(m);
        if (m.sender != 0) {
            Mail back = new Mail();
            back.id = world.characters.nextMailId();
            back.sender = Guid.low(s.player().guid);
            back.receiver = m.sender;
            back.subject = m.subject;
            back.body = m.body;
            back.money = m.money;
            back.stationery = m.stationery;
            back.checked = Mail.MAIL_CHECK_MASK_RETURNED;
            Player dest = world.playerByGuid(Guid.player(m.sender));
            long delay = 0;
            if (!m.items.isEmpty() && dest != null && dest.accountId != s.player().accountId) {
                delay = 3600;
            }
            back.deliverTime = now + delay;
            back.expireTime = back.deliverTime + 30L * 24 * 3600;
            back.items.addAll(m.items);
            m.items.clear();
            world.characters.storeMail(m);
            world.characters.storeMail(back);
            if (dest != null && dest.session != null && back.deliverTime <= now) {
                dest.session.send(Opcodes.SMSG_RECEIVED_MAIL, u32(0));
            }
        }
        mailResult(s, mailId, MAIL_RETURNED_TO_SENDER, MAIL_OK, 0, 0);
    }

    /** MailHandler.cpp HandleMailMarkAsRead — OR MAIL_CHECK_MASK_READ; no SMSG. */
    public static void markMailRead(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        Mail m = world.characters.mail(mailId);
        if (m == null || m.receiver != Guid.low(s.player().guid)) {
            return;
        }
        m.checked = m.checked | Mail.MAIL_CHECK_MASK_READ;
        m.state = Mail.MAIL_STATE_CHANGED;
        world.characters.storeMail(m);
    }

    /** MailHandler.cpp HandleMailDelete — COD cannot be deleted; missing mail still MAIL_OK. */
    public static void deleteMail(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            mailResult(s, 0, MAIL_DELETED, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        if (in.remaining() >= 4) {
            in.getU32();
        }
        Mail m = world.characters.mail(mailId);
        if (m != null && m.receiver == Guid.low(s.player().guid)) {
            if (m.cod != 0) {
                mailResult(s, mailId, MAIL_DELETED, MAIL_ERR_INTERNAL, 0, 0);
                return;
            }
            m.state = Mail.MAIL_STATE_DELETED;
            world.characters.storeMail(m);
        }
        mailResult(s, mailId, MAIL_DELETED, MAIL_OK, 0, 0);
    }

    private static int countSocial(Player p, int flag) {
        int n = 0;
        for (Player.Friend f : p.friends) {
            if ((f.flags & flag) != 0) {
                n++;
            }
        }
        return n;
    }

    private static boolean swapTraded(Player a, Player b) {
        Item[] fromA = new Item[TRADE_TRADED];
        Item[] fromB = new Item[TRADE_TRADED];
        int nA = 0;
        int nB = 0;
        for (int i = 0; i < TRADE_TRADED; i++) {
            if (a.trade.slots[i] != null) {
                fromA[nA++] = a.trade.slots[i];
            }
            if (b.trade.slots[i] != null) {
                fromB[nB++] = b.trade.slots[i];
            }
        }
        int freeA = countFree(a) + nA;
        int freeB = countFree(b) + nB;
        if (freeA < nB || freeB < nA) {
            return false;
        }
        for (int i = 0; i < nA; i++) {
            a.items.remove(Guid.low(fromA[i].guid));
        }
        for (int i = 0; i < nB; i++) {
            b.items.remove(Guid.low(fromB[i].guid));
        }
        for (int i = 0; i < nA; i++) {
            give(b, fromA[i]);
        }
        for (int i = 0; i < nB; i++) {
            give(a, fromB[i]);
        }
        int goldA = a.trade.gold;
        int goldB = b.trade.gold;
        a.setMoney(a.money - goldA + goldB);
        b.setMoney(b.money - goldB + goldA);
        if (goldA != 0 || goldB != 0) {
            sendCoinage(a);
            sendCoinage(b);
        }
        return true;
    }

    /**
     * Companion deposit: gold always moves (clamped); items in slot order until the
     * recipient's backpack is full — leftovers stay on the giver (TP-COMP-017).
     */
    private static void swapTradedCompanion(Player owner, Player snap,
                                            java.util.List<Item> leftOwner,
                                            java.util.List<Integer> leftSlots,
                                            java.util.List<Item> gainedOwner) {
        int goldOwner = Math.min(Math.max(0, owner.trade.gold), owner.money);
        int goldSnap = Math.min(Math.max(0, snap.trade.gold), snap.money);
        owner.setMoney(owner.money - goldOwner + goldSnap);
        snap.setMoney(snap.money - goldSnap + goldOwner);
        owner.trade.gold = 0;
        snap.trade.gold = 0;

        for (int i = 0; i < COMPANION_DEPOSIT_SLOTS; i++) {
            Item it = owner.trade.slots[i];
            if (it == null) {
                continue;
            }
            if (countFree(snap) <= 0) {
                break;
            }
            leftSlots.add(it.slot);
            owner.items.remove(Guid.low(it.guid));
            owner.trade.slots[i] = null;
            leftOwner.add(it);
            give(snap, it);
        }
        for (int i = 0; i < COMPANION_DEPOSIT_SLOTS; i++) {
            Item it = snap.trade.slots[i];
            if (it == null) {
                continue;
            }
            if (countFree(owner) <= 0) {
                break;
            }
            snap.items.remove(Guid.low(it.guid));
            snap.trade.slots[i] = null;
            give(owner, it);
            gainedOwner.add(it);
        }
    }

    private static void syncOwnerAfterCompanionTrade(WorldSession s, Player p,
                                                     java.util.List<Item> removed,
                                                     java.util.List<Integer> removedSlots,
                                                     java.util.List<Item> added) {
        if (s == null || p == null) {
            return;
        }
        for (int i = 0; i < removed.size(); i++) {
            Item it = removed.get(i);
            int invSlot = removedSlots.get(i);
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + invSlot * 2;
            p.setGuid(field, 0);
            WowBuffer destroy = new WowBuffer(8);
            destroy.putU64(it.guid);
            s.send(Opcodes.SMSG_DESTROY_OBJECT, destroy.array());
            var clear = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            s.send(clear.opcode(), clear.payload());
        }
        for (Item it : added) {
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createItem(it, p.guid));
            s.send(pkt.opcode(), pkt.payload());
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2;
            p.setGuid(field, it.guid);
            var slot = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            s.send(slot.opcode(), slot.payload());
        }
        sendCoinage(p);
    }

    /** Backpack free slots for companion TradeUI. */
    public static int freeBagSlots(Player p) {
        return countFree(p);
    }

    private static int countFree(Player p) {
        int n = 0;
        for (int s = Player.INVENTORY_SLOT_ITEM_START; s < Player.INVENTORY_SLOT_ITEM_END; s++) {
            if (p.itemAt(0, s) == null) {
                n++;
            }
        }
        return n;
    }

    private static void give(Player p, Item it) {
        it.ownerGuid = Guid.low(p.guid);
        it.bag = 0;
        it.slot = p.firstFreeBagSlot();
        p.items.put(Guid.low(it.guid), it);
    }

    private static void clearTrade(Player p) {
        p.trade = null;
    }

    private static void sendGroupList(Group g) {
        for (Player m : g.members) {
            if (m.session != null) {
                m.session.send(Opcodes.SMSG_GROUP_LIST, g.listFor(m));
            }
        }
    }

    private static void sendUpdateTrade(WorldSession to, Player.TradeData view, boolean traderView) {
        if (to == null || view == null) {
            return;
        }
        WowBuffer b = new WowBuffer(32 + TRADE_SLOTS * (1 + 18 * 4));
        b.putU8(traderView ? 1 : 0);
        b.putU32(0);
        b.putU32(TRADE_SLOTS);
        b.putU32(TRADE_SLOTS);
        b.putU32(view.gold);
        b.putU32(0);
        for (int i = 0; i < TRADE_SLOTS; i++) {
            b.putU8(i);
            putTradeSlotPayload(b, view.slots[i]);
        }
        to.send(Opcodes.SMSG_TRADE_STATUS_EXTENDED, b.array());
    }

    /** trade.md filled slot: 18 × u32 (itemId…durability). */
    private static void putTradeSlotPayload(WowBuffer b, Item it) {
        if (it == null) {
            for (int j = 0; j < 18; j++) {
                b.putU32(0);
            }
            return;
        }
        b.putU32(it.entry);
        b.putU32(it.displayId);
        b.putU32(it.count);
        b.putU32(0);
        b.putU64(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU64(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(it.durability);
        b.putU32(it.durability);
    }

    private static void sendCoinage(Player p) {
        if (p.session == null) {
            return;
        }
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        p.session.send(pkt.opcode(), pkt.payload());
    }

    static void partyResult(WorldSession s, int op, String name, int result) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(op);
        b.putCString(name == null ? "" : name);
        b.putU32(result);
        s.send(Opcodes.SMSG_PARTY_COMMAND_RESULT, b.array());
    }

    private static void tradeStatus(WorldSession s, int status, long guid, int extra) {
        if (s == null) {
            return;
        }
        WowBuffer b = new WowBuffer(16);
        b.putU32(status);
        if (status == TRADE_BEGIN) {
            b.putU64(guid);
        } else if (status == TRADE_OPEN) {
            b.putU32(extra);
        }
        s.send(Opcodes.SMSG_TRADE_STATUS, b.array());
    }

    private static void friendStatus(WorldSession s, int result, long guid, String note,
                                     int status, int area, int level, int clazz) {
        WowBuffer b = new WowBuffer(32);
        b.putU8(result);
        b.putU64(guid);
        if (result == FRIEND_ADDED_OFFLINE || result == FRIEND_ADDED_ONLINE) {
            b.putCString(note == null ? "" : note);
        }
        if (result == FRIEND_ADDED_ONLINE) {
            b.putU8(status);
            b.putU32(area);
            b.putU32(level);
            b.putU32(clazz);
        }
        s.send(Opcodes.SMSG_FRIEND_STATUS, b.array());
    }

    private static byte[] encodeItemPush(Player p, Item it) {
        WowBuffer b = new WowBuffer(48);
        b.putU64(p.guid);
        b.putU32(1);
        b.putU32(0);
        b.putU32(1);
        b.putU8(it.bag);
        b.putU32(it.slot);
        b.putU32(it.entry);
        b.putU32(0);
        b.putU32(0);
        b.putU32(it.count);
        b.putU32(it.count);
        return b.array();
    }

    private static void mailResult(WorldSession s, int mailId, int action, int error, int itemLow, int count) {
        WowBuffer b = new WowBuffer(20);
        b.putU32(mailId);
        b.putU32(action);
        b.putU32(error);
        if (error == MAIL_ERR_EQUIP) {
            b.putU32(itemLow); // the inventory error
        } else if (action == MAIL_ITEM_TAKEN && error == MAIL_OK) {
            b.putU32(itemLow);
            b.putU32(count);
        }
        s.send(Opcodes.SMSG_SEND_MAIL_RESULT, b.array());
    }

    private static void emptyWho(WorldSession s) {
        WowBuffer out = new WowBuffer(8);
        out.putU32(0);
        out.putU32(0);
        s.send(Opcodes.SMSG_WHO, out.array());
    }

    private static byte[] u32(int... v) {
        WowBuffer b = new WowBuffer(v.length * 4);
        for (int x : v) {
            b.putU32(x);
        }
        return b.array();
    }
}
