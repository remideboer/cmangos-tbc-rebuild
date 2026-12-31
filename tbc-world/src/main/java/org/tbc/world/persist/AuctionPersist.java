package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.content.Auction;
import org.tbc.world.content.AuctionRegistry;
import org.tbc.world.content.ItemStore;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.RandomProperties;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The running auctions. What is for sale is owned by the auction house as long as it runs, so it stays when the seller
 * or the bidder is deleted.
 *
 * <p>Changes when: the tables of the auction house change, or what an item for sale remembers.
 * <p>Works with: {@link AuctionRegistry} (fills it at the start, and hears of every change), {@link ItemPersist}
 * (reads and writes the item itself), {@link CharacterSaveWriter} (writes off the world thread).
 */
public final class AuctionPersist implements AuctionRegistry.Store {
    private static final Logger log = LoggerFactory.getLogger(AuctionPersist.class);
    private static final Upsert LISTING =
            Upsert.of("auction", "id", "house_id", "item_id", "start_bid", "deposit", "ends_at");

    private final CharacterSaveWriter writer;

    private AuctionPersist(DbPool chars) {
        this.writer = CharacterSaveWriter.forPool(chars);
    }

    /** AuctionHouseMgr::LoadAuctions at startup; from then on the registry writes through. */
    public static void restore(ObjectMgr mgr, DbPool chars) {
        if (chars == null) {
            return;
        }
        AuctionPersist store = new AuctionPersist(chars);
        List<Auction> kept = new ArrayList<>();
        store.writer.flush();
        try (Connection c = chars.get()) {
            kept = store.load(c, mgr);
        } catch (Exception e) {
            log.warn("auctions not loaded: {}", e.getMessage());
        }
        mgr.auctions.restore(store, kept);
    }

    private List<Auction> load(Connection c, ObjectMgr mgr) throws SQLException {
        Map<Integer, Item> items = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + ItemPersist.COLUMNS + " FROM item i "
                + "WHERE i.owner_id = " + ItemPersist.AUCTION_HOUSE); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Item it = ItemPersist.read(rs);
                items.put(Guid.low(it.guid), it);
            }
        }
        List<Auction> out = new ArrayList<>();
        ItemPersist.loadDetails(c, items);
        try (PreparedStatement ps = c.prepareStatement("SELECT a.id, a.house_id, a.item_id, a.start_bid, a.deposit, "
                + "a.ends_at, s.character_id AS seller, o.account_id, u.price, b.amount, w.character_id AS bidder "
                + "FROM auction a LEFT JOIN auction_seller s ON s.auction_id = a.id "
                + "LEFT JOIN player_character o ON o.id = s.character_id "
                + "LEFT JOIN auction_buyout u ON u.auction_id = a.id LEFT JOIN auction_bid b ON b.auction_id = a.id "
                + "LEFT JOIN auction_bidder w ON w.auction_id = a.id ORDER BY a.id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Item it = items.get(rs.getInt("item_id"));
                ItemTemplate t = mgr.item(it.entry);
                if (t == null) {
                    log.warn("auction {}: item {} does not exist", rs.getInt("id"), it.entry);
                    continue;
                }
                fill(it, t);
                out.add(new Auction(rs.getInt("id"), it.entry, player(rs.getInt("seller")), rs.getInt("start_bid"),
                        rs.getInt("price"), rs.getLong("ends_at"), t.name, it.guid, player(rs.getInt("bidder")),
                        rs.getInt("amount"), rs.getInt("account_id"), it, rs.getInt("house_id"),
                        rs.getInt("deposit")));
            }
        }
        return out;
    }

    private static void fill(Item it, ItemTemplate t) {
        int durability = it.durability;
        int[] charges = it.charges.clone();
        ItemStore.fill(it, t);
        it.durability = durability;
        System.arraycopy(charges, 0, it.charges, 0, charges.length);
        RandomProperties.apply(it, t);
    }

    private static long player(int low) {
        return low == 0 ? 0 : Guid.player(low);
    }

    @Override
    public void save(Auction a) {
        if (a.item() == null) {
            return;
        }
        Item copy = PlayerPersist.copyItem(a.item());
        writer.submit((c, saved) -> write(c, a, copy, saved), Guid.low(a.owner()));
    }

    static void write(Connection c, Auction a, Item copy, SavedRows saved) throws SQLException {
        int item = Guid.low(a.itemGuid());
        saved.forgetItem(item);
        ItemPersist.move(c, List.of(ItemPersist.rows(copy, ItemPersist.AUCTION_HOUSE, ItemPersist.AUCTION,
                System.currentTimeMillis())));
        LISTING.write(c, List.of(a.id(), a.house(), item, a.startBid(), a.deposit(), a.expiresMs()));
        person(c, "auction_seller", a.id(), a.owner());
        amount(c, "auction_buyout", "price", a.id(), a.buyout());
        amount(c, "auction_bid", "amount", a.id(), a.currentBid());
        if (a.currentBid() > 0) {
            person(c, "auction_bidder", a.id(), a.bidder());
        }
    }

    private static void amount(Connection c, String table, String column, int auction, int money) throws SQLException {
        if (money > 0) {
            Upsert.of(table, "auction_id", column).write(c, List.of(auction, money));
        }
    }

    /** Without a row when the character does not exist any more. */
    private static void person(Connection c, String table, int auction, long guid) throws SQLException {
        if (guid != 0 && MailPersist.exists(c, Guid.low(guid))) {
            Upsert.of(table, "auction_id", "character_id").write(c, List.of(auction, Guid.low(guid)));
        }
    }

    /** Its item is in the post by now, or it goes too. */
    @Override
    public void delete(int id) {
        writer.submit((c, saved) -> {
            ItemPersist.update(c, "DELETE FROM auction WHERE id = " + id);
            ItemPersist.update(c, "DELETE FROM item WHERE place = 'auction' AND owner_id = " + ItemPersist.AUCTION_HOUSE
                    + " AND id NOT IN (SELECT item_id FROM auction)");
        }, 0);
    }
}
