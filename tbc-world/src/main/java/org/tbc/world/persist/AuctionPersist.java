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
import java.util.ArrayList;
import java.util.List;

/**
 * The {@code auction} table and the {@code item_instance} rows of what is for sale. Such an item belongs to nobody
 * (owner 0), so that saving the seller leaves its row alone.
 */
public final class AuctionPersist implements AuctionRegistry.Store {
    private static final Logger log = LoggerFactory.getLogger(AuctionPersist.class);
    private static final int FOR_SALE = 0;
    private static final long SECOND_MS = 1000;

    private final DbPool chars;

    private AuctionPersist(DbPool chars) {
        this.chars = chars;
    }

    /** AuctionHouseMgr::LoadAuctions at startup; from then on the registry writes through. */
    public static void restore(ObjectMgr mgr, DbPool chars) {
        if (chars == null) {
            return;
        }
        AuctionPersist store = new AuctionPersist(chars);
        List<Auction> kept = new ArrayList<>();
        try (Connection c = chars.get()) {
            kept = store.load(c, mgr);
        } catch (Exception e) {
            log.warn("auctions not loaded: {}", e.getMessage());
        }
        mgr.auctions.restore(store, kept);
    }

    private List<Auction> load(Connection c, ObjectMgr mgr) throws Exception {
        List<Auction> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT a.id, a.houseid, a.itemguid, a.item_template, "
                + "a.itemowner, a.buyoutprice, a.time, a.buyguid, a.lastbid, a.startbid, a.deposit, i.count, "
                + "i.charges, i.enchantments, i.randomPropertyId, i.durability, o.account FROM auction a "
                + "JOIN item_instance i ON i.guid = a.itemguid LEFT JOIN characters o ON o.guid = a.itemowner "
                + "ORDER BY a.id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplate t = mgr.item(rs.getInt("item_template"));
                if (t == null) {
                    log.warn("auction {}: item {} does not exist", rs.getInt("id"), rs.getInt("item_template"));
                    continue;
                }
                Item it = item(rs, t);
                out.add(new Auction(rs.getInt("id"), it.entry, player(rs.getInt("itemowner")), rs.getInt("startbid"),
                        rs.getInt("buyoutprice"), rs.getLong("time") * SECOND_MS, t.name, it.guid,
                        player(rs.getInt("buyguid")), rs.getInt("lastbid"), rs.getInt("account"), it,
                        rs.getInt("houseid"), rs.getInt("deposit")));
            }
        }
        return out;
    }

    private static Item item(ResultSet rs, ItemTemplate t) throws Exception {
        Item it = new Item(rs.getInt("itemguid"), t.entry);
        ItemStore.fill(it, t);
        it.count = Math.max(1, rs.getInt("count"));
        InventoryPersist.readCharges(rs.getString("charges"), it.charges);
        InventoryPersist.readEnchants(rs.getString("enchantments"), it, System.currentTimeMillis());
        it.randomProperty = rs.getInt("randomPropertyId");
        it.durability = rs.getInt("durability");
        RandomProperties.apply(it, t);
        return it;
    }

    private static long player(int low) {
        return low == 0 ? 0 : Guid.player(low);
    }

    @Override
    public void save(Auction a) {
        if (a.item() == null) {
            return;
        }
        int item = Guid.low(a.itemGuid());
        try (Connection c = chars.get()) {
            update(c, "DELETE FROM auction WHERE id = ?", a.id());
            update(c, "DELETE FROM item_instance WHERE guid = ?", item);
            InventoryPersist.writeItemInstance(c, FOR_SALE, a.item());
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO auction (id, houseid, itemguid, item_template, "
                    + "item_count, item_randompropertyid, itemowner, buyoutprice, time, buyguid, lastbid, startbid, "
                    + "deposit) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)")) {
                ps.setInt(1, a.id());
                ps.setInt(2, a.house());
                ps.setInt(3, item);
                ps.setInt(4, a.itemEntry());
                ps.setInt(5, a.item().count);
                ps.setInt(6, a.randomProperty());
                ps.setInt(7, Guid.low(a.owner()));
                ps.setInt(8, a.buyout());
                ps.setLong(9, a.expiresMs() / SECOND_MS);
                ps.setInt(10, Guid.low(a.bidder()));
                ps.setInt(11, a.currentBid());
                ps.setInt(12, a.startBid());
                ps.setInt(13, a.deposit());
                ps.executeUpdate();
            }
        } catch (Exception e) {
            log.warn("auction {} not saved: {}", a.id(), e.getMessage());
        }
    }

    /** Only the listing: its item is in the post by now. */
    @Override
    public void delete(int id) {
        try (Connection c = chars.get()) {
            update(c, "DELETE FROM auction WHERE id = ?", id);
        } catch (Exception e) {
            log.warn("auction {} not deleted: {}", id, e.getMessage());
        }
    }

    private static void update(Connection c, String sql, int id) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}
