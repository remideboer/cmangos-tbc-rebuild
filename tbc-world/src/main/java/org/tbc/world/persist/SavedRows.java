package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What {@link CharacterSaveWriter} last wrote, so that the next save only touches the rows that changed (the
 * {@code uState} of CMaNGOS). What is in here is on the disk; what is not in here is unknown and written in full.
 * A failed transaction therefore forgets everything, and a failed part of a save forgets that part.
 *
 * <p>Only the writer thread uses this, except for {@link #distrust}.
 *
 * <p>Changes when: the writer has to skip or forget rows in another way.
 * <p>Works with: {@link CharacterSaveWriter} (owns it), {@link InventoryPersist} and {@link SpellPersist} (ask it what
 * is new, as the other tables do).
 */
final class SavedRows {
    /**
     * A table with a {@code guid} column of the character. {@code keys} of the columns, the first ones, tell its rows
     * apart; with 0 the rows of a character are always replaced together.
     */
    record Table(String name, int keys, List<String> columns) {
        static Table of(String name, int keys, String... columns) {
            return new Table(name, keys, List.of(columns));
        }

        String insert() {
            return "INSERT INTO " + name + " (guid," + String.join(",", columns) + ") VALUES (?"
                    + ",?".repeat(columns.size()) + ")";
        }

        String delete() {
            StringBuilder sql = new StringBuilder("DELETE FROM " + name + " WHERE guid = ?");
            for (String key : columns.subList(0, keys)) {
                sql.append(" AND ").append(key).append(" = ?");
            }
            return sql.toString();
        }
    }

    /** The rows of an item in a bag: {@code instance} for item_instance, {@code place} for character_inventory. */
    record ItemRow(int owner, List<Object> instance, List<Object> place) {}

    private final Map<Integer, Map<String, Object>> parts = new HashMap<>();
    /** By item, not by character: an item changes hands, and then only the last writer is right. */
    private final Map<Integer, ItemRow> items = new HashMap<>();
    /** Which items the last save of a character had. */
    private final Map<Integer, Set<Integer>> bags = new HashMap<>();
    private final Set<Integer> distrusted = ConcurrentHashMap.newKeySet();

    /** From any thread: the next save of this character writes everything, whatever happened to its rows. */
    void distrust(int guid) {
        distrusted.add(guid);
    }

    /** Before a save of this character. */
    void begin(int guid) {
        if (distrusted.remove(guid)) {
            parts.remove(guid);
            forgetBags(guid);
        }
    }

    void clear() {
        parts.clear();
        items.clear();
        bags.clear();
    }

    /** What was remembered of this part, or null. It stays forgotten until {@link #remember}, so also after a failure. */
    Object take(int guid, String part) {
        Map<String, Object> of = parts.get(guid);
        return of == null ? null : of.remove(part);
    }

    void remember(int guid, String part, Object rows) {
        parts.computeIfAbsent(guid, g -> new HashMap<>()).put(part, rows);
    }

    boolean knows(int guid, String part) {
        return parts.getOrDefault(guid, Map.of()).containsKey(part);
    }

    /** Makes the rows of this character in {@code table} equal to {@code rows} (values in the order of the columns). */
    void write(Connection c, Table table, int guid, List<List<Object>> rows) throws SQLException {
        Object before = take(guid, table.name());
        if (table.keys() == 0) {
            if (!rows.equals(before)) {
                delete(c, table.name(), guid);
                insert(c, table, guid, rows);
            }
            remember(guid, table.name(), rows);
            return;
        }
        Map<List<Object>, List<Object>> now = new LinkedHashMap<>();
        for (List<Object> row : rows) {
            now.put(row.subList(0, table.keys()), row);
        }
        if (before == null) {
            delete(c, table.name(), guid);
            insert(c, table, guid, now.values());
        } else {
            Map<?, ?> old = (Map<?, ?>) before;
            List<List<Object>> gone = new ArrayList<>();
            for (Map.Entry<?, ?> e : old.entrySet()) {
                if (!e.getValue().equals(now.get(e.getKey()))) {
                    gone.add(List.copyOf((List<?>) e.getKey()));
                }
            }
            batch(c, table.delete(), guid, gone);
            insert(c, table, guid, now.values().stream()
                    .filter(row -> !row.equals(old.get(row.subList(0, table.keys())))).toList());
        }
        remember(guid, table.name(), now);
    }

    private static void delete(Connection c, String table, int guid) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + table + " WHERE guid = ?")) {
            ps.setInt(1, guid);
            ps.executeUpdate();
        }
    }

    private static void insert(Connection c, Table table, int guid, Collection<List<Object>> rows) throws SQLException {
        batch(c, table.insert(), guid, rows);
    }

    /** {@code guid} is the first parameter of every row. */
    private static void batch(Connection c, String sql, int guid, Collection<List<Object>> rows) throws SQLException {
        if (rows.isEmpty()) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (List<Object> row : rows) {
                ps.setInt(1, guid);
                for (int i = 0; i < row.size(); i++) {
                    ps.setObject(i + 2, row.get(i));
                }
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // --- items ---

    /** The items of the last save of this character, or null when that is unknown. */
    Set<Integer> bags(int guid) {
        return bags.get(guid);
    }

    ItemRow item(int item) {
        return items.get(item);
    }

    void rememberItem(int item, ItemRow row) {
        items.put(item, row);
    }

    /** Its rows were changed by the post or an auction. */
    void forgetItem(int item) {
        items.remove(item);
    }

    void rememberBags(int guid, Collection<Integer> held) {
        bags.put(guid, new HashSet<>(held));
    }

    void forgetBags(int guid) {
        bags.remove(guid);
        items.values().removeIf(row -> row.owner() == guid);
    }

    /** After a failed inventory: whose rows were touched is not known any more. */
    void forgetAllItems() {
        items.clear();
        bags.clear();
    }
}
