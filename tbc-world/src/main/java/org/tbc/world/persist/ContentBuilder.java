package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.PageText;
import org.tbc.world.gamedata.CmangosItemReader;
import org.tbc.world.gamedata.CmangosLootReader;
import org.tbc.world.gamedata.ItemReader;
import org.tbc.world.gamedata.ItemTables;
import org.tbc.world.gamedata.Items;
import org.tbc.world.gamedata.Loot;
import org.tbc.world.gamedata.LootReader;
import org.tbc.world.gamedata.LootSource;
import org.tbc.world.gamedata.WorldDbPool;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Fills the content database from the world database of CMaNGOS, as often as wanted. It only reads the world. All or
 * nothing: it is one transaction, which only counts when the server would read the same from both.
 *
 * <p>Run it with {@code java -cp tbc-world.jar org.tbc.world.persist.ContentBuilder <conf file>}; see
 * docs/content-database.md.
 *
 * <p>Changes when: another subject of the content gets tables of our own (ADR-0016).
 * <p>Works with: {@link CmangosLootReader} and {@link CmangosItemReader} (the source), {@link LootReader} and
 * {@link ItemReader} (read back what was written), {@link ItemTables} (what of an item goes where), {@link OwnTables}
 * (makes the tables).
 */
public final class ContentBuilder {
    private static final Logger log = LoggerFactory.getLogger(ContentBuilder.class);
    private static final int BATCH = 5000;
    private static final int SHOWN = 10;
    private static final Map<String, String> INSERTS = Map.of(
            "entry", "INSERT INTO loot_entry (loot_table_id, position, kind, chance, for_quest) VALUES (?, ?, ?, ?, ?)",
            "item", "INSERT INTO loot_entry_item (loot_table_id, position, item_kind_id, min_count, max_count) "
                    + "VALUES (?, ?, ?, ?, ?)",
            "table", "INSERT INTO loot_entry_table (loot_table_id, position, nested_table_id, times) VALUES (?, ?, ?, ?)",
            "group", "INSERT INTO loot_entry_group (loot_table_id, position, choice_group) VALUES (?, ?, ?)",
            "condition", "INSERT INTO loot_entry_condition (loot_table_id, position, condition_id) VALUES (?, ?, ?)");

    private record Key(LootSource source, int number) {
    }

    private ContentBuilder() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("usage: ContentBuilder <conf file>");
            System.exit(2);
        }
        Conf conf = Conf.load(Path.of(args[0]), "Mangosd_");
        if (conf.get(WorldDbPool.CONTENT, "").isBlank()) {
            System.err.println(WorldDbPool.CONTENT + " is not in " + args[0]);
            System.exit(2);
        }
        try (WorldDbPool world = new WorldDbPool(conf.db("WorldDatabaseInfo"), "build-world");
             DbPool content = new DbPool(conf.db(WorldDbPool.CONTENT), "build-content")) {
            build(world, content);
        } catch (Exception e) {
            log.error("nothing is built: {}", e.getMessage());
            System.exit(1);
        }
    }

    /** @throws IllegalStateException when part of the world cannot be read, or would read differently afterwards */
    public static void build(WorldDbPool world, DbPool content) throws SQLException {
        Loot loot;
        Items items;
        try (Connection c = world.get()) {
            loot = CmangosLootReader.read(c);
            items = CmangosItemReader.read(c).tidied();
        }
        world.startIsOver();
        List<String> faults = faults(loot, items);
        if (!faults.isEmpty()) {
            throw new IllegalStateException(faults.size() + " faults in the world database: "
                    + String.join("; ", faults.subList(0, Math.min(SHOWN, faults.size()))));
        }
        OwnTables.CONTENT.update(content);
        try (Connection c = content.get()) {
            c.setAutoCommit(false);
            try {
                clear(c);
                writeItems(c, items);
                Map<Key, Integer> tables = tables(c, loot);
                write(c, loot, tables);
                writeDisenchanting(c, items, tables);
                if (!LootReader.read(c).equals(loot)) {
                    throw new IllegalStateException("the loot does not read back as it was");
                }
                List<String> different = items.differences(ItemReader.read(c), SHOWN);
                if (!different.isEmpty()) {
                    throw new IllegalStateException("the items do not read back as they were: " + String.join("; ", different));
                }
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        }
        log.info("content database: {} loot entries", loot.rows());
        log.info("content database: {} items", items.kinds().size());
    }

    /** What our tables refuse, in words that lead to the row. */
    private static List<String> faults(Loot loot, Items items) {
        List<String> out = new ArrayList<>();
        for (LootSource source : LootSource.values()) {
            loot.from(source).forEach((number, entries) -> entries.forEach(row -> {
                String where = "loot of " + source.word() + " " + number;
                if (row.reference() == 0 && !items.kinds().containsKey(row.item())) {
                    out.add(where + " gives item " + row.item() + ", which does not exist");
                } else if (row.reference() != 0 && !loot.from(LootSource.SHARED).containsKey(row.reference())) {
                    out.add(where + " names shared table " + row.reference() + ", which does not exist");
                }
            }));
        }
        Map<Integer, Boolean> property = new HashMap<>();
        for (ItemTemplate t : items.kinds().values()) {
            String item = "item " + t.entry + " ";
            if (t.disenchantId != 0 && !loot.from(LootSource.DISENCHANTING).containsKey(t.disenchantId)) {
                out.add(item + "names disenchanting table " + t.disenchantId + ", which does not exist");
            }
            int list = t.randomProperty != 0 ? t.randomProperty : t.randomSuffix;
            if (list != 0 && !items.randomLists().containsKey(list)) {
                out.add(item + "names random list " + list + ", which does not exist");
            } else if (list != 0 && property.merge(list, t.randomProperty != 0, (a, b) -> a) != (t.randomProperty != 0)) {
                out.add(item + "takes random list " + list + " for the other kind than another item does");
            }
            if (t.pageText != 0 && !items.pages().containsKey(t.pageText)) {
                out.add(item + "names page " + t.pageText + ", which does not exist");
            }
        }
        for (PageText page : items.pages().values()) {
            if (page.nextPage() != 0 && !items.pages().containsKey(page.nextPage())) {
                out.add("page " + page.id() + " goes on at " + page.nextPage() + ", which does not exist");
            }
        }
        return out;
    }

    private static void writeItems(Connection c, Items items) throws SQLException {
        List<ItemTemplate> kinds = items.kinds().values().stream().sorted(Comparator.comparingInt(t -> t.entry)).toList();
        insert(c, "item_kind", "id, " + ItemTables.KIND, kinds.stream().map(ItemTables::kind).toList());
        List<List<Object>> lists = new ArrayList<>();
        Map<Integer, String> listKinds = new TreeMap<>();
        kinds.forEach(t -> {
            if (t.randomProperty != 0 || t.randomSuffix != 0) {
                listKinds.put(t.randomProperty != 0 ? t.randomProperty : t.randomSuffix,
                        t.randomProperty != 0 ? "property" : "suffix");
            }
        });
        listKinds.forEach((id, kind) -> lists.add(List.of(id, kind)));
        insert(c, "random_list", "id, kind", lists);
        List<List<Object>> chances = new ArrayList<>();
        items.randomLists().forEach((id, list) -> list.forEach(one -> chances.add(List.of(id, one.number(), exact(one.percent())))));
        insert(c, "random_list_entry", "random_list_id, number, chance", chances);
        insert(c, "page", "id, text", items.pages().values().stream().map(p -> List.<Object>of(p.id(), p.text())).toList());
        insert(c, "page_next", "page_id, next_page_id", items.pages().values().stream().filter(p -> p.nextPage() != 0)
                .map(p -> List.<Object>of(p.id(), p.nextPage())).toList());
        for (ItemTables.Part part : ItemTables.PARTS) {
            List<List<Object>> rows = new ArrayList<>();
            for (ItemTemplate t : kinds) {
                for (List<Object> values : part.rows().apply(t)) {
                    List<Object> row = new ArrayList<>(List.of(t.entry));
                    row.addAll(values);
                    rows.add(row);
                }
            }
            insert(c, part.table(), "item_kind_id, " + part.columns(), rows);
        }
    }

    private static void writeDisenchanting(Connection c, Items items, Map<Key, Integer> tables) throws SQLException {
        insert(c, "item_kind_disenchant", "item_kind_id, loot_table_id, required_skill", items.kinds().values().stream()
                .filter(t -> t.disenchantId != 0).map(t -> List.<Object>of(t.entry,
                        tables.get(new Key(LootSource.DISENCHANTING, t.disenchantId)), t.requiredDisenchantSkill)).toList());
    }

    private static void insert(Connection c, String table, String columns, List<List<Object>> rows) throws SQLException {
        insert(c, "INSERT INTO " + table + " (" + columns + ") VALUES (" + columns.replaceAll("[^,]+", "?") + ")", rows);
    }

    /** By way of the text, or 0.1 becomes 0.10000000149. */
    private static double exact(float value) {
        return Double.parseDouble(Float.toString(value));
    }

    private static void clear(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            for (String table : List.of("loot_entry_condition", "loot_entry_group", "loot_entry_table", "loot_entry_item",
                    "loot_entry", "item_kind_disenchant", "loot_table", "item_kind", "random_list", "page_next", "page")) {
                st.executeUpdate("DELETE FROM " + table);
            }
        }
    }

    private static void write(Connection c, Loot loot, Map<Key, Integer> ids) throws SQLException {
        Map<String, List<List<Object>>> rows = new HashMap<>();
        INSERTS.keySet().forEach(kind -> rows.put(kind, new ArrayList<>()));
        for (LootSource source : LootSource.values()) {
            loot.from(source).forEach((number, entries) -> {
                int id = ids.get(new Key(source, number));
                for (int i = 0; i < entries.size(); i++) {
                    entry(id, i + 1, entries.get(i), ids, rows);
                }
            });
        }
        for (String kind : List.of("entry", "item", "table", "group", "condition")) {
            insert(c, INSERTS.get(kind), rows.get(kind));
        }
    }

    private static void entry(int table, int position, LootRow row, Map<Key, Integer> ids,
                              Map<String, List<List<Object>>> rows) {
        boolean nested = row.reference() != 0;
        rows.get("entry").add(List.of(table, position, nested ? "table" : "item", exact(row.chance()), row.needsQuest() ? 1 : 0));
        if (nested) {
            rows.get("table").add(List.of(table, position, ids.get(new Key(LootSource.SHARED, row.reference())),
                    row.maxCount()));
        } else {
            rows.get("item").add(List.of(table, position, row.item(), row.minCount(), row.maxCount()));
        }
        if (row.group() != 0) {
            rows.get("group").add(List.of(table, position, row.group()));
        }
        if (row.condition() != 0) {
            rows.get("condition").add(List.of(table, position, row.condition()));
        }
    }

    private static Map<Key, Integer> tables(Connection c, Loot loot) throws SQLException {
        Set<Key> keys = new LinkedHashSet<>();
        for (LootSource source : LootSource.values()) {
            loot.from(source).keySet().stream().sorted().forEach(number -> keys.add(new Key(source, number)));
        }
        Map<Key, Integer> ids = new HashMap<>();
        List<List<Object>> rows = new ArrayList<>();
        for (Key key : keys) {
            ids.put(key, ids.size() + 1);
            rows.add(List.of(ids.size(), key.source().word(), key.number()));
        }
        insert(c, "INSERT INTO loot_table (id, source, source_number) VALUES (?, ?, ?)", rows);
        return ids;
    }

    private static void insert(Connection c, String sql, List<List<Object>> rows) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int r = 0; r < rows.size(); r++) {
                for (int i = 0; i < rows.get(r).size(); i++) {
                    ps.setObject(i + 1, rows.get(r).get(i));
                }
                ps.addBatch();
                if ((r + 1) % BATCH == 0 || r + 1 == rows.size()) {
                    ps.executeBatch();
                }
            }
        }
    }
}
