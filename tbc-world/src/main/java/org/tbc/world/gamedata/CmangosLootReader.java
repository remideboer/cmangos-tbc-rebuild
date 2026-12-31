package org.tbc.world.gamedata;

import org.tbc.world.content.LootRow;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Loot as CMaNGOS writes it: ten tables with one layout, a chance below zero for a quest item, and a count below zero
 * for the number of a shared table.
 *
 * <p>Changes when: CMaNGOS changes that layout. Goes when all content is in tables of our own (ADR-0016).
 * <p>Works with: {@link Loot} (what it makes), {@link GameTable} (runs the queries).
 */
public final class CmangosLootReader {
    private record Line(int number, LootRow row) {
    }

    private CmangosLootReader() {
    }

    public static Loot read(Connection c) {
        Loot out = new Loot();
        for (LootSource source : LootSource.values()) {
            GameTable.rows(c, "loot, " + source.word(), "SELECT entry, item, ChanceOrQuestChance, groupid, mincountOrRef, "
                    + "maxcount, condition_id FROM " + source.cmangosTable, CmangosLootReader::line)
                    .forEach(line -> out.add(source, line.number(), line.row()));
        }
        return out;
    }

    private static Line line(ResultSet rs) throws SQLException {
        float chance = rs.getFloat(3);
        int min = rs.getInt(5);
        // Beside a reference the item only keeps the key of the row apart.
        return new Line(rs.getInt(1), new LootRow(min < 0 ? 0 : rs.getInt(2), Math.abs(chance), Math.max(0, min),
                Math.max(min, rs.getInt(6)), chance < 0f, rs.getInt(4), Math.max(0, -min), rs.getInt(7)));
    }
}
