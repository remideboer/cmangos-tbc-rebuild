package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;


/**
 * The Social window: friends and ignored players, the notes on them, and the search for who is online.
 *
 * <p>Changes when: the rules or packets of those lists change. The party, trade and mail are in {@link PartyHandler},
 * {@link TradeHandler} and {@link MailHandler}.
 * <p>Works with: {@code CharacterStore} (keeps the lists, and finds who is offline), {@link WorldSession} (the player
 * who asks, and the way back).
 */
public final class SocialHandler {
    public static final int WHO_DISPLAY_CAP = 49;
    public static final int FRIEND_LIMIT = 50;
    public static final int IGNORE_LIMIT = 25;
    public static final int FRIEND_LIST = 0x1;
    public static final int IGNORE_LIST = 0x2;
    public static final int SOCIAL_FLAG_FRIEND = 0x01;
    public static final int SOCIAL_FLAG_IGNORED = 0x02;
    public static final int CONTACT_NOTE_LIMIT = 48;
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

    private SocialHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_CONTACT_LIST, (s, w, in) -> contactList(s, w))
                .register(Opcodes.CMSG_WHO, SocialHandler::who)
                .register(Opcodes.CMSG_ADD_FRIEND, SocialHandler::addFriend)
                .register(Opcodes.CMSG_SET_CONTACT_NOTES, SocialHandler::setContactNotes)
                .register(Opcodes.CMSG_ADD_IGNORE, SocialHandler::addIgnore)
                .register(Opcodes.CMSG_DEL_IGNORE, SocialHandler::delIgnore)
                .register(Opcodes.CMSG_DEL_FRIEND, SocialHandler::delFriend);
    }

    public static void contactList(WorldSession s, World world) {
        Player p = s.player();
        if (p == null) {
            s.send(Opcodes.SMSG_CONTACT_LIST, new byte[8]);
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
                Player o = world.maps.playerByGuid(f.guid);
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
        Player t = world.maps.playerByName(name);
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
        Player t = world.maps.playerByName(name);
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
        for (Player o : world.maps.playersOnline()) {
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

    private static int countSocial(Player p, int flag) {
        int n = 0;
        for (Player.Friend f : p.friends) {
            if ((f.flags & flag) != 0) {
                n++;
            }
        }
        return n;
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

    private static void emptyWho(WorldSession s) {
        WowBuffer out = new WowBuffer(8);
        out.putU32(0);
        out.putU32(0);
        s.send(Opcodes.SMSG_WHO, out.array());
    }
}
