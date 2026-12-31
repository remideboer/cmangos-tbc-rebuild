package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a character wears and carries, and what is in the bank ({@code item_carried} and {@code item_in_bag}).
 *
 * <p>Changes when: a character can keep items somewhere else.
 * <p>Works with: {@link ItemPersist} (the item itself), {@link SavedRows} (skips what did not change).
 */
final class InventoryPersist {
    private static final Logger log = LoggerFactory.getLogger(InventoryPersist.class);
    /** Slots from here on do not exist in the game. They hold what has no slot of its own, until the next login. */
    static final int NO_ROOM = 1000;

    private InventoryPersist() {
    }

    static void load(Connection c, Player p) throws SQLException {
        int owner = Guid.low(p.guid);
        Map<Integer, Item> items = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + ItemPersist.COLUMNS + ", "
                + "COALESCE(h.slot, 0) AS bag_slot, COALESCE(o.slot, b.slot) AS own_slot FROM item i "
                + "LEFT JOIN item_carried o ON o.item_id = i.id LEFT JOIN item_in_bag b ON b.item_id = i.id "
                + "LEFT JOIN item_carried h ON h.item_id = b.bag_id "
                + "WHERE i.owner_id = ? AND i.place IN ('carried', 'in_bag') ORDER BY bag_slot, own_slot")) {
            ps.setInt(1, owner);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Item it = ItemPersist.read(rs);
                    it.bag = rs.getInt("bag_slot");
                    it.slot = rs.getInt("own_slot");
                    it.ownerGuid = owner;
                    items.put(Guid.low(it.guid), it);
                }
            }
        }
        ItemPersist.loadDetails(c, items);
        p.items.putAll(items);
        for (Item it : items.values()) {
            int free = it.slot < NO_ROOM ? -1 : p.firstFreeBagSlot();
            if (free >= 0) {
                it.slot = free;
            }
        }
    }

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        int owner = Guid.low(p.guid);
        Map<Integer, SavedRows.ItemRow> now = rows(p, owner);
        Set<Integer> before = saved.bags(owner);
        if (before == null) {
            saved.forgetBags(owner);
            before = held(c, owner);
        }
        Set<Integer> gone = new LinkedHashSet<>(before);
        gone.removeAll(now.keySet());
        Map<Integer, SavedRows.ItemRow> changed = new LinkedHashMap<>(now);
        changed.entrySet().removeIf(e -> e.getValue().equals(saved.item(e.getKey())));

        leaveBagsOfOthers(c, owner, changed.keySet(), saved);
        // All places are given up before one is taken, so that items can change places with each other.
        remove(c, owner, gone, changed.keySet(), saved);
        ItemPersist.move(c, changed.values().stream().map(SavedRows.ItemRow::item).toList());
        place(c, owner, changed);

        changed.forEach(saved::rememberItem);
        saved.rememberBags(owner, now.keySet());
    }

    /** Two items in one slot, or an item in a bag that is gone, must not keep the others from being saved. */
    private static Map<Integer, SavedRows.ItemRow> rows(Player p, int owner) {
        Map<Integer, Integer> bags = new HashMap<>();
        for (Item it : p.items.values()) {
            if (it.bag == 0) {
                bags.putIfAbsent(it.slot, Guid.low(it.guid));
            }
        }
        long nowMs = System.currentTimeMillis();
        Set<List<Integer>> taken = new HashSet<>();
        List<Item> homeless = new ArrayList<>();
        Map<Integer, SavedRows.ItemRow> rows = new LinkedHashMap<>();
        for (Item it : p.items.values()) {
            int id = Guid.low(it.guid);
            int bag = it.bag == 0 ? 0 : bags.getOrDefault(it.bag, id);
            if (bag == id || !taken.add(List.of(bag, it.slot))) {
                homeless.add(it);
                continue;
            }
            rows.put(id, new SavedRows.ItemRow(owner,
                    ItemPersist.rows(it, owner, bag == 0 ? ItemPersist.CARRIED : ItemPersist.IN_BAG, nowMs),
                    bag, it.slot));
        }
        int slot = NO_ROOM;
        for (Item it : homeless) {
            while (!taken.add(List.of(0, slot))) {
                slot++;
            }
            if (it.slot < NO_ROOM) {
                log.error("item {} of {} has no slot: bag {} slot {} is taken or gone", Guid.low(it.guid), p.name,
                        it.bag, it.slot);
            }
            rows.put(Guid.low(it.guid), new SavedRows.ItemRow(owner,
                    ItemPersist.rows(it, owner, ItemPersist.CARRIED, nowMs), 0, slot));
        }
        return rows;
    }

    private static Set<Integer> held(Connection c, int owner) throws SQLException {
        return ids(c, "SELECT id FROM item WHERE owner_id = " + owner + " AND place IN ('carried', 'in_bag')");
    }

    private static Set<Integer> ids(Connection c, String sql) throws SQLException {
        Set<Integer> out = new LinkedHashSet<>();
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(rs.getInt(1));
            }
        }
        return out;
    }

    /** A bag that comes from somebody else brings nothing along: what was in it stays with whoever is saved with it. */
    private static void leaveBagsOfOthers(Connection c, int owner, Collection<Integer> items, SavedRows saved)
            throws SQLException {
        List<Integer> unknown = items.stream()
                .filter(id -> saved.item(id) == null || saved.item(id).owner() != owner).toList();
        if (unknown.isEmpty()) {
            return;
        }
        Set<Integer> inside = ids(c, "SELECT item_id FROM item_in_bag WHERE owner_id <> " + owner + " AND bag_id IN ("
                + ItemPersist.list(unknown) + ")");
        ItemPersist.release(c, inside);
        inside.forEach(saved::forgetItem);
    }

    /** {@code gone} are no longer with this character: deleted, unless somebody else has them by now. */
    private static void remove(Connection c, int owner, Collection<Integer> gone, Collection<Integer> moving,
                               SavedRows saved) throws SQLException {
        if (gone.isEmpty()) {
            return;
        }
        String mine = " WHERE owner_id = " + owner + " AND item_id IN (" + ItemPersist.list(gone) + ")";
        ItemPersist.update(c, "DELETE FROM item_in_bag" + mine);
        ItemPersist.update(c, "DELETE FROM item_carried" + mine);
        ItemPersist.release(c, moving);
        ItemPersist.update(c, "DELETE FROM item WHERE owner_id = " + owner + " AND place IN ('carried', 'in_bag') "
                + "AND id IN (" + ItemPersist.list(gone) + ")");
        for (int item : gone) {
            if (saved.item(item) != null && saved.item(item).owner() == owner) {
                saved.forgetItem(item);
            }
        }
    }

    private static void place(Connection c, int owner, Map<Integer, SavedRows.ItemRow> rows) throws SQLException {
        try (PreparedStatement carried = c.prepareStatement(
                     "INSERT INTO item_carried (item_id, owner_id, slot) VALUES (?, ?, ?)");
             PreparedStatement inBag = c.prepareStatement(
                     "INSERT INTO item_in_bag (item_id, owner_id, slot, bag_id) VALUES (?, ?, ?, ?)")) {
            boolean anyCarried = false;
            boolean anyInBag = false;
            for (Map.Entry<Integer, SavedRows.ItemRow> e : rows.entrySet()) {
                SavedRows.ItemRow row = e.getValue();
                PreparedStatement ps = row.bag() == 0 ? carried : inBag;
                ps.setInt(1, e.getKey());
                ps.setInt(2, owner);
                ps.setInt(3, row.slot());
                if (row.bag() != 0) {
                    ps.setInt(4, row.bag());
                    anyInBag = true;
                } else {
                    anyCarried = true;
                }
                ps.addBatch();
            }
            if (anyCarried) {
                carried.executeBatch();
            }
            if (anyInBag) {
                inBag.executeBatch();
            }
        }
    }
}
