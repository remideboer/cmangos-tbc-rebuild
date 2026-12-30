package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.DbPool;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.AuctionHandler;
import org.tbc.world.session.MailHandler;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-275 to 278: what the mailbox asks for a parcel, and when it hands it over. */
class ParcelTest {
    private static final int SWORD = Content.ITEM_WORN_SHORTSWORD;
    private static final int PURSE = 10_000;
    private static final int HOUR_MS = 3_600_000;

    private World world = World.inMemory();
    private WowClientDouble sender = enter(1, "Sender");
    private WowClientDouble receiver = enter(2, "Receiver");

    private WowClientDouble enter(int account, String name) {
        WowClientDouble c = new WowClientDouble();
        c.connect(new Account(account, "ACCOUNT" + account, new byte[40], 0, 1, "Win", "x86"));
        c.login(world, world.characters.create(account, name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        c.session().player().setMoney(PURSE);
        return c;
    }

    private Item give(WowClientDouble c) {
        Player p = c.session().player();
        Item it = new Item(world.nextItemGuid(), SWORD);
        it.slot = p.firstFreeBagSlot();
        p.items.put(Guid.low(it.guid), it);
        return it;
    }

    private static int result(WowClientDouble c) {
        return WowClientDouble.u32le(c.payloads.get(c.opcodes.lastIndexOf(Opcodes.SMSG_SEND_MAIL_RESULT)), 8);
    }

    private List<Mail> inbox(WowClientDouble c) {
        c.clear();
        c.getMailList(world, 1);
        List<Mail> inbox = world.characters.inbox(Guid.low(c.session().player().guid), world.nowMs() / 1000);
        assertEquals(inbox.size(), c.payload(Opcodes.SMSG_MAIL_LIST_RESULT)[0]);
        return inbox;
    }

    /** TP-SL34-275: cash on delivery is paid when the item is taken, and the sender finds the money in the post. */
    @Test
    void cashOnDeliveryShouldBePaid() {
        Item sword = give(sender);
        sender.sendMail(world, 1, "Receiver", "sword", "", sword.guid, 0, 700);
        world.advanceMs(HOUR_MS);
        Mail parcel = inbox(receiver).get(0);
        Player buyer = receiver.session().player();
        buyer.setMoney(699);
        receiver.takeMailItem(world, 1, parcel.id, Guid.low(sword.guid));
        assertEquals(MailHandler.MAIL_ERR_MONEY, result(receiver));
        assertFalse(buyer.items.containsKey(Guid.low(sword.guid)));

        buyer.setMoney(1000);
        receiver.takeMailItem(world, 1, parcel.id, Guid.low(sword.guid));
        assertEquals(MailHandler.MAIL_OK, result(receiver));
        assertTrue(buyer.items.containsKey(Guid.low(sword.guid)));
        assertEquals(300, buyer.money);
        Mail payment = inbox(sender).get(0);
        assertEquals(700, payment.money);
        assertEquals("sword", payment.subject);
        assertEquals(Mail.MAIL_CHECK_MASK_COD_PAYMENT, payment.checked);
        sender.takeMailMoney(world, 1, payment.id);
        assertEquals(PURSE - 30 + 700, sender.session().player().money);
    }

    /** TP-SL34-276: a letter costs 30 copper and so does an item; money and cash on delivery do not go together. */
    @Test
    void postageShouldBeThirtyCopper() {
        Player p = sender.session().player();
        sender.sendMail(world, 1, "Receiver", "hi", "text", 0);
        assertEquals(PURSE - 30, p.money);
        assertEquals("text", inbox(receiver).get(0).body);
        sender.sendMail(world, 1, "Receiver", "hi", "text", give(sender).guid, 100, 0);
        assertEquals(PURSE - 30 - 130, p.money);
        Item kept = give(sender);
        sender.sendMail(world, 1, "Receiver", "hi", "text", kept.guid, 100, 100);
        assertEquals(MailHandler.MAIL_ERR_INTERNAL, result(sender));
        world.objectMgr.item(SWORD).flags |= AuctionHandler.ITEM_FLAG_CONJURED;
        sender.sendMail(world, 1, "Receiver", "hi", "text", kept.guid);
        assertEquals(MailHandler.MAIL_ERR_EQUIP, result(sender), "conjured items stay with their maker");
        assertEquals(PURSE - 30 - 130, p.money);
        assertTrue(p.items.containsKey(Guid.low(kept.guid)));
    }

    /** TP-SL34-277: a parcel for another account is an hour on its way, one for your own is there at once. */
    @Test
    void parcelForAnotherAccountShouldTakeAnHour() {
        world.characters.create(1, "Bank", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        Item own = give(sender);
        sender.sendMail(world, 1, "Bank", "own", "", own.guid);
        Player bank = world.characters.storedByName("Bank");
        assertEquals(1, world.characters.inbox(Guid.low(bank.guid), world.nowMs() / 1000).size());

        Item sword = give(sender);
        receiver.clear();
        sender.sendMail(world, 1, "Receiver", "far", "", sword.guid);
        assertFalse(receiver.opcodes.contains(Opcodes.SMSG_RECEIVED_MAIL));
        assertTrue(inbox(receiver).isEmpty());
        world.advanceMs(HOUR_MS);
        assertEquals(1, inbox(receiver).size());
    }

    /** TP-SL34-278: a letter can go to someone who was not online since the server started. */
    @Test
    void letterShouldReachSomeoneWhoWasNotOnlineYet() throws Exception {
        try (DbPool chars = new DbPool("jdbc:h2:mem:parcel_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "parcel-test")) {
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE characters (guid INT PRIMARY KEY, account INT, name VARCHAR(12), race INT, "
                        + "class INT, gender INT, level INT, deleteDate BIGINT)");
                st.execute("INSERT INTO characters VALUES (40, 8, 'Sleeper', 2, 1, 0, 12, NULL), "
                        + "(41, 8, 'Gone', 2, 1, 0, 12, 5)");
            }
            world = new World(null, null, null, chars);
            sender = enter(1, "Sender");
            sender.sendMail(world, 1, "Sleeper", "wake up", "text", 0);
            assertEquals(MailHandler.MAIL_OK, result(sender));
            assertEquals("wake up", world.characters.inbox(40, world.nowMs() / 1000).get(0).subject);
            sender.sendMail(world, 1, "Gone", "hello", "text", 0);
            assertEquals(MailHandler.MAIL_ERR_NOT_FOUND, result(sender));
        }
    }
}
