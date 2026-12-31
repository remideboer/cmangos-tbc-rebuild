package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Friends, declined names and the mailbox of a character, in memory and in the database, on behalf of
 * {@link CharacterStore}.
 *
 * <p>Changes when: a friend, a note or a letter remembers something else, or is looked up in another way.
 * <p>Works with: {@link CharacterStore} (its only caller), {@link MailPersist} and {@link SocialPersist} (the tables),
 * {@link CharacterSaveWriter} (writes off the world thread).
 */
final class CharacterSocialMail {
    private static final Logger log = LoggerFactory.getLogger(CharacterSocialMail.class);

    private static final Upsert DECLINED = Upsert.of("character_declined_name", "character_id", "genitive", "dative",
            "accusative", "instrumental", "prepositional");

    private final DbPool chars;
    private final CharacterSaveWriter writer;
    private final Map<Integer, List<Player.Friend>> social = new ConcurrentHashMap<>();
    private final Map<Integer, Mail> mails = new ConcurrentHashMap<>();
    private final Map<Integer, List<Integer>> inbox = new ConcurrentHashMap<>();
    private final Map<Integer, String[]> declined = new ConcurrentHashMap<>();
    private final AtomicInteger nextMail = new AtomicInteger(1);

    CharacterSocialMail(DbPool chars) {
        this.chars = chars;
        this.writer = CharacterSaveWriter.forPool(chars);
        if (chars == null) {
            return;
        }
        writer.flush();
        try (Connection c = chars.get()) {
            nextMail.set(MailPersist.nextId(c));
        } catch (Exception e) {
            log.warn("mail id max: {}", e.getMessage());
        }
    }

    /** The mailbox of a character that logs in for the first time since the server started. */
    void loadMailSql(Connection c, Player p) throws Exception {
        for (Mail m : MailPersist.load(c, Guid.low(p.guid))) {
            if (mails.putIfAbsent(m.id, m) == null) {
                inbox.computeIfAbsent(m.receiver, k -> new ArrayList<>()).add(m.id);
            }
        }
    }

    void attachSocial(Player p) {
        p.friends.clear();
        List<Player.Friend> rows = social.get(Guid.low(p.guid));
        if (rows == null) {
            return;
        }
        for (Player.Friend f : rows) {
            Player.Friend c = new Player.Friend();
            c.guid = f.guid;
            c.flags = f.flags;
            c.note = f.note;
            p.friends.add(c);
        }
    }

    void setDeclinedNames(long guid, String[] cases) {
        declined.put(Guid.low(guid), cases.clone());
        if (chars == null) {
            return;
        }
        int g = Guid.low(guid);
        List<Object> row = new ArrayList<>(List.of(g));
        for (String name : cases) {
            row.add(name == null ? "" : name);
        }
        writer.submit((c, saved) -> DECLINED.write(c, row), g);
    }

    void attachDeclined(Player p) {
        String[] cases = declined.get(Guid.low(p.guid));
        p.declinedNames = cases == null ? null : cases.clone();
    }

    void addFriend(int guid, Player.Friend row) {
        social.computeIfAbsent(guid, k -> new ArrayList<>()).add(row);
        store(guid, row);
    }

    /** In the queue of the writer: the character itself can still be waiting there. */
    private void store(int guid, Player.Friend row) {
        Player.Friend copy = new Player.Friend();
        copy.guid = row.guid;
        copy.flags = row.flags;
        copy.note = row.note;
        writer.submit((c, saved) -> SocialPersist.write(c, guid, copy), guid);
    }

    void setFriendNote(int guid, long friendGuid, String note) {
        List<Player.Friend> rows = social.get(guid);
        if (rows == null) {
            return;
        }
        Player.Friend found = null;
        for (Player.Friend f : rows) {
            if (f.guid == friendGuid) {
                found = f;
                break;
            }
        }
        if (found == null) {
            return;
        }
        found.note = note == null ? "" : note;
        store(guid, found);
    }

    void removeFriend(int guid, long friendGuid) {
        List<Player.Friend> rows = social.get(guid);
        if (rows != null) {
            rows.removeIf(f -> f.guid == friendGuid);
        }
        writer.submit((c, saved) -> SocialPersist.delete(c, guid, friendGuid), guid);
    }

    int nextMailId() {
        return nextMail.getAndIncrement();
    }

    void storeMail(Mail m) {
        if (m.textId == 0 && m.body != null && !m.body.isEmpty()) {
            m.textId = m.id;
        }
        mails.put(m.id, m);
        inbox.computeIfAbsent(m.receiver, k -> new ArrayList<>());
        List<Integer> ids = inbox.get(m.receiver);
        if (!ids.contains(m.id)) {
            ids.add(m.id);
        }
        Mail copy = m.copy(PlayerPersist::copyItem);
        writer.submit((c, saved) -> MailPersist.write(c, copy, saved), m.receiver);
    }

    /** The mail of a character that is deleted: its letters go, its unpaid parcels go back. */
    void characterGone(int guid, long nowMs) {
        List<Mail> parcels = new ArrayList<>();
        for (int id : inbox.getOrDefault(guid, List.of())) {
            Mail m = mails.get(id);
            if (m != null && m.receiver == guid) {
                mails.remove(id);
                if (chars == null && m.cod != 0 && m.state != Mail.MAIL_STATE_DELETED) {
                    parcels.add(m);
                }
            }
        }
        inbox.remove(guid);
        if (chars == null) {
            sendBack(parcels, nowMs);
        } else {
            returnUnclaimed(nowMs);
        }
    }

    /** Also what an earlier run of the server did not come to. */
    void returnUnclaimed(long nowMs) {
        if (chars == null) {
            return;
        }
        writer.flush();
        try (Connection c = chars.get()) {
            sendBack(MailPersist.unclaimed(c), nowMs);
        } catch (Exception e) {
            log.error("parcels without a receiver stay at the post office for now: {}", e.getMessage());
        }
    }

    private void sendBack(List<Mail> parcels, long nowMs) {
        for (Mail m : parcels) {
            m.returnUnclaimed(nowMs / 1000);
            storeMail(m);
        }
    }

    Mail mail(int id) {
        return mails.get(id);
    }

    List<Mail> inbox(int receiver, long nowUnix) {
        List<Mail> out = new ArrayList<>();
        for (int id : inbox.getOrDefault(receiver, List.of())) {
            Mail m = mails.get(id);
            if (m != null && m.deliverTime <= nowUnix && m.state != Mail.MAIL_STATE_DELETED) {
                out.add(m);
            }
        }
        return out;
    }

    void loadSocialSql(Connection c, Player p) throws Exception {
        social.put(Guid.low(p.guid), SocialPersist.load(c, Guid.low(p.guid)));
    }

    void loadDeclinedSql(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT genitive, dative, accusative, instrumental, prepositional FROM character_declined_name WHERE character_id = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        if (!rs.next()) {
            return;
        }
        String[] cases = new String[5];
        cases[0] = rs.getString(1);
        cases[1] = rs.getString(2);
        cases[2] = rs.getString(3);
        cases[3] = rs.getString(4);
        cases[4] = rs.getString(5);
        declined.put(Guid.low(p.guid), cases);
    }
}
