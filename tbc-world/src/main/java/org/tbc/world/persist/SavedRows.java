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
     * A table with a {@code character_id}. {@code keys} of the columns, the first ones, tell its rows apart; with 0 a
     * character has one row, or none.
     */
    record Table(String name, int keys, List<String> columns) {
        static Table of(String name, int keys, String... columns) {
            return new Table(name, keys, List.of(columns));
        }

        Upsert upsert() {
            List<String> all = new ArrayList<>(List.of("character_id"));
            all.addAll(columns);
            return new Upsert(name, all);
        }

        String delete() {
            StringBuilder sql = new StringBuilder("DELETE FROM " + name + " WHERE character_id = ?");
            for (String key : columns.subList(0, keys)) {
                sql.append(" AND ").append(key).append(" = ?");
            }
            return sql.toString();
        }
    }

    /** All rows of a table that a character should have. */
    record Rows(Table table, List<List<Object>> rows) {}

    /** The rows of an item that a character has: what it is, and in which bag and slot. */
    record ItemRow(int owner, ItemPersist.Rows item, int bag, int slot) {}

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
        write(c, guid, new Rows(table, rows));
    }

    /**
     * The same for a table and those that hang from it by a foreign key, the parent first. They are known or unknown
     * together, for a row of the parent that goes takes its children along.
     */
    void write(Connection c, int guid, Rows... family) throws SQLException {
        List<Map<?, ?>> before = new ArrayList<>();
        for (Rows of : family) {
            before.add((Map<?, ?>) take(guid, of.table().name()));
        }
        boolean known = !before.contains(null);
        List<Map<List<Object>, List<Object>>> now = new ArrayList<>();
        for (Rows of : family) {
            Map<List<Object>, List<Object>> byKey = new LinkedHashMap<>();
            for (List<Object> row : of.rows()) {
                byKey.put(row.subList(0, of.table().keys()), row);
            }
            now.add(byKey);
        }
        for (int i = family.length - 1; i >= 0; i--) {
            if (known) {
                Set<?> stay = now.get(i).keySet();
                remove(c, family[i].table(), guid, before.get(i).keySet().stream().filter(key -> !stay.contains(key))
                        .<List<Object>>map(key -> List.copyOf((List<?>) key)).toList());
            } else {
                delete(c, family[i].table().name(), guid);
            }
        }
        for (int i = 0; i < family.length; i++) {
            Map<?, ?> old = known ? before.get(i) : Map.of();
            put(c, family[i].table(), guid, now.get(i).entrySet().stream()
                    .filter(e -> !e.getValue().equals(old.get(e.getKey()))).map(Map.Entry::getValue).toList());
        }
        for (int i = 0; i < family.length; i++) {
            remember(guid, family[i].table().name(), now.get(i));
        }
    }

    private static void delete(Connection c, String table, int guid) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + table + " WHERE character_id = ?")) {
            ps.setInt(1, guid);
            ps.executeUpdate();
        }
    }

    private static void put(Connection c, Table table, int guid, Collection<List<Object>> rows) throws SQLException {
        table.upsert().write(c, rows.stream().map(row -> {
            List<Object> whole = new ArrayList<>(row.size() + 1);
            whole.add(guid);
            whole.addAll(row);
            return whole;
        }).toList());
    }

    private static void remove(Connection c, Table table, int guid, List<List<Object>> keys) throws SQLException {
        if (keys.isEmpty()) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement(table.delete())) {
            for (List<Object> key : keys) {
                ps.setInt(1, guid);
                for (int i = 0; i < key.size(); i++) {
                    ps.setObject(i + 2, key.get(i));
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
