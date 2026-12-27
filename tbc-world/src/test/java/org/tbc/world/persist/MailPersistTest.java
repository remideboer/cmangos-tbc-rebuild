package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Characterization before moving storeMail SQL into {@link MailPersist}. */
class MailPersistTest {
    @Test
    void storeMailWhenInMemoryShouldIndexInboxAndReturnById() {
        CharacterStore store = new CharacterStore(null);
        Mail m = new Mail();
        m.id = store.nextMailId();
        m.receiver = 42;
        m.sender = 1;
        m.subject = "hi";
        m.deliverTime = 0;
        m.expireTime = 100;
        store.storeMail(m);
        assertSame(m, store.mail(m.id));
        assertEquals(1, store.inbox(42, 1).size());
        assertEquals("hi", store.inbox(42, 1).get(0).subject);
    }

    /** TP-SL34-051: a mail that is on its way for a day survives a restart, with the stack that is in it. */
    @Test
    void mailShouldComeBackAfterARestart() throws Exception {
        DbPool pool = new DbPool("jdbc:h2:mem:mail_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "mail-test");
        try (Connection c = pool.get(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE mail (id INT PRIMARY KEY, messageType INT, stationery INT, mailTemplateId INT, "
                    + "sender INT, receiver INT, subject TEXT, itemTextId INT, has_items INT, expire_time BIGINT, "
                    + "deliver_time BIGINT, money INT, cod INT, checked INT)");
            st.execute("CREATE TABLE mail_items (mail_id INT, item_guid INT, item_template INT, receiver INT)");
            st.execute("CREATE TABLE item_instance (guid INT PRIMARY KEY, owner_guid INT, itemEntry INT, "
                    + "creatorGuid INT, giftCreatorGuid INT, count INT, duration INT, charges TEXT, flags INT, "
                    + "enchantments TEXT, randomPropertyId INT, durability INT, itemTextId INT)");
            CharacterSocialMail store = new CharacterSocialMail(pool);
            Mail m = new Mail();
            m.id = store.nextMailId();
            m.receiver = 42;
            m.messageType = Mail.MAIL_CREATURE;
            m.sender = 6;
            m.templateId = 103;
            m.money = 7;
            m.deliverTime = 500;
            m.expireTime = 900;
            Item stack = new Item(31, 11_422);
            stack.count = 5;
            m.items.add(stack);
            store.storeMail(m);

            Player p = new Player();
            p.guid = 42;
            CharacterSocialMail restarted = new CharacterSocialMail(pool);
            restarted.loadMailSql(c, p, () -> 99);
            restarted.loadMailSql(c, p, () -> 99);
            assertEquals(0, restarted.inbox(42, 499).size());
            assertEquals(1, restarted.inbox(42, 500).size());
            Mail back = restarted.inbox(42, 500).get(0);
            assertEquals(103, back.templateId);
            assertEquals(6, back.sender);
            assertEquals(7, back.money);
            assertEquals(5, back.items.get(0).count);
            assertEquals(31, back.items.get(0).guid);
            assertEquals(m.id + 1, restarted.nextMailId(), "a new mail does not overwrite an old one");

            back.items.clear();
            restarted.storeMail(back);
            CharacterSaveWriter.forPool(pool).flush();
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM item_instance")) {
                rs.next();
                assertEquals(0, rs.getInt(1), "the taken item is saved with its owner, not twice");
            }
            back.state = Mail.MAIL_STATE_DELETED;
            restarted.storeMail(back);
            CharacterSocialMail third = new CharacterSocialMail(pool);
            third.loadMailSql(c, p, () -> 99);
            assertEquals(0, third.inbox(42, 500).size());
        } finally {
            pool.close();
        }
    }
}
