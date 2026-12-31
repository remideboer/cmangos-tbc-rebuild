package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Codes;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.persist.GameDb;
import org.tbc.world.session.AuctionHandler;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-268 to 274: what a seller, a buyer and a bidder see of an auction, from listing to mailbox. */
class AuctionHouseTest {
    private static final int SWORD = Content.ITEM_WORN_SHORTSWORD;
    private static final int PURSE = 100_000;
    private static final int HALF_DAY = 720;
    private static final int HOUR_MS = 3_600_000;
    private static final int GOBLINS = 120;
    private static final int ANY = -1;

    private World world = World.inMemory();
    private Creature chilton;
    private Client seller;
    private Client buyer;
    private Client rival;

    /** One account at the auctioneer. */
    private final class Client {
        final WowClientDouble wire = new WowClientDouble();
        final Player p;

        Client(int account, String name) {
            wire.connect(new Account(account, "ACCOUNT" + account, new byte[40], 0, 1, "Win", "x86"));
            Player made = world.characters.create(account, name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
            wire.login(world, made != null ? made.guid : world.characters.storedByName(name).guid);
            p = wire.session().player();
            p.relocate(chilton.x, chilton.y, chilton.z, chilton.o);
            p.setMoney(PURSE);
            wire.clear();
        }

        Item give(int entry, int count) {
            Item it = new Item(world.nextItemGuid(), entry);
            it.count = count;
            it.slot = p.firstFreeBagSlot();
            p.items.put(Guid.low(it.guid), it);
            return it;
        }

        int sell(Item it, int bid, int buyout) {
            wire.auctionSell(world, chilton.guid, it.guid, bid, buyout, HALF_DAY);
            byte[] answer = last(Opcodes.SMSG_AUCTION_COMMAND_RESULT);
            assertEquals(AuctionHandler.AUCTION_OK, WowClientDouble.u32le(answer, 8));
            return WowClientDouble.u32le(answer, 0);
        }

        void bid(int auction, int price) {
            wire.auctionBid(world, chilton.guid, auction, price);
            assertEquals(AuctionHandler.AUCTION_OK,
                    WowClientDouble.u32le(last(Opcodes.SMSG_AUCTION_COMMAND_RESULT), 8));
        }

        byte[] last(int opcode) {
            int at = wire.opcodes.lastIndexOf(opcode);
            return at < 0 ? null : wire.payloads.get(at);
        }

        List<Letter> mailbox() {
            wire.getMailList(world, 0);
            return letters(new WowBuffer(last(Opcodes.SMSG_MAIL_LIST_RESULT)));
        }

        Letter letter(int answer) {
            return mailbox().stream().filter(m -> m.subject.endsWith(":" + answer)).findFirst().orElse(null);
        }

        String read(Letter letter) {
            WowBuffer ask = new WowBuffer(12);
            ask.putU32(letter.textId);
            ask.putU32(letter.id);
            ask.putU32(0);
            wire.handle(world, Opcodes.CMSG_ITEM_TEXT_QUERY, ask.array());
            WowBuffer text = new WowBuffer(last(Opcodes.SMSG_ITEM_TEXT_QUERY_RESPONSE));
            assertEquals(letter.textId, text.getU32());
            return text.getCString();
        }

        /** Entries on the first page of a search, in the order of the packet. */
        Found search(Form form) {
            wire.handle(world, Opcodes.CMSG_AUCTION_LIST_ITEMS, form.bytes(chilton.guid));
            byte[] answer = last(Opcodes.SMSG_AUCTION_LIST_RESULT);
            return answer == null ? null : found(answer);
        }

        Found list(int opcode, int answer) {
            WowBuffer ask = new WowBuffer(16);
            ask.putU64(chilton.guid);
            ask.putU32(0);
            if (opcode == Opcodes.CMSG_AUCTION_LIST_BIDDER_ITEMS) {
                ask.putU32(0);
            }
            wire.handle(world, opcode, ask.array());
            return found(last(answer));
        }
    }

    private record Letter(int id, int house, int textId, int money, String subject, List<Integer> items) {}

    private record Row(int id, int entry, int count, long owner, int minimum, int msLeft, long bidder, int bid) {}

    private record Found(List<Row> rows, int total) {
        List<Integer> entries() {
            return rows.stream().map(Row::entry).toList();
        }
    }

    /** The fields of the search window. */
    private static final class Form {
        int from;
        String name = "";
        int minLevel;
        int maxLevel;
        int slot = ANY;
        int itemClass = ANY;
        int subClass = ANY;
        int quality = ANY;
        int usable;
        int[] columns = {};

        byte[] bytes(long auctioneer) {
            WowBuffer b = new WowBuffer(64);
            b.putU64(auctioneer);
            b.putU32(from);
            b.putCString(name);
            b.putU8(minLevel);
            b.putU8(maxLevel);
            b.putU32(slot);
            b.putU32(itemClass);
            b.putU32(subClass);
            b.putU32(quality);
            b.putU8(usable);
            b.putU8(0);
            b.putU8(columns.length / 2);
            for (int c : columns) {
                b.putU8(c);
            }
            return b.array();
        }
    }

    @BeforeEach
    void enter() {
        open(world);
        world.objectMgr.auctions.remove(world.objectMgr.auctions.iterator().next());
    }

    private void open(World w) {
        world = w;
        chilton = w.map(0, 0).creatures.values().stream().filter(c -> c.entry == Content.NPC_AUCTIONEER_CHILTON)
                .findFirst().orElseThrow();
        seller = new Client(1, "Seller");
        buyer = new Client(2, "Buyer");
        rival = new Client(3, "Rival");
    }

    private void pass(int ms) {
        world.advanceMs(ms);
        for (int i = 0; i < 61; i++) {
            world.tick(1000);
        }
    }

    /** TP-SL34-268: a buyout puts the item in the mailbox at once, and the money an hour later in that of the seller. */
    @Test
    void buyoutShouldMailTheItemAndLaterTheMoney() {
        Item sword = seller.give(SWORD, 1);
        int id = seller.sell(sword, 1000, 5000);
        int deposit = PURSE - seller.p.money;
        assertFalse(seller.p.items.containsKey(Guid.low(sword.guid)));

        buyer.bid(id, 6000);
        assertEquals(PURSE - 5000, buyer.p.money, "never more than the buyout");
        WowBuffer won = new WowBuffer(buyer.last(Opcodes.SMSG_AUCTION_BIDDER_NOTIFICATION));
        assertEquals(1, won.getU32());
        assertEquals(id, won.getU32());
        assertEquals(buyer.p.guid, won.getU64());
        assertEquals(0, won.getU32(), "no amount: the client says that you won");
        Letter prize = buyer.letter(1);
        assertEquals(SWORD + ":0:1", prize.subject);
        assertEquals(1, prize.house);
        assertEquals(List.of(SWORD), prize.items);
        assertEquals(String.format("%16x:5000:5000", Guid.low(seller.p.guid)), buyer.read(prize));
        buyer.wire.takeMailItem(world, 0, prize.id, Guid.low(sword.guid));
        assertTrue(buyer.p.items.containsKey(Guid.low(sword.guid)));

        WowBuffer sold = new WowBuffer(seller.last(Opcodes.SMSG_AUCTION_OWNER_NOTIFICATION));
        assertEquals(id, sold.getU32());
        assertEquals(5000, sold.getU32());
        sold.getU32();
        assertEquals(0, sold.getU64(), "no bidder: the client says that it sold");
        Letter pending = seller.letter(6);
        String invoice = String.format("%16x:5000:5000:%d:250", Guid.low(buyer.p.guid), deposit);
        assertTrue(seller.read(pending).startsWith(invoice + ":0:"), seller.read(pending));
        assertNull(seller.letter(2), "the money is an hour on its way");
        pass(HOUR_MS);
        Letter paid = seller.letter(2);
        assertEquals(5000 + deposit - 250, paid.money);
        assertEquals(invoice, seller.read(paid));
        assertEquals(0, seller.search(new Form()).total);
    }

    /** TP-SL34-269: who is outbid gets the money back; raising your own bid costs only the difference. */
    @Test
    void outbidShouldReturnTheMoney() {
        int id = seller.sell(seller.give(SWORD, 1), 1000, 0);
        buyer.bid(id, 1000);
        buyer.bid(id, 2000);
        assertEquals(PURSE - 2000, buyer.p.money);
        WowBuffer owner = new WowBuffer(seller.last(Opcodes.SMSG_AUCTION_OWNER_NOTIFICATION));
        assertEquals(id, owner.getU32());
        assertEquals(2000, owner.getU32());
        assertEquals(100, owner.getU32());
        assertEquals(buyer.p.guid, owner.getU64());

        rival.bid(id, 2100);
        WowBuffer lost = new WowBuffer(buyer.last(Opcodes.SMSG_AUCTION_BIDDER_NOTIFICATION));
        lost.getU32();
        assertEquals(id, lost.getU32());
        assertEquals(buyer.p.guid, lost.getU64());
        assertEquals(2000, lost.getU32());
        Letter back = buyer.letter(0);
        assertEquals(2000, back.money);
        buyer.wire.takeMailMoney(world, 0, back.id);
        assertEquals(PURSE, buyer.p.money);
        Row row = rival.list(Opcodes.CMSG_AUCTION_LIST_BIDDER_ITEMS, Opcodes.SMSG_AUCTION_BIDDER_LIST_RESULT).rows
                .get(0);
        assertEquals(2100, row.bid);
        assertEquals(rival.p.guid, row.bidder);
        assertEquals(105, row.minimum);
    }

    /** TP-SL34-270: when the time is up the highest bidder wins, and an item without a bid goes home. */
    @Test
    void timeUpShouldEndTheAuction() {
        Item wanted = seller.give(SWORD, 1);
        Item ignored = seller.give(SWORD, 1);
        int id = seller.sell(wanted, 1000, 5000);
        int other = seller.sell(ignored, 1000, 5000);
        buyer.bid(id, 1000);
        pass(HALF_DAY * 60_000 - 120_000);
        List<Row> late = seller.list(Opcodes.CMSG_AUCTION_LIST_OWNER_ITEMS, Opcodes.SMSG_AUCTION_OWNER_LIST_RESULT)
                .rows;
        assertEquals(2, late.size());
        assertTrue(late.get(0).msLeft <= 120_000, "the clock of the listing runs: " + late.get(0).msLeft);
        pass(120_000);

        assertEquals(List.of(SWORD), buyer.letter(1).items);
        Letter home = seller.letter(3);
        assertEquals(List.of(SWORD), home.items);
        assertEquals(0, home.money);
        WowBuffer expired = new WowBuffer(seller.last(Opcodes.SMSG_AUCTION_OWNER_NOTIFICATION));
        assertEquals(other, expired.getU32());
        assertEquals(0, expired.getU32(), "no amount: the client says that it expired");
        assertEquals(0, seller.list(Opcodes.CMSG_AUCTION_LIST_OWNER_ITEMS, Opcodes.SMSG_AUCTION_OWNER_LIST_RESULT)
                .total);
    }

    /** TP-SL34-271: an item that goes to an auction or into the post leaves the bag on the screen too. */
    @Test
    void itemShouldLeaveTheBagOnTheScreen() {
        Item sword = seller.give(SWORD, 1);
        seller.sell(sword, 1000, 0);
        assertArrayEquals(guid(sword), seller.last(Opcodes.SMSG_DESTROY_OBJECT));
        Item second = seller.give(SWORD, 1);
        seller.wire.clear();
        seller.wire.sendMail(world, 0, "Buyer", "hello", "A sword for you.", second.guid);
        assertArrayEquals(guid(second), seller.last(Opcodes.SMSG_DESTROY_OBJECT));
        world.advanceMs(HOUR_MS);
        Letter letter = buyer.mailbox().get(0);
        assertEquals("A sword for you.", buyer.read(letter), "the text of a letter can be read");
    }

    /** TP-SL34-272: Stormwind and Booty Bay have their own listings, and the goblins charge more. */
    @Test
    void goblinsShouldKeepTheirOwnListings() {
        Item sword = seller.give(SWORD, 1);
        world.objectMgr.item(SWORD).sellPrice = 1000;
        int city = seller.sell(sword, 1000, 0);
        assertEquals(PURSE - 150, seller.p.money);
        chilton.templateFaction = GOBLINS;
        assertEquals(0, buyer.search(new Form()).total);
        buyer.wire.auctionBid(world, chilton.guid, city, 1000);
        assertEquals(PURSE, buyer.p.money);

        seller.p.setMoney(PURSE);
        int id = seller.sell(seller.give(SWORD, 1), 1000, 2000);
        assertEquals(PURSE - 750, seller.p.money);
        buyer.bid(id, 2000);
        pass(HOUR_MS);
        assertEquals(2000 + 750 - 300, seller.letter(2).money);
        assertEquals(7, seller.letter(2).house);
    }

    /** TP-SL34-273: the search window filters, sorts and turns pages. */
    @Test
    void searchShouldFilterSortAndPage() {
        ItemTemplate cloth = item(60_001, "Azure Robe", 4, 1, 20, 3, 30);
        ItemTemplate plate = item(60_002, "Iron Breastplate", 4, 4, 5, 2, 50);
        ItemTemplate axe = item(60_003, "Battle Axe", 2, 0, 13, 1, 10);
        int robe = seller.sell(seller.give(cloth.entry, 1), 300, 900);
        seller.sell(seller.give(plate.entry, 1), 200, 0);
        seller.sell(seller.give(axe.entry, 1), 100, 500);
        buyer.p.level = 40;
        buyer.p.addArmorProficiency(1 << 1 | 1 << 4);
        buyer.p.addWeaponProficiency(1);

        assertEquals(List.of(plate.entry), search(f -> f.name = "BREAST"));
        assertEquals(List.of(cloth.entry, plate.entry), search(f -> f.itemClass = 4));
        assertEquals(List.of(cloth.entry, plate.entry), search(f -> f.slot = 5), "a robe is a chest piece");
        assertEquals(List.of(cloth.entry), search(f -> f.quality = 3));
        assertEquals(List.of(cloth.entry), search(f -> {
            f.minLevel = 20;
            f.maxLevel = 40;
        }));
        assertEquals(List.of(cloth.entry, axe.entry), search(f -> f.usable = 1), "not the plate of level 50");
        assertEquals(List.of(axe.entry, cloth.entry, plate.entry), search(f -> f.columns = new int[] {0, 0}));
        assertEquals(List.of(cloth.entry, plate.entry, axe.entry), search(f -> f.columns = new int[] {8, 1}));
        assertEquals(List.of(plate.entry, axe.entry, cloth.entry), search(f -> f.columns = new int[] {10, 0}));

        IntStream.range(0, 52).forEach(i -> seller.sell(seller.give(axe.entry, i + 1), 100, 0));
        Form next = new Form();
        next.name = "axe";
        Found first = buyer.search(next);
        assertEquals(50, first.rows.size());
        assertEquals(53, first.total);
        next.from = 50;
        Found second = buyer.search(next);
        assertEquals(List.of(50, 51, 52), second.rows.stream().map(Row::count).toList());
        assertTrue(robe > 0);
    }

    /** TP-SL34-274: a listing, its item and its bid are still there after a restart, and the auction goes on. */
    @Test
    void listingShouldSurviveARestart() throws Exception {
        try (DbPool chars = database()) {
            open(new World(null, null, null, chars));
            world.objectMgr.auctions.remove(world.objectMgr.auctions.iterator().next());
            Item stack = seller.give(SWORD, 3);
            stack.randomProperty = 5;
            stack.enchant = 241;
            stack.charges[0] = 3;
            int id = seller.sell(stack, 1000, 5000);
            buyer.bid(id, 1500);
            long oldSeller = seller.p.guid;
            world.characters.flushSaves();

            open(new World(null, null, null, chars));
            Row row = buyer.search(named("worn")).rows.stream().filter(r -> r.id == id).findFirst().orElseThrow();
            assertEquals(3, row.count);
            assertEquals(oldSeller, row.owner);
            assertEquals(1500, row.bid);
            assertTrue(row.msLeft > HALF_DAY * 60_000 - 120_000 && row.msLeft <= HALF_DAY * 60_000);
            assertTrue(rival.sell(rival.give(SWORD, 1), 10, 0) > id, "a new listing gets a new number");
            seller.wire.auctionBid(world, chilton.guid, id, 5000);
            assertEquals(PURSE, seller.p.money, "still an auction of this account");
            rival.bid(id, 5000);
            Letter prize = rival.letter(1);
            assertEquals(SWORD + ":5:1", prize.subject);
            Item won = world.characters.mail(prize.id).items.get(0);
            assertEquals(stack.guid, won.guid);
            assertEquals(241, won.enchant);
            assertEquals(3, won.charges[0]);
            world.characters.flushSaves();
            assertEquals(1, count(chars, "auction"), "only the listing of the rival");
            assertEquals(List.of(1500, 0, 5000 + 3 - 250, 0), money(chars), "outbid, pending, paid and won");
            assertEquals(3, count(chars, "mail WHERE body <> ''"), "the invoices");
        }
    }

    DbPool database() throws Exception {
        return GameDb.h2("auction");
    }

    private void delete(Client gone) throws Exception {
        world.characters.flushSaves();
        gone.wire.session().logout(world, true);
        WowBuffer packet = new WowBuffer(8);
        packet.putU64(gone.p.guid);
        gone.wire.session().handle(world, Opcodes.CMSG_CHAR_DELETE, packet.array());
        assertEquals(Codes.CHAR_DELETE_SUCCESS, gone.last(Opcodes.SMSG_CHAR_DELETE)[0] & 0xFF);
        world.characters.flushSaves();
    }

    /** TP-SL34-1253: whoever buys from a deleted seller gets the item; the money is for nobody. */
    @Test
    void whatADeletedSellerListedCanStillBeBought() throws Exception {
        try (DbPool chars = database()) {
            open(new World(null, null, null, chars));
            Item stack = seller.give(SWORD, 2);
            int id = seller.sell(stack, 1000, 5000);
            delete(seller);

            open(new World(null, null, null, chars));
            buyer.bid(id, 5000);
            assertEquals(PURSE - 5000, buyer.p.money);
            world.characters.flushSaves();

            open(new World(null, null, null, chars));
            Item won = world.characters.mail(buyer.letter(1).id).items.get(0);
            assertEquals(stack.guid, won.guid);
            assertEquals(2, won.count);
            assertEquals(0, count(chars, "auction WHERE id = " + id));
            assertEquals(1, count(chars, "mail"), "nothing for the seller");
        }
    }

    /** TP-SL34-1254: the bid of a deleted character still has to be beaten, and nobody gets it back. */
    @Test
    void theBidOfADeletedCharacterCanBeBeaten() throws Exception {
        try (DbPool chars = database()) {
            open(new World(null, null, null, chars));
            Item sword = seller.give(SWORD, 1);
            int id = seller.sell(sword, 1000, 5000);
            buyer.bid(id, 1500);
            delete(buyer);

            open(new World(null, null, null, chars));
            Row row = buyer.search(named("worn")).rows.stream().filter(r -> r.id == id).findFirst().orElseThrow();
            assertEquals(1500, row.bid);
            assertEquals(0, row.bidder);
            rival.bid(id, 5000);
            assertEquals(List.of(SWORD), rival.letter(1).items);
            world.characters.flushSaves();
            assertEquals(0, count(chars, "mail WHERE money = 1500"));
        }
    }

    private static Form named(String name) {
        Form f = new Form();
        f.name = name;
        return f;
    }

    private List<Integer> search(java.util.function.Consumer<Form> fill) {
        Form f = new Form();
        fill.accept(f);
        return buyer.search(f).entries();
    }

    private ItemTemplate item(int entry, String name, int itemClass, int subClass, int slot, int quality, int level) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.name = name;
        t.itemClass = itemClass;
        t.subClass = subClass;
        t.inventoryType = slot;
        t.quality = quality;
        t.requiredLevel = level;
        world.objectMgr.items.put(entry, t);
        return t;
    }

    private static byte[] guid(Item it) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(UpdateBuilder.itemGuid(it));
        return b.array();
    }

    private static Found found(byte[] packet) {
        WowBuffer in = new WowBuffer(packet);
        List<Row> rows = new ArrayList<>();
        int n = in.getU32();
        for (int i = 0; i < n; i++) {
            int id = in.getU32();
            int entry = in.getU32();
            IntStream.range(0, 20).forEach(x -> in.getU32());
            int count = in.getU32();
            in.getU32();
            in.getU32();
            long owner = in.getU64();
            in.getU32();
            int minimum = in.getU32();
            in.getU32();
            int left = in.getU32();
            rows.add(new Row(id, entry, count, owner, minimum, left, in.getU64(), in.getU32()));
        }
        return new Found(rows, in.getU32());
    }

    private static List<Letter> letters(WowBuffer in) {
        List<Letter> out = new ArrayList<>();
        int n = in.getU8();
        for (int i = 0; i < n; i++) {
            in.getU16();
            int id = in.getU32();
            int type = in.getU8();
            int sender = type == 0 ? (int) in.getU64() : in.getU32();
            in.getU32();
            int text = in.getU32();
            in.getU32();
            in.getU32();
            int money = in.getU32();
            in.getU32();
            in.getFloat();
            in.getU32();
            String subject = in.getCString();
            List<Integer> items = new ArrayList<>();
            int count = in.getU8();
            for (int k = 0; k < count; k++) {
                in.getU8();
                in.getU32();
                items.add(in.getU32());
                IntStream.range(0, 20).forEach(x -> in.getU32());
                in.getU8();
                IntStream.range(0, 3).forEach(x -> in.getU32());
            }
            out.add(new Letter(id, sender, text, money, subject, items));
        }
        return out;
    }

    private static int count(DbPool chars, String table) throws Exception {
        try (Connection c = chars.get(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static List<Integer> money(DbPool chars) throws Exception {
        List<Integer> out = new ArrayList<>();
        try (Connection c = chars.get(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT money FROM mail ORDER BY id")) {
            while (rs.next()) {
                out.add(rs.getInt(1));
            }
        }
        return out;
    }
}
