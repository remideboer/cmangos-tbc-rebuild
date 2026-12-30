package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;

/**
 * mail / mail_items rows for {@link CharacterStore#storeMail}, and their way back after a restart.
 *
 * <p>Changes when: a letter or what is in it has to remember something else.
 * <p>Works with: {@link CharacterSocialMail} (its only caller), {@link Mail} (what is stored),
 * {@link InventoryPersist} (the items in a letter).
 */
final class MailPersist {
    /** An item in the post belongs to nobody, so that saving the receiver leaves its row alone. */
    private static final int IN_THE_POST = 0;

    private MailPersist() {}

    static void write(Connection c, Mail m, SavedRows saved) throws Exception {
        update(c, "DELETE FROM mail WHERE id = ?", m.id);
        update(c, "DELETE FROM item_instance WHERE owner_guid = 0 AND guid IN "
                + "(SELECT item_guid FROM mail_items WHERE mail_id = ?)", m.id);
        update(c, "DELETE FROM mail_items WHERE mail_id = ?", m.id);
        if (m.textId != 0) {
            update(c, "DELETE FROM item_text WHERE id = ?", m.textId);
        }
        if (m.state == Mail.MAIL_STATE_DELETED) {
            return;
        }
        if (m.textId != 0) {
            try (PreparedStatement text = c.prepareStatement("INSERT INTO item_text (id, text) VALUES (?,?)")) {
                text.setInt(1, m.textId);
                text.setString(2, m.body);
                text.executeUpdate();
            }
        }
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO mail (id,messageType,stationery,mailTemplateId,sender,receiver,subject,itemTextId,has_items,expire_time,deliver_time,money,cod,checked) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)");
        ins.setInt(1, m.id);
        ins.setInt(2, m.messageType);
        ins.setInt(3, m.stationery);
        ins.setInt(4, m.templateId);
        ins.setInt(5, m.sender);
        ins.setInt(6, m.receiver);
        ins.setString(7, m.subject);
        ins.setInt(8, m.textId);
        ins.setInt(9, m.items.isEmpty() ? 0 : 1);
        ins.setLong(10, m.expireTime);
        ins.setLong(11, m.deliverTime);
        ins.setInt(12, m.money);
        ins.setInt(13, m.cod);
        ins.setInt(14, m.checked);
        ins.executeUpdate();
        for (Item it : m.items) {
            saved.forgetItem(Guid.low(it.guid));
            update(c, "DELETE FROM item_instance WHERE guid = ?", Guid.low(it.guid));
            InventoryPersist.writeItemInstance(c, IN_THE_POST, it);
            PreparedStatement mi = c.prepareStatement(
                    "INSERT INTO mail_items (mail_id, item_guid, item_template, receiver) VALUES (?,?,?,?)");
            mi.setInt(1, m.id);
            mi.setInt(2, Guid.low(it.guid));
            mi.setInt(3, it.entry);
            mi.setInt(4, m.receiver);
            mi.executeUpdate();
        }
    }

    private static void update(Connection c, String sql, int id) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    static int nextId(Connection c, String table) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("SELECT IFNULL(MAX(id),0)+1 FROM " + table);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 1;
        }
    }

    /** Every mail of one receiver, also those still on their way. */
    static List<Mail> load(Connection c, int receiver, LongSupplier newItemGuid) throws Exception {
        List<Mail> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, messageType, stationery, mailTemplateId, sender, "
                + "subject, expire_time, deliver_time, money, cod, checked, itemTextId FROM mail WHERE receiver = ? ORDER BY id")) {
            ps.setInt(1, receiver);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Mail m = new Mail();
                m.id = rs.getInt(1);
                m.messageType = rs.getInt(2);
                m.stationery = rs.getInt(3);
                m.templateId = rs.getInt(4);
                m.sender = rs.getInt(5);
                m.receiver = receiver;
                m.subject = rs.getString(6) == null ? "" : rs.getString(6);
                m.expireTime = rs.getLong(7);
                m.deliverTime = rs.getLong(8);
                m.money = rs.getInt(9);
                m.cod = rs.getInt(10);
                m.checked = rs.getInt(11);
                m.textId = rs.getInt(12);
                out.add(m);
            }
        }
        for (Mail m : out) {
            loadItems(c, m, newItemGuid);
            loadBody(c, m);
        }
        return out;
    }

    private static void loadBody(Connection c, Mail m) throws Exception {
        if (m.textId == 0) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT text FROM item_text WHERE id = ?")) {
            ps.setInt(1, m.textId);
            ResultSet rs = ps.executeQuery();
            m.body = rs.next() && rs.getString(1) != null ? rs.getString(1) : "";
        }
    }

    private static void loadItems(Connection c, Mail m, LongSupplier newItemGuid) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("SELECT mi.item_guid, mi.item_template, ii.guid, ii.count, "
                + "ii.durability, ii.enchantments, ii.randomPropertyId, ii.charges FROM mail_items mi LEFT JOIN item_instance ii ON ii.guid = mi.item_guid "
                + "WHERE mi.mail_id = ? ORDER BY mi.item_guid")) {
            ps.setInt(1, m.id);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                // Mail from before items in the post had their own row: its guid may be in use by now.
                boolean kept = rs.getObject(3) != null;
                Item it = new Item(kept ? rs.getInt(1) : newItemGuid.getAsLong(), rs.getInt(2));
                it.count = Math.max(1, rs.getInt(4));
                it.durability = rs.getInt(5);
                InventoryPersist.readEnchants(rs.getString(6), it, System.currentTimeMillis());
                it.randomProperty = rs.getInt(7);
                InventoryPersist.readCharges(rs.getString(8), it.charges);
                m.items.add(it);
            }
        }
    }
}
