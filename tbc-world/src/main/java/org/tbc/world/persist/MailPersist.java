package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The letters of {@link CharacterStore#storeMail}, and their way back after a restart. A letter and what is in it are
 * owned by the receiver; a parcel that still has to be paid for is owned by the post office.
 *
 * <p>Changes when: a letter has to remember something else.
 * <p>Works with: {@link CharacterSocialMail} (its only caller), {@link Mail} (what is stored),
 * {@link ItemPersist} (the items in a letter).
 */
final class MailPersist {
    private static final long SECOND_MS = 1000;
    /** By {@code MailMessageType}; 1 does not exist. */
    private static final List<String> SENDER_KINDS =
            List.of("character", "", "auction_house", "creature", "object", "item");

    private static final Upsert LETTER = Upsert.of("mail", "id", "owner_id", "sender_kind", "subject", "body", "money",
            "stationery_id", "flags", "deliver_at", "expires_at");
    private static final Upsert PRICE = Upsert.of("parcel", "mail_id", "price");
    private static final Upsert RECEIVER = Upsert.of("parcel_receiver", "mail_id", "character_id");
    private static final Upsert SENDER = Upsert.of("mail_from_character", "mail_id", "character_id");
    private static final Upsert WORLD_SENDER = Upsert.of("mail_from_world", "mail_id", "sender_id");
    private static final Upsert TEMPLATE = Upsert.of("mail_from_template", "mail_id", "template_id");
    private static final Upsert CONTENT = Upsert.of("mail_item", "item_id", "owner_id", "mail_id");

    private MailPersist() {}

    static void write(Connection c, Mail m, SavedRows saved) throws SQLException {
        Set<Integer> before = inside(c, m.id);
        before.forEach(saved::forgetItem);
        ItemPersist.release(c, before);
        // What is sent to somebody who does not exist any more lapses.
        if (m.state == Mail.MAIL_STATE_DELETED || !exists(c, m.receiver)) {
            drop(c, before);
            ItemPersist.update(c, "DELETE FROM mail WHERE id = " + m.id);
            return;
        }
        int owner = m.cod == 0 ? m.receiver : ItemPersist.POST_OFFICE;
        LETTER.write(c, List.of(m.id, owner, SENDER_KINDS.get(m.messageType), m.subject == null ? "" : m.subject,
                m.body == null ? "" : m.body, Math.max(0, m.money), m.stationery, m.checked,
                m.deliverTime * SECOND_MS, m.expireTime * SECOND_MS));
        price(c, m);
        sender(c, m);
        if (m.templateId != 0) {
            TEMPLATE.write(c, List.of(m.id, m.templateId));
        }
        for (Item it : m.items) {
            saved.forgetItem(Guid.low(it.guid));
            before.remove(Guid.low(it.guid));
        }
        long nowMs = System.currentTimeMillis();
        ItemPersist.move(c, m.items.stream()
                .map(it -> ItemPersist.rows(it, owner, ItemPersist.MAIL, nowMs)).toList());
        CONTENT.write(c, m.items.stream().map(it -> List.<Object>of(Guid.low(it.guid), owner, m.id)).toList());
        drop(c, before);
    }

    private static void price(Connection c, Mail m) throws SQLException {
        if (m.cod == 0) {
            ItemPersist.update(c, "DELETE FROM parcel WHERE mail_id = " + m.id);
        } else {
            PRICE.write(c, List.of(m.id, m.cod > 0 ? m.cod : Integer.MAX_VALUE));
            RECEIVER.write(c, List.of(m.id, m.receiver));
        }
    }

    private static void sender(Connection c, Mail m) throws SQLException {
        if (m.messageType != Mail.MAIL_NORMAL) {
            WORLD_SENDER.write(c, List.of(m.id, m.sender));
        } else if (exists(c, m.sender)) {
            SENDER.write(c, List.of(m.id, m.sender));
        } else {
            ItemPersist.update(c, "DELETE FROM mail_from_character WHERE mail_id = " + m.id);
        }
    }

    private static Set<Integer> inside(Connection c, int mail) throws SQLException {
        Set<Integer> out = new LinkedHashSet<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT item_id FROM mail_item WHERE mail_id = ?")) {
            ps.setInt(1, mail);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(rs.getInt(1));
                }
            }
        }
        return out;
    }

    /** Taken out of the letter, and not with anybody yet: whoever took them is saved next. */
    private static void drop(Connection c, Set<Integer> items) throws SQLException {
        if (!items.isEmpty()) {
            ItemPersist.update(c, "DELETE FROM item WHERE place = 'mail' AND id IN (" + ItemPersist.list(items) + ")");
        }
    }

    static boolean exists(Connection c, int character) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM player_character WHERE id = ?")) {
            ps.setInt(1, character);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    static int nextId(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COALESCE(MAX(id), 0) + 1 FROM mail");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 1;
        }
    }

    /** Every letter for one receiver, also those still on their way. */
    static List<Mail> load(Connection c, int receiver) throws SQLException {
        List<Mail> out = select(c, "SELECT id FROM mail WHERE owner_id = " + receiver
                + " UNION ALL SELECT mail_id FROM parcel_receiver WHERE character_id = " + receiver);
        out.forEach(m -> m.receiver = receiver);
        return out;
    }

    /** Parcels that still have to be paid for, but whose receiver does not exist any more. */
    static List<Mail> unclaimed(Connection c) throws SQLException {
        return select(c, "SELECT p.mail_id AS id FROM parcel p LEFT JOIN parcel_receiver r ON r.mail_id = p.mail_id "
                + "WHERE r.mail_id IS NULL");
    }

    private static List<Mail> select(Connection c, String ids) throws SQLException {
        Map<Integer, Mail> out = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT m.id, m.sender_kind, m.subject, m.body, m.money, "
                + "m.stationery_id, m.flags, m.deliver_at, m.expires_at, COALESCE(p.character_id, w.sender_id, 0), "
                + "t.template_id, cod.price FROM (" + ids + ") mine JOIN mail m ON m.id = mine.id "
                + "LEFT JOIN mail_from_character p ON p.mail_id = m.id "
                + "LEFT JOIN mail_from_world w ON w.mail_id = m.id LEFT JOIN mail_from_template t ON t.mail_id = m.id "
                + "LEFT JOIN parcel cod ON cod.mail_id = m.id ORDER BY m.id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Mail m = read(rs);
                out.put(m.id, m);
            }
        }
        loadItems(c, out);
        return List.copyOf(out.values());
    }

    private static Mail read(ResultSet rs) throws SQLException {
        Mail m = new Mail();
        m.id = rs.getInt(1);
        m.messageType = SENDER_KINDS.indexOf(rs.getString(2));
        m.subject = rs.getString(3);
        m.body = rs.getString(4);
        m.textId = m.body.isEmpty() ? 0 : m.id;
        m.money = rs.getInt(5);
        m.stationery = rs.getInt(6);
        m.checked = rs.getInt(7);
        m.deliverTime = rs.getLong(8) / SECOND_MS;
        m.expireTime = rs.getLong(9) / SECOND_MS;
        m.sender = rs.getInt(10);
        m.templateId = rs.getInt(11);
        m.cod = rs.getInt(12);
        return m;
    }

    private static void loadItems(Connection c, Map<Integer, Mail> letters) throws SQLException {
        if (letters.isEmpty()) {
            return;
        }
        Map<Integer, Item> items = new HashMap<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT " + ItemPersist.COLUMNS
                + ", mi.mail_id FROM mail_item mi JOIN item i ON i.id = mi.item_id WHERE mi.mail_id IN ("
                + ItemPersist.list(letters.keySet()) + ") ORDER BY i.id")) {
            while (rs.next()) {
                Item it = ItemPersist.read(rs);
                letters.get(rs.getInt("mail_id")).items.add(it);
                items.put(Guid.low(it.guid), it);
            }
        }
        ItemPersist.loadDetails(c, items);
    }
}
