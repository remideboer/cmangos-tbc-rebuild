package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

/**
 * The items of a character with their place, charges, enchants and gems ({@code character_inventory},
 * {@code item_instance}, CMaNGOS Player::_SaveInventory and _LoadInventory). Also reads the old format, in which an
 * item was one long row of numbers.
 *
 * <p>Changes when: an item has to remember something else.
 * <p>Works with: {@link Item} (what is stored), {@link SavedRows} (skips what did not change), {@link MailPersist} and
 * {@link AuctionPersist} (use it for items that are not in a bag).
 */
final class InventoryPersist {

    private static final int ENCHANT_SLOTS = Item.ENCHANT_SLOTS;
    private static final int ENCHANT_FIELDS = Item.ENCHANT_FIELDS;
    /** Place of the temporary enchant, slot 1. */
    private static final int TEMP_ENCHANT = ENCHANT_FIELDS;

    private static final String INSERT_INSTANCE = "INSERT INTO item_instance (guid,owner_guid,itemEntry,creatorGuid,"
            + "giftCreatorGuid,count,duration,charges,flags,enchantments,randomPropertyId,durability,itemTextId) "
            + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)";

    private InventoryPersist() {
    }

    static void load(Connection c, Player p) throws Exception {
        try {
            loadInventoryJoin(c, p, true);
        } catch (Exception e) {
            loadInventoryJoin(c, p, false);
        }
    }

    static void loadInventoryJoin(Connection c, Player p, boolean itemEntry) throws Exception {
        String sql = itemEntry
                ? "SELECT ci.bag, ci.slot, ci.item, ci.item_template, ii.count, ii.charges, ii.flags, ii.enchantments, ii.randomPropertyId, ii.durability FROM character_inventory ci JOIN item_instance ii ON ci.item = ii.guid WHERE ci.guid = ? ORDER BY ci.bag, ci.slot"
                : "SELECT ci.bag, ci.slot, ci.item, ci.item_template, ii.data FROM character_inventory ci JOIN item_instance ii ON ci.item = ii.guid WHERE ci.guid = ? ORDER BY ci.bag, ci.slot";
        PreparedStatement ps = c.prepareStatement(sql);
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        while (rs.next()) {
            int itemGuid = rs.getInt("item");
            int entry = rs.getInt("item_template");
            Item it = new Item(itemGuid, entry);
            it.bag = rs.getInt("bag");
            it.slot = rs.getInt("slot");
            it.ownerGuid = Guid.low(p.guid);
            if (itemEntry) {
                it.count = Math.max(1, rs.getInt("count"));
                readCharges(rs.getString("charges"), it.charges);
                it.soulbound = (rs.getInt("flags") & 1) != 0;
                readEnchants(rs.getString("enchantments"), it, System.currentTimeMillis());
                it.randomProperty = rs.getInt("randomPropertyId");
                it.durability = rs.getInt("durability");
            } else {
                String data = rs.getString("data");
                parseItemData(it, data);
            }
            p.items.put(itemGuid, it);
        }
    }

    /** item_instance.enchantments: id, milliseconds left and charges for each of the eleven enchantment slots. */
    static String enchants(Item it, long nowMs) {
        int[] slots = new int[ENCHANT_SLOTS * ENCHANT_FIELDS];
        for (int i = 0; i < ENCHANT_SLOTS; i++) {
            slots[i * ENCHANT_FIELDS] = it.enchantIn(i);
        }
        long left = it.tempEnchantUntilMs == 0 ? 0 : it.tempEnchantUntilMs - nowMs;
        if (it.tempEnchantUntilMs == 0 || left > 0) {
            slots[TEMP_ENCHANT] = it.tempEnchant;
            slots[TEMP_ENCHANT + 1] = (int) left;
        }
        return Arrays.stream(slots).mapToObj(String::valueOf).collect(Collectors.joining(" "));
    }

    static void readEnchants(String stored, Item it, long nowMs) {
        int[] slots = new int[ENCHANT_SLOTS * ENCHANT_FIELDS];
        readNumbers(stored, slots);
        it.enchant = slots[0];
        for (int i = 0; i < it.gems.length; i++) {
            it.gems[i] = slots[(Item.FIRST_SOCKET + i) * ENCHANT_FIELDS];
        }
        it.socketBonus = slots[(Item.FIRST_SOCKET + it.gems.length) * ENCHANT_FIELDS];
        it.tempEnchant = slots[TEMP_ENCHANT];
        it.tempEnchantMs = slots[TEMP_ENCHANT + 1];
        it.tempEnchantUntilMs = it.tempEnchantMs == 0 ? 0 : nowMs + it.tempEnchantMs;
    }

    /** item_instance.charges: five numbers, one per item spell. */
    static void readCharges(String stored, int[] charges) {
        readNumbers(stored, charges);
    }

    private static void readNumbers(String stored, int[] into) {
        if (stored == null || stored.isBlank()) {
            return;
        }
        String[] parts = stored.trim().split(" +");
        for (int i = 0; i < into.length && i < parts.length; i++) {
            try {
                into[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                into[i] = 0;
            }
        }
    }

    static void parseItemData(Item it, String data) {
        if (data == null || data.isEmpty()) {
            return;
        }
        int colon = data.indexOf(':');
        if (colon <= 0) {
            return;
        }
        try {
            it.entry = Integer.parseInt(data.substring(0, colon));
            it.count = Math.max(1, Integer.parseInt(data.substring(colon + 1)));
        } catch (NumberFormatException ignored) {
        }
    }

    static void write(Connection c, Player p, SavedRows saved) throws Exception {
        int owner = Guid.low(p.guid);
        Set<Integer> before = saved.bags(owner);
        Map<Integer, Item> now = new LinkedHashMap<>();
        for (Item it : p.items.values()) {
            now.put(Guid.low(it.guid), it);
        }
        if (before == null) {
            saved.forgetBags(owner);
            update(c, "DELETE FROM character_inventory WHERE guid = " + owner);
            update(c, "DELETE FROM item_instance WHERE owner_guid = " + owner);
        } else {
            leave(c, owner, before.stream().filter(item -> !now.containsKey(item)).toList(), saved);
        }
        long nowMs = System.currentTimeMillis();
        Map<Integer, SavedRows.ItemRow> changed = new LinkedHashMap<>();
        now.forEach((guid, it) -> {
            SavedRows.ItemRow row = new SavedRows.ItemRow(owner, instance(owner, it, nowMs),
                    List.of(owner, it.bag, it.slot, guid, it.entry));
            if (!row.equals(saved.item(guid))) {
                changed.put(guid, row);
            }
        });
        if (!changed.isEmpty()) {
            takeOver(c, changed.keySet());
            insert(c, owner, now, changed);
            changed.forEach(saved::rememberItem);
        }
        saved.rememberBags(owner, now.keySet());
    }

    /** These are no longer with this character. The rows of a new owner stay. */
    private static void leave(Connection c, int owner, Collection<Integer> items, SavedRows saved) throws SQLException {
        if (items.isEmpty()) {
            return;
        }
        update(c, "DELETE FROM character_inventory WHERE guid = " + owner + " AND item IN (" + list(items) + ")");
        update(c, "DELETE FROM item_instance WHERE owner_guid = " + owner + " AND guid IN (" + list(items) + ")");
        for (int item : items) {
            if (saved.item(item) != null && saved.item(item).owner() == owner) {
                saved.forgetItem(item);
            }
        }
    }

    /**
     * An item that came from someone else may still have a row with that owner. Whoever is saved last with the item
     * has it; without this the insert would fail on the key of that row, and the item would be gone.
     */
    private static void takeOver(Connection c, Collection<Integer> items) throws SQLException {
        update(c, "DELETE FROM character_inventory WHERE item IN (" + list(items) + ")");
        update(c, "DELETE FROM item_instance WHERE guid IN (" + list(items) + ")");
    }

    private static void insert(Connection c, int owner, Map<Integer, Item> held,
                               Map<Integer, SavedRows.ItemRow> rows) throws SQLException {
        Savepoint before = c.setSavepoint();
        try {
            batch(c, INSERT_INSTANCE, rows.values().stream().map(SavedRows.ItemRow::instance).toList());
        } catch (SQLException e) {
            // An older table, or one bad item: the others must not suffer.
            c.rollback(before);
            rows.keySet().removeIf(item -> !writeItemInstance(c, owner, held.get(item)));
        }
        batch(c, "INSERT INTO character_inventory (guid, bag, slot, item, item_template) VALUES (?,?,?,?,?)",
                rows.values().stream().map(SavedRows.ItemRow::place).toList());
    }

    private static void batch(Connection c, String sql, List<List<Object>> rows) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (List<Object> row : rows) {
                fill(ps, row);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void fill(PreparedStatement ps, List<Object> row) throws SQLException {
        for (int i = 0; i < row.size(); i++) {
            ps.setObject(i + 1, row.get(i));
        }
    }

    private static String list(Collection<Integer> items) {
        return items.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static void update(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    /** The values of {@link #INSERT_INSTANCE}. */
    private static List<Object> instance(int owner, Item it, long nowMs) {
        String charges = Arrays.stream(it.charges).mapToObj(String::valueOf).collect(Collectors.joining(" "));
        return List.of(Guid.low(it.guid), owner, it.entry, 0, 0, Math.max(1, it.count), 0, charges,
                it.soulbound ? 1 : 0, enchants(it, nowMs), it.randomProperty, it.durability, 0);
    }

    static boolean writeItemInstance(Connection c, int owner, Item it) {
        try (PreparedStatement ii = c.prepareStatement(INSERT_INSTANCE)) {
            fill(ii, instance(owner, it, System.currentTimeMillis()));
            ii.executeUpdate();
            return true;
        } catch (Exception e) {
            try (PreparedStatement ii = c.prepareStatement(
                    "INSERT INTO item_instance (guid,owner_guid,data) VALUES (?,?,?)")) {
                ii.setInt(1, Guid.low(it.guid));
                ii.setInt(2, owner);
                ii.setString(3, it.entry + ":" + it.count);
                ii.executeUpdate();
                return true;
            } catch (Exception e2) {
                return false;
            }
        }
    }
}
