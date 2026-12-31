package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionConfig;
import org.tbc.world.companion.CompanionPartyAddon;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.content.Auction;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.persist.GameDb;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL34-900 to 907, 911: what changes hands is saved with both sides at once, so that a restart never loses or doubles
 * it, and the world does not wait for the database. TP-COMP-032 for what is dropped on a companion.
 */
class SavedTogetherTest {
    private static final int SWORD = Content.ITEM_WORN_SHORTSWORD;
    private static final int CLOTH = 990_001;
    private static final int AUCTIONEER_CHILTON = 8670;
    private static final int HALF_DAY = 720;
    private static final int PURSE = 10_000;
    private static final int LOCK_WAIT_MS = 20_000;
    /** Far less than the lock lasts: whoever finishes in time did not wait for the database. */
    private static final Duration AT_ONCE = Duration.ofSeconds(5);

    private DbPool chars;
    private World world;

    @BeforeEach
    void open() throws Exception {
        CompanionConfig.reset();
        chars = new DbPool("jdbc:h2:mem:together_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=" + LOCK_WAIT_MS, "sa", "", "together-test");
        GameDb.create(chars);
        start();
    }

    @AfterEach
    void close() {
        CompanionConfig.reset();
        chars.close();
    }

    private void run(String... statements) throws SQLException {
        try (Connection c = chars.get(); Statement st = c.createStatement()) {
            for (String sql : statements) {
                st.execute(sql);
            }
        }
    }

    /** The server is killed: only what the database has comes back. */
    private void start() {
        if (world != null) {
            world.characters.flushSaves();
        }
        world = new World(null, null, null, chars);
    }

    private Player create(int account, String name) {
        Player p = world.characters.create(account, name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        p.setMoney(PURSE);
        world.characters.save(p);
        return p;
    }

    private WowClientDouble enter(int account, long guid) {
        WowClientDouble c = new WowClientDouble();
        c.connect(new Account(account, "ACCOUNT" + account, new byte[40], 0, 1, "Win", "x86"));
        c.login(world, guid);
        return c;
    }

    private Item give(Player p) {
        Item it = new Item(world.nextItemGuid(), SWORD);
        it.slot = p.firstFreeBagSlot();
        it.ownerGuid = Guid.low(p.guid);
        p.items.put(Guid.low(it.guid), it);
        world.characters.save(p);
        return it;
    }

    private Player load(int account, long guid) {
        return world.characters.load(account, guid, world.objectMgr);
    }

    private static boolean has(Player p, Item it) {
        return p.items.containsKey(Guid.low(it.guid));
    }

    private void addon(WowClientDouble c, String body) {
        WowBuffer packet = new WowBuffer(96);
        packet.putU32(0x07);
        packet.putU32(CompanionPartyAddon.LANG_ADDON);
        packet.putCString(c.session().player().name);
        packet.putCString(CompanionPartyAddon.PREFIX + "\t" + body);
        c.session().handle(world, Opcodes.CMSG_MESSAGECHAT, packet.array());
    }

    /** The owner hands a sword and a hundred copper to the companion. */
    private Item tradeWithCompanion(WowClientDouble owner, String companion) {
        Player p = owner.session().player();
        Item sword = give(p);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, p, companion));
        addon(owner, "enable");
        assertEquals(CompanionService.OK_TRADE, world.companions.openTrade(world, p));
        addon(owner, "GiveItem;0;" + sword.slot + ";0");
        addon(owner, "GiveGold;100");
        addon(owner, "TradeAccept");
        assertFalse(has(p, sword));
        return sword;
    }

    /** TP-SL34-900: the server is killed right after a trade with a companion. */
    @Test
    void companionTradeWhenServerIsKilledShouldNotLoseOrDoubleAnything() {
        long ownerGuid = create(1, "Owner").guid;
        long altGuid = create(1, "Alt").guid;
        Item sword = tradeWithCompanion(enter(1, ownerGuid), "Alt");

        start();

        Player owner = load(1, ownerGuid);
        Player alt = load(1, altGuid);
        assertTrue(has(alt, sword), "the companion has the sword");
        assertFalse(has(owner, sword), "the owner no longer has it");
        assertEquals(PURSE + 100, alt.money);
        assertEquals(PURSE - 100, owner.money);
    }

    /** TP-SL34-901: the same trade, then logging out in the normal way and a restart. */
    @Test
    void companionTradeWhenOwnerLogsOutShouldSurviveARestart() {
        long ownerGuid = create(1, "Owner").guid;
        long altGuid = create(1, "Alt").guid;
        WowClientDouble c = enter(1, ownerGuid);
        Item sword = tradeWithCompanion(c, "Alt");
        c.session().logout(world, true);

        start();

        assertTrue(has(load(1, altGuid), sword));
        assertFalse(has(load(1, ownerGuid), sword));
    }

    /** Cloth, twenty to a stack, in the first free place. */
    private Item cloth(Player p, int count) {
        ItemTemplate t = new ItemTemplate();
        t.entry = CLOTH;
        t.stackable = 20;
        world.objectMgr.items.put(CLOTH, t);
        Item it = new Item(world.nextItemGuid(), CLOTH);
        it.slot = p.firstFreeBagSlot();
        it.ownerGuid = Guid.low(p.guid);
        it.count = count;
        p.items.put(Guid.low(it.guid), it);
        world.characters.save(p);
        return it;
    }

    private static int clothOf(Player p) {
        return p.items.values().stream().filter(it -> it.entry == CLOTH).mapToInt(it -> it.count).sum();
    }

    private Player summonAlt(WowClientDouble c) {
        Player owner = c.session().player();
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        addon(c, "enable");
        return CompanionService.companionAt(owner, 0).snapshot();
    }

    /** TP-COMP-032: the server is killed right after a soulbound sword was dropped on a companion. */
    @Test
    void giftWhenServerIsKilledShouldBeWithTheCompanionOnly() {
        long ownerGuid = create(1, "Owner").guid;
        long altGuid = create(1, "Alt").guid;
        WowClientDouble c = enter(1, ownerGuid);
        Item sword = give(c.session().player());
        sword.soulbound = true;
        summonAlt(c);
        addon(c, "Give;1;0;" + sword.slot + ";0");

        start();

        Player alt = load(1, altGuid);
        assertTrue(has(alt, sword));
        assertTrue(alt.items.get(Guid.low(sword.guid)).soulbound);
        assertFalse(has(load(1, ownerGuid), sword));
    }

    /** TP-COMP-032: stacks that melt together or are split keep their number, also when the owner logs out at once. */
    @Test
    void giftOfStacksWhenOwnerLogsOutShouldKeepTheNumber() {
        long ownerGuid = create(1, "Owner").guid;
        long altGuid = create(1, "Alt").guid;
        WowClientDouble c = enter(1, ownerGuid);
        Player owner = c.session().player();
        Item whole = cloth(owner, 12);
        Item split = cloth(owner, 10);
        cloth(summonAlt(c), 15);
        addon(c, "Give;1;0;" + whole.slot + ";0");
        addon(c, "Give;1;0;" + split.slot + ";4");
        c.session().logout(world, true);

        start();

        assertEquals(15 + 12 + 4, clothOf(load(1, altGuid)));
        assertEquals(6, clothOf(load(1, ownerGuid)));
    }

    /** TP-COMP-032: a gift comes back in a trade; the item is in one place after each restart. */
    @Test
    void giftWhenHandedBackShouldBeWithTheOwnerOnly() {
        long ownerGuid = create(1, "Owner").guid;
        long altGuid = create(1, "Alt").guid;
        WowClientDouble c = enter(1, ownerGuid);
        Player owner = c.session().player();
        Item sword = give(owner);
        Player alt = summonAlt(c);
        addon(c, "Give;1;0;" + sword.slot + ";0");
        assertTrue(has(alt, sword));
        assertEquals(CompanionService.OK_TRADE, world.companions.openTrade(world, owner));
        alt.trade.slots[0] = sword;
        addon(c, "TradeAccept");

        start();

        assertTrue(has(load(1, ownerGuid), sword));
        assertFalse(has(load(1, altGuid), sword));
    }

    /** TP-SL34-902: logging out is over at once, also while the database is busy; the save still lands. */
    @Test
    void logoutWhenDatabaseIsBusyShouldNotHoldUpTheWorld() throws Exception {
        long guid = create(1, "Leaver").guid;
        WowClientDouble c = enter(1, guid);
        world.characters.flushSaves();
        c.session().player().setMoney(4321);
        try (Connection busy = chars.get(); Statement st = busy.createStatement()) {
            busy.setAutoCommit(false);
            st.execute("UPDATE player_character SET xp = xp");
            assertTimeoutPreemptively(AT_ONCE, () -> c.session().logout(world, true));
            assertTrue(c.opcodes.contains(Opcodes.SMSG_LOGOUT_COMPLETE));
            busy.rollback();
        }

        start();

        assertEquals(4321, load(1, guid).money);
        try (Connection db = chars.get(); Statement st = db.createStatement();
             var rs = st.executeQuery("SELECT online FROM player_character WHERE id = " + Guid.low(guid))) {
            assertTrue(rs.next());
            assertEquals(0, rs.getInt(1), "offline is written after the save, not before it");
        }
    }

    /** TP-SL34-903: posting a parcel does not wait for the database either, and arrives after a restart. */
    @Test
    void parcelWhenDatabaseIsBusyShouldNotHoldUpTheWorld() throws Exception {
        Player sender = create(1, "Sender");
        long receiver = create(1, "Bank").guid;
        WowClientDouble c = enter(1, sender.guid);
        Item sword = give(c.session().player());
        world.characters.flushSaves();
        try (Connection busy = chars.get(); Statement st = busy.createStatement()) {
            busy.setAutoCommit(false);
            st.execute("UPDATE player_character SET xp = xp");
            st.execute("INSERT INTO mail VALUES (1, -2, 'character', '', '', 0, 41, 0, 0, 0)"); // the number it gets
            assertTimeoutPreemptively(AT_ONCE, () -> c.sendMail(world, 1, "Bank", "sword", "", sword.guid));
            busy.rollback();
        }

        start();

        assertFalse(has(load(1, sender.guid), sword));
        load(1, receiver);
        Mail parcel = world.characters.inbox(Guid.low(receiver), world.nowMs() / 1000).get(0);
        assertEquals(sword.guid, parcel.items.get(0).guid);
    }

    /** TP-SL34-904: a parcel that cannot be written leaves the sword with the sender, instead of nowhere. */
    @Test
    void parcelWhenPostCannotBeWrittenShouldStayWithTheSender() throws Exception {
        long guid = create(1, "Sender").guid;
        create(1, "Bank");
        WowClientDouble c = enter(1, guid);
        Item sword = give(c.session().player());
        world.characters.flushSaves();
        run("ALTER TABLE mail_item RENAME TO mail_item_away");
        c.sendMail(world, 1, "Bank", "sword", "", sword.guid);
        world.characters.flushSaves();
        run("ALTER TABLE mail_item_away RENAME TO mail_item");

        start();

        Player sender = load(1, guid);
        assertTrue(has(sender, sword));
        assertEquals(PURSE, sender.money, "nor is the postage gone");
    }

    /** TP-SL34-905: an item that was sent, taken out and sent on is in one place after a restart: the last one. */
    @Test
    void itemWhenPassedOnShouldBeInOnePlaceAfterARestart() {
        long first = create(1, "First").guid;
        long second = create(1, "Second").guid;
        WowClientDouble a = enter(1, first);
        Item sword = give(a.session().player());
        a.sendMail(world, 1, "Second", "yours", "", sword.guid);
        a.session().logout(world, true);
        WowClientDouble b = enter(1, second);
        Mail parcel = world.characters.inbox(Guid.low(second), world.nowMs() / 1000).get(0);
        b.takeMailItem(world, 1, parcel.id, Guid.low(sword.guid));
        assertTrue(has(b.session().player(), sword));

        start();

        assertFalse(has(load(1, first), sword));
        assertTrue(has(load(1, second), sword));
        assertTrue(world.characters.inbox(Guid.low(second), world.nowMs() / 1000).stream()
                .allMatch(m -> m.items.isEmpty()));
    }

    /** TP-SL34-906: the server is killed right after a sword was put up for auction, while the database was busy. */
    @Test
    void auctionWhenServerIsKilledShouldHaveTheSwordAndTheSellerNot() throws Exception {
        long guid = create(1, "Seller").guid;
        WowClientDouble c = enter(1, guid);
        Player seller = c.session().player();
        Item sword = give(seller);
        world.characters.flushSaves();
        Creature chilton = world.objectMgr.spawnCreature(AUCTIONEER_CHILTON, 0, seller.x, seller.y, seller.z, 0f,
                world.scripts);
        world.map(0, 0).add(chilton);
        try (Connection busy = chars.get(); Statement st = busy.createStatement()) {
            busy.setAutoCommit(false);
            st.execute("UPDATE item SET stack = stack");
            assertTimeoutPreemptively(AT_ONCE, () -> c.auctionSell(world, chilton.guid, sword.guid, 100, 500, HALF_DAY));
            assertFalse(has(seller, sword));
            busy.rollback();
        }

        start();

        List<Auction> listed = world.objectMgr.auctions.stream().filter(a -> a.itemGuid() == sword.guid).toList();
        assertEquals(1, listed.size());
        assertEquals(guid, listed.get(0).owner());
        assertFalse(has(load(1, guid), sword));
    }

    /** TP-SL34-907: a trade between two players, one of whom is saved later on: still one sword. */
    @Test
    void playerTradeWhenServerIsKilledShouldNotLoseOrDoubleAnything() {
        long from = create(1, "Giver").guid;
        long to = create(2, "Taker").guid;
        WowClientDouble a = enter(1, from);
        WowClientDouble b = enter(2, to);
        Player giver = a.session().player();
        Item sword = give(giver);
        giver.trade = new Player.TradeData();
        giver.trade.partner = b.session().player();
        b.session().player().trade = new Player.TradeData();
        b.session().player().trade.partner = giver;
        giver.trade.slots[0] = sword;
        a.session().handle(world, Opcodes.CMSG_ACCEPT_TRADE, new byte[4]);
        b.session().handle(world, Opcodes.CMSG_ACCEPT_TRADE, new byte[4]);
        assertTrue(has(b.session().player(), sword));

        start();

        assertTrue(has(load(2, to), sword));
        assertFalse(has(load(1, from), sword));
    }

    /** TP-SL34-911: the server is killed; what a player and a companion got more than 90 seconds ago is still there. */
    @Test
    void progressWhenServerIsKilledShouldBeAtMostAMinuteOld() {
        long ownerGuid = create(1, "Owner").guid;
        long altGuid = create(1, "Alt").guid;
        WowClientDouble c = enter(1, ownerGuid);
        Player owner = c.session().player();
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Player alt = CompanionService.companionAt(owner, 0).snapshot();
        owner.setMoney(5555);
        owner.spells.add(1234);
        alt.setMoney(6666);
        c.session().tick(world, 90_000); // the first save comes after half a minute to a minute and a half
        owner.setMoney(7777);
        c.session().tick(world, 60_000);

        start();

        assertEquals(7777, load(1, ownerGuid).money);
        assertTrue(load(1, ownerGuid).spells.contains(1234));
        assertEquals(6666, load(1, altGuid).money);
    }
}
