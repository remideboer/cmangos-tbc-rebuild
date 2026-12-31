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
import org.tbc.world.persist.CharacterStore;
import org.tbc.world.persist.GameDb;
import org.tbc.world.session.AuctionHandler;
import org.tbc.world.session.MailHandler;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.List;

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
        try (DbPool chars = database()) {
            GameDb.character(chars, 40, 8, "Sleeper");
            GameDb.character(chars, 41, 8, "Gone");
            GameDb.run(chars, "DELETE FROM character_name WHERE character_id = 41",
                    "INSERT INTO archived_character VALUES (41, 'Gone', 5)");
            world = new World(null, null, null, chars);
            sender = enter(1, "Sender");
            sender.sendMail(world, 1, "Sleeper", "wake up", "text", 0);
            assertEquals(MailHandler.MAIL_OK, result(sender));
            assertEquals("wake up", world.characters.inbox(40, world.nowMs() / 1000).get(0).subject);
            sender.sendMail(world, 1, "Gone", "hello", "text", 0);
            assertEquals(MailHandler.MAIL_ERR_NOT_FOUND, result(sender));
        }
    }

    DbPool database() throws Exception {
        return GameDb.h2("parcel");
    }

    private void restart(DbPool chars) {
        world.characters.flushSaves();
        world = new World(null, null, null, chars);
    }

    private Player stored(DbPool chars, String name) throws Exception {
        restart(chars);
        Player p = world.characters.storedByName(name);
        return world.characters.load(p.accountId, p.guid, world.objectMgr);
    }

    /** TP-SL34-1256: a parcel that has to be paid for changes hands when it is paid, also after a restart. */
    @Test
    void cashOnDeliveryShouldSurviveARestartAtEveryStep() throws Exception {
        try (DbPool chars = database()) {
            world = new World(null, null, null, chars);
            sender = enter(1, "Sender");
            world.characters.create(2, "Receiver", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
            Item sword = give(sender);
            sword.enchant = 241;
            sender.sendMail(world, 1, "Receiver", "sword", "text", sword.guid, 0, 700);
            sender.session().logout(world, true);

            Player buyer = stored(chars, "Receiver");
            world.advanceMs(HOUR_MS);
            Mail parcel = world.characters.inbox(Guid.low(buyer.guid), world.nowMs() / 1000).get(0);
            assertEquals(700, parcel.cod);
            assertEquals("text", parcel.body);
            receiver = new WowClientDouble();
            receiver.connect(new Account(2, "ACCOUNT2", new byte[40], 0, 1, "Win", "x86"));
            receiver.login(world, buyer.guid);
            receiver.session().player().setMoney(PURSE);
            receiver.takeMailItem(world, 1, parcel.id, Guid.low(sword.guid));
            assertEquals(MailHandler.MAIL_OK, result(receiver));
            receiver.session().logout(world, true);

            Player owner = stored(chars, "Receiver");
            assertEquals(241, owner.items.get(Guid.low(sword.guid)).enchant);
            assertEquals(PURSE - 700, owner.money);
            Player paid = stored(chars, "Sender");
            assertFalse(paid.items.containsKey(Guid.low(sword.guid)));
            assertEquals(700, world.characters.inbox(Guid.low(paid.guid), world.nowMs() / 1000 + HOUR_MS).get(0).money);
        }
    }

    private static int count(DbPool chars, String sql) throws Exception {
        try (var c = chars.get(); var st = c.createStatement(); var rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static long later() {
        return System.currentTimeMillis() / 1000 + 2 * HOUR_MS / 1000;
    }

    private void assertReturned(Mail back, Item sword) {
        assertEquals(0, back.cod);
        assertEquals(Mail.MAIL_CHECK_MASK_RETURNED, back.checked);
        assertEquals("sword", back.subject);
        assertEquals("text", back.body);
        assertEquals(List.of(sword.guid), back.items.stream().map(it -> it.guid).toList());
        assertEquals(241, back.items.get(0).enchant);
    }

    private Item parcelOnItsWay(String to) {
        Item sword = give(sender);
        sword.enchant = 241;
        sender.sendMail(world, 1, to, "sword", "text", sword.guid, 0, 700);
        assertEquals(MailHandler.MAIL_OK, result(sender));
        return sword;
    }

    /** TP-SL34-1264, without a database. */
    @Test
    void parcelForADeletedReceiverShouldGoBackInMemory() {
        Player gone = world.characters.create(3, "Gone", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        Item sword = parcelOnItsWay("Gone");
        world.characters.delete(3, gone.guid);
        int me = Guid.low(sender.session().player().guid);
        assertTrue(world.characters.inbox(me, System.currentTimeMillis() / 1000).isEmpty(), "an hour on its way");
        assertReturned(world.characters.inbox(me, later()).get(0), sword);
        assertTrue(world.characters.inbox(Guid.low(gone.guid), later()).isEmpty());
    }

    /** TP-SL34-1264 and 1265. */
    @Test
    void parcelForADeletedReceiverShouldGoBackToTheSender() throws Exception {
        try (DbPool chars = database()) {
            world = new World(null, null, null, chars);
            sender = enter(1, "Sender");
            Player gone = world.characters.create(3, "Gone", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
            Item sword = parcelOnItsWay("Gone");
            assertEquals(CharacterStore.Deletion.DONE, world.characters.delete(3, gone.guid));
            int me = Guid.low(sender.session().player().guid);
            assertReturned(world.characters.inbox(me, later()).get(0), sword);
            sender.session().logout(world, true);

            Player owner = stored(chars, "Sender");
            Mail back = world.characters.inbox(me, later()).get(0);
            assertReturned(back, sword);
            assertEquals(1, world.characters.inbox(me, later()).size());
            sender = new WowClientDouble();
            sender.connect(new Account(1, "ACCOUNT1", new byte[40], 0, 1, "Win", "x86"));
            sender.login(world, owner.guid);
            int money = sender.session().player().money;
            world.advanceMs(2 * HOUR_MS);
            sender.takeMailItem(world, 1, back.id, Guid.low(sword.guid));
            assertEquals(MailHandler.MAIL_OK, result(sender));
            assertEquals(money, sender.session().player().money);
            sender.session().logout(world, true);
            assertEquals(241, stored(chars, "Sender").items.get(Guid.low(sword.guid)).enchant);
        }
    }

    /** TP-SL34-1266. */
    @Test
    void parcelShouldGoWhenBothSidesAreDeleted() throws Exception {
        try (DbPool chars = database()) {
            world = new World(null, null, null, chars);
            sender = enter(1, "Sender");
            Player gone = world.characters.create(3, "Gone", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
            Item sword = parcelOnItsWay("Gone");
            long me = sender.session().player().guid;
            sender.session().logout(world, true);
            world.characters.delete(1, me);
            assertEquals(1, count(chars, "SELECT COUNT(*) FROM item WHERE id = " + Guid.low(sword.guid)));
            world.characters.delete(3, gone.guid);
            world.characters.flushSaves();
            assertEquals(0, count(chars, "SELECT COUNT(*) FROM item WHERE id = " + Guid.low(sword.guid)));
            assertEquals(0, count(chars, "SELECT COUNT(*) FROM mail"));
        }
    }

    /** TP-SL34-1267. */
    @Test
    void parcelLeftBehindShouldStillGoBack() throws Exception {
        try (DbPool chars = database()) {
            world = new World(null, null, null, chars);
            sender = enter(1, "Sender");
            Player gone = world.characters.create(3, "Gone", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
            Player archived = world.characters.create(3, "Archived", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
            parcelOnItsWay("Gone");
            parcelOnItsWay("Archived");
            world.characters.flushSaves();
            GameDb.run(chars, "DELETE FROM owner WHERE id = " + Guid.low(gone.guid),
                    "INSERT INTO archived_character VALUES (" + Guid.low(archived.guid) + ", 'Archived', 5)");
            world.characters.deleteOldCharacters(System.currentTimeMillis());
            int me = Guid.low(sender.session().player().guid);
            assertEquals(2, world.characters.inbox(me, later()).size());
            world.characters.deleteOldCharacters(System.currentTimeMillis());
            assertEquals(2, world.characters.inbox(me, later()).size());
        }
    }
}
