package org.tbc.world.gamedata;

import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.PageText;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Items from the content database, {@code db/content/0002_items.sql}.
 *
 * <p>Changes when: those tables change in a way that {@link ItemTables} does not cover.
 * <p>Works with: {@link Items} (what it makes), {@link ItemTables} (what is where), {@link GameTable} (runs the queries),
 * {@code ContentBuilder} (fills the tables).
 */
public final class ItemReader {
    private ItemReader() {
    }

    public static Items read(Connection c) {
        Map<Integer, ItemTemplate> kinds = new HashMap<>();
        GameTable.rows(c, "items", "SELECT id, " + ItemTables.KIND + " FROM item_kind", ItemTables::kind)
                .forEach(t -> kinds.put(t.entry, t));
        for (ItemTables.Part part : ItemTables.PARTS) {
            if (part.reading() != null) {
                into(c, kinds, part.table(), "SELECT item_kind_id, " + part.columns() + " FROM " + part.table(), part.reading());
            }
        }
        into(c, kinds, "what an item becomes when disenchanted", "SELECT d.item_kind_id, t.source_number, d.required_skill "
                + "FROM item_kind_disenchant d JOIN loot_table t ON t.id = d.loot_table_id", (t, rs) -> {
                    t.disenchantId = rs.getInt(2);
                    t.requiredDisenchantSkill = rs.getInt(3);
                });
        into(c, kinds, "which random properties an item can have", "SELECT r.item_kind_id, l.id, l.kind "
                + "FROM item_kind_random r JOIN random_list l ON l.id = r.random_list_id", (t, rs) -> {
                    boolean property = "property".equals(rs.getString(3));
                    t.randomProperty = property ? rs.getInt(2) : 0;
                    t.randomSuffix = property ? 0 : rs.getInt(2);
                });
        return new Items(kinds, randomLists(c), pages(c));
    }

    private static void into(Connection c, Map<Integer, ItemTemplate> kinds, String what, String sql, ItemTables.Reading reading) {
        GameTable.rows(c, what, sql, rs -> {
            reading.take(kinds.get(rs.getInt(1)), rs);
            return null;
        });
    }

    private static Map<Integer, List<Items.Chance>> randomLists(Connection c) {
        Map<Integer, List<Items.Chance>> out = new HashMap<>();
        GameTable.rows(c, "random properties", "SELECT random_list_id, number, chance FROM random_list_entry "
                + "ORDER BY random_list_id, number", rs -> out.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                .add(new Items.Chance(rs.getInt(2), rs.getFloat(3))));
        return out;
    }

    private static Map<Integer, PageText> pages(Connection c) {
        Map<Integer, PageText> out = new HashMap<>();
        // No next page reads as 0, which is how PageText says none.
        GameTable.rows(c, "pages of books", "SELECT p.id, p.text, n.next_page_id FROM page p LEFT JOIN page_next n "
                + "ON n.page_id = p.id", rs -> out.put(rs.getInt(1), new PageText(rs.getInt(1), rs.getString(2), rs.getInt(3))));
        return out;
    }
}
