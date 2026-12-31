package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.world.content.LootRow;
import org.tbc.world.gamedata.CmangosLootReader;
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
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fills the content database from the world database of CMaNGOS, as often as wanted. It only reads the world. All or
 * nothing: it is one transaction, which only counts when the server would read the same from both.
 *
 * <p>Run it with {@code java -cp tbc-world.jar org.tbc.world.persist.ContentBuilder <conf file>}; see
 * docs/content-database.md.
 *
 * <p>Changes when: another subject of the content gets tables of our own (ADR-0016).
 * <p>Works with: {@link CmangosLootReader} (the source), {@link LootReader} (reads back what was written),
 * {@link OwnTables} (makes the tables).
 */
public final class ContentBuilder {
    private static final Logger log = LoggerFactory.getLogger(ContentBuilder.class);
    private static final int BATCH = 5000;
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
    public static Loot build(WorldDbPool world, DbPool content) throws SQLException {
        OwnTables.CONTENT.update(content);
        Loot loot;
        try (Connection c = world.get()) {
            loot = CmangosLootReader.read(c);
        }
        world.startIsOver();
        try (Connection c = content.get()) {
            c.setAutoCommit(false);
            try {
                clear(c);
                write(c, loot);
                if (!LootReader.read(c).equals(loot)) {
                    throw new IllegalStateException("the loot does not read back as it was");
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
        return loot;
    }

    private static void clear(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            for (String table : List.of("loot_entry_condition", "loot_entry_group", "loot_entry_table", "loot_entry_item",
                    "loot_entry", "loot_table")) {
                st.executeUpdate("DELETE FROM " + table);
            }
        }
    }

    private static void write(Connection c, Loot loot) throws SQLException {
        Map<Key, Integer> ids = tables(c, loot);
        Map<String, List<List<Object>>> rows = new HashMap<>();
        INSERTS.keySet().forEach(kind -> rows.put(kind, new ArrayList<>()));
        for (LootSource source : LootSource.values()) {
            loot.from(source).forEach((number, entries) -> {
                int id = ids.get(new Key(source, number));
                for (int i = 0; i < entries.size(); i++) {
                    entry(id, i + 1, entries.get(i), ids, source.word() + " " + number, rows);
                }
            });
        }
        for (String kind : List.of("entry", "item", "table", "group", "condition")) {
            insert(c, INSERTS.get(kind), rows.get(kind));
        }
    }

    private static void entry(int table, int position, LootRow row, Map<Key, Integer> ids, String where,
                              Map<String, List<List<Object>>> rows) {
        boolean nested = row.reference() != 0;
        // By way of the text, or 0.1 becomes 0.10000000149.
        double chance = Double.parseDouble(Float.toString(row.chance()));
        rows.get("entry").add(List.of(table, position, nested ? "table" : "item", chance, row.needsQuest() ? 1 : 0));
        if (nested) {
            Integer other = ids.get(new Key(LootSource.SHARED, row.reference()));
            if (other == null) {
                throw new IllegalStateException("loot of " + where + " names shared table " + row.reference()
                        + ", which does not exist");
            }
            rows.get("table").add(List.of(table, position, other, row.maxCount()));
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
