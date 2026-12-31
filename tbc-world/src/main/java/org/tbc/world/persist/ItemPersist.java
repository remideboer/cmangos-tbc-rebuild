package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The item itself, wherever it is: the {@code item} row and the tables with what only some items have. The caller
 * writes the row that says where it is: {@code item_carried}, {@code item_in_bag}, {@code mail_item} or
 * {@code auction}. docs/adr/0012-one-owner-and-one-place-per-item.md
 *
 * <p>Changes when: single items can differ in something new.
 * <p>Works with: {@link Item} (what is stored), {@link InventoryPersist}, {@link MailPersist} and
 * {@link AuctionPersist} (each writes its own place).
 */
final class ItemPersist {
    static final String CARRIED = "carried";
    static final String IN_BAG = "in_bag";
    static final String MAIL = "mail";
    static final String AUCTION = "auction";
    /** The rows of {@code owner} that are no character. */
    static final int AUCTION_HOUSE = -1;
    static final int POST_OFFICE = -2;

    static final String COLUMNS = "i.id, i.item_kind_id, i.stack, i.durability, i.bound";

    private static final int TEMPORARY = 1;
    private static final int SOCKET_BONUS = Item.FIRST_SOCKET + 3;
    private static final List<String> PLACES = List.of("item_in_bag", "item_carried", "mail_item", "auction");

    private static final Upsert ITEM =
            Upsert.of("item", "id", "owner_id", "place", "item_kind_id", "stack", "durability", "bound");
    private static final Upsert ENCHANTMENT = Upsert.of("item_enchantment", "item_id", "slot", "enchantment_id");
    private static final Upsert TIMER = Upsert.of("item_enchantment_timer", "item_id", "slot", "remaining_ms");
    private static final Upsert CHARGE = Upsert.of("item_spell_charge", "item_id", "slot", "charges");
    private static final Upsert RANDOM = Upsert.of("item_random_property", "item_id", "random_property_id");

    /** What the database holds of one item, apart from its place. */
    record Rows(List<Object> item, List<List<Object>> enchantments, List<List<Object>> timers,
                List<List<Object>> charges, List<List<Object>> random) {}

    private ItemPersist() {}

    static Rows rows(Item it, int owner, String place, long nowMs) {
        int id = Guid.low(it.guid);
        List<List<Object>> enchantments = new ArrayList<>();
        List<List<Object>> timers = new ArrayList<>();
        // What a random property gives (from slot 6 on) follows from that property.
        for (int slot = 0; slot <= SOCKET_BONUS; slot++) {
            if (it.enchantIn(slot) != 0) {
                enchantments.add(List.of(id, slot, it.enchantIn(slot)));
            }
        }
        long left = it.tempEnchantUntilMs - nowMs;
        if (it.tempEnchant != 0 && (it.tempEnchantUntilMs == 0 || left > 0)) {
            enchantments.add(List.of(id, TEMPORARY, it.tempEnchant));
            if (it.tempEnchantUntilMs != 0) {
                timers.add(List.of(id, TEMPORARY, (int) left));
            }
        }
        List<List<Object>> charges = new ArrayList<>();
        for (int slot = 0; slot < it.charges.length; slot++) {
            if (it.charges[slot] != 0) {
                charges.add(List.of(id, slot, it.charges[slot]));
            }
        }
        return new Rows(List.of(id, owner, place, it.entry, Math.max(1, it.count), it.durability, it.soulbound ? 1 : 0),
                enchantments, timers, charges,
                it.randomProperty == 0 ? List.of() : List.of(List.of(id, it.randomProperty)));
    }

    /** Takes the items from where they were, whoever had them, and writes them for their new owner. */
    static void move(Connection c, Collection<Rows> items) throws SQLException {
        if (items.isEmpty()) {
            return;
        }
        List<Integer> ids = items.stream().map(rows -> (Integer) rows.item().get(0)).toList();
        release(c, ids);
        ITEM.write(c, items.stream().map(Rows::item).toList());
        for (String table : List.of("item_enchantment", "item_spell_charge", "item_random_property")) {
            update(c, "DELETE FROM " + table + " WHERE item_id IN (" + list(ids) + ")");
        }
        ENCHANTMENT.write(c, items.stream().flatMap(rows -> rows.enchantments().stream()).toList());
        TIMER.write(c, items.stream().flatMap(rows -> rows.timers().stream()).toList());
        CHARGE.write(c, items.stream().flatMap(rows -> rows.charges().stream()).toList());
        RANDOM.write(c, items.stream().flatMap(rows -> rows.random().stream()).toList());
    }

    /** From here until they get a new place, or are deleted, the items are nowhere. */
    static void release(Connection c, Collection<Integer> ids) throws SQLException {
        if (ids.isEmpty()) {
            return;
        }
        for (String place : PLACES) {
            update(c, "DELETE FROM " + place + " WHERE item_id IN (" + list(ids) + ")");
        }
    }

    static void update(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    static String list(Collection<Integer> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    /** From a row with {@link #COLUMNS}. The rest comes with {@link #loadDetails}. */
    static Item read(ResultSet rs) throws SQLException {
        Item it = new Item(rs.getInt("id"), rs.getInt("item_kind_id"));
        it.count = rs.getInt("stack");
        it.durability = rs.getInt("durability");
        it.soulbound = rs.getInt("bound") != 0;
        return it;
    }

    /** Enchants, charges and suffixes of {@code items}, by their number. */
    static void loadDetails(Connection c, Map<Integer, Item> items) throws SQLException {
        if (items.isEmpty()) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        String which = " WHERE d.item_id IN (" + list(items.keySet()) + ")";
        each(c, "SELECT d.item_id, d.slot, d.enchantment_id, t.remaining_ms FROM item_enchantment d "
                + "LEFT JOIN item_enchantment_timer t ON t.item_id = d.item_id AND t.slot = d.slot" + which, items,
                (it, rs) -> enchant(it, rs.getInt(2), rs.getInt(3), rs.getInt(4), nowMs));
        each(c, "SELECT d.item_id, d.slot, d.charges FROM item_spell_charge d" + which, items, (it, rs) -> {
            if (rs.getInt(2) < it.charges.length) {
                it.charges[rs.getInt(2)] = rs.getInt(3);
            }
        });
        each(c, "SELECT d.item_id, d.random_property_id FROM item_random_property d" + which, items,
                (it, rs) -> it.randomProperty = rs.getInt(2));
    }

    private static void enchant(Item it, int slot, int enchantment, int remainingMs, long nowMs) {
        if (slot == 0) {
            it.enchant = enchantment;
        } else if (slot == TEMPORARY) {
            it.tempEnchant = enchantment;
            it.tempEnchantMs = remainingMs;
            it.tempEnchantUntilMs = remainingMs == 0 ? 0 : nowMs + remainingMs;
        } else if (slot < SOCKET_BONUS) {
            it.gems[slot - Item.FIRST_SOCKET] = enchantment;
        } else if (slot == SOCKET_BONUS) {
            it.socketBonus = enchantment;
        }
    }

    private interface Detail {
        void put(Item it, ResultSet rs) throws SQLException;
    }

    private static void each(Connection c, String sql, Map<Integer, Item> items, Detail detail) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                detail.put(items.get(rs.getInt(1)), rs);
            }
        }
    }
}
