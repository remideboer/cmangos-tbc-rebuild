package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;

/** mail / mail_items rows for {@link CharacterStore#storeMail}. */
final class MailPersist {
    private MailPersist() {}

    static void write(Connection c, Mail m) throws Exception {
        PreparedStatement del = c.prepareStatement("DELETE FROM mail WHERE id = ?");
        del.setInt(1, m.id);
        del.executeUpdate();
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO mail (id,messageType,stationery,mailTemplateId,sender,receiver,subject,itemTextId,has_items,expire_time,deliver_time,money,cod,checked) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)");
        ins.setInt(1, m.id);
        ins.setInt(2, m.messageType);
        ins.setInt(3, m.stationery);
        ins.setInt(4, 0);
        ins.setInt(5, m.sender);
        ins.setInt(6, m.receiver);
        ins.setString(7, m.subject);
        ins.setInt(8, 0);
        ins.setInt(9, m.items.isEmpty() ? 0 : 1);
        ins.setLong(10, m.expireTime);
        ins.setLong(11, m.deliverTime);
        ins.setInt(12, m.money);
        ins.setInt(13, m.cod);
        ins.setInt(14, m.checked);
        ins.executeUpdate();
        PreparedStatement di = c.prepareStatement("DELETE FROM mail_items WHERE mail_id = ?");
        di.setInt(1, m.id);
        di.executeUpdate();
        for (Item it : m.items) {
            PreparedStatement mi = c.prepareStatement(
                    "INSERT INTO mail_items (mail_id, item_guid, item_template, receiver) VALUES (?,?,?,?)");
            mi.setInt(1, m.id);
            mi.setInt(2, Guid.low(it.guid));
            mi.setInt(3, it.entry);
            mi.setInt(4, m.receiver);
            mi.executeUpdate();
        }
    }
}
