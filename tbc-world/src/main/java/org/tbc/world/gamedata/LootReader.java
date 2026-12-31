package org.tbc.world.gamedata;

import org.tbc.world.content.LootRow;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;

/**
 * Loot from the content database, {@code db/content/0001_loot.sql}.
 *
 * <p>Changes when: those tables change.
 * <p>Works with: {@link Loot} (what it makes), {@link GameTable} (runs the query), {@code ContentBuilder} (fills the
 * tables).
 */
public final class LootReader {
    private record Line(LootSource source, int number, LootRow row) {
    }

    private LootReader() {
    }

    public static Loot read(Connection c) {
        Loot out = new Loot();
        GameTable.rows(c, "loot", "SELECT t.source, t.source_number, i.item_kind_id, e.chance, i.min_count, "
                + "COALESCE(i.max_count, n.times), e.for_quest, g.choice_group, s.source_number, q.condition_id "
                + "FROM loot_table t JOIN loot_entry e ON e.loot_table_id = t.id "
                + "LEFT JOIN loot_entry_item i ON i.loot_table_id = e.loot_table_id AND i.position = e.position "
                + "LEFT JOIN loot_entry_table n ON n.loot_table_id = e.loot_table_id AND n.position = e.position "
                + "LEFT JOIN loot_table s ON s.id = n.nested_table_id "
                + "LEFT JOIN loot_entry_group g ON g.loot_table_id = e.loot_table_id AND g.position = e.position "
                + "LEFT JOIN loot_entry_condition q ON q.loot_table_id = e.loot_table_id AND q.position = e.position "
                + "ORDER BY e.loot_table_id, e.position", LootReader::line)
                .forEach(line -> out.add(line.source(), line.number(), line.row()));
        return out;
    }

    /** No row in one of the joined tables reads as 0, which is how {@link LootRow} says none. */
    private static Line line(ResultSet rs) throws SQLException {
        return new Line(LootSource.valueOf(rs.getString(1).toUpperCase(Locale.ROOT)), rs.getInt(2),
                new LootRow(rs.getInt(3), rs.getFloat(4), rs.getInt(5), rs.getInt(6), rs.getInt(7) != 0, rs.getInt(8),
                        rs.getInt(9), rs.getInt(10)));
    }
}
