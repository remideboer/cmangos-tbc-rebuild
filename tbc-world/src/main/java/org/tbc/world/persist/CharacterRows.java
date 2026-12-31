package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Deletes characters, and knows which numbers are free. All that is only of the character goes with its row in
 * {@code owner}, by the foreign keys. docs/adr/0013-delete-a-character-by-cascade.md
 *
 * <p>Works with: {@link CharacterStore} (its only caller).
 */
final class CharacterRows {
    private static final Logger log = LoggerFactory.getLogger(CharacterRows.class);
    private static final String DELETE = "DELETE FROM owner WHERE kind = 'character' AND id = ?";

    private CharacterRows() {}

    static int firstFree(Connection c) throws SQLException {
        return (int) next(c, "owner");
    }

    static long firstFreeItem(Connection c) throws SQLException {
        return next(c, "item");
    }

    private static long next(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT MAX(id) FROM " + table)) {
            return rs.next() ? Math.max(1, rs.getLong(1) + 1) : 1;
        }
    }

    /** The database cannot refuse an item that is nowhere. Nobody sees it any more, so say it. */
    static List<Integer> itemsWithoutPlace(Connection c) throws SQLException {
        List<Integer> lost = new ArrayList<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT i.id FROM item i "
                + "LEFT JOIN item_carried a ON a.item_id = i.id LEFT JOIN item_in_bag b ON b.item_id = i.id "
                + "LEFT JOIN mail_item m ON m.item_id = i.id LEFT JOIN auction s ON s.item_id = i.id "
                + "WHERE COALESCE(a.item_id, b.item_id, m.item_id, s.item_id) IS NULL ORDER BY i.id")) {
            while (rs.next()) {
                lost.add(rs.getInt(1));
            }
        }
        if (!lost.isEmpty()) {
            log.error("{} items are nowhere, neither with their owner nor in the post nor for sale: {}", lost.size(),
                    lost);
        }
        return lost;
    }

    /** Refused for a character of another account: the number comes from the client. */
    static CharacterStore.Deletion deleteOf(DbPool chars, int accountId, int guid) throws SQLException {
        try (Connection c = chars.get()) {
            if (!CharacterLoadPersist.exists(c, accountId, guid)) {
                return CharacterStore.Deletion.FAILED;
            }
            delete(c, guid);
            return CharacterStore.Deletion.DONE;
        }
    }

    private static void delete(Connection c, int guid) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(DELETE)) {
            ps.setInt(1, guid);
            ps.executeUpdate();
        }
    }

    /** Characters that were archived before {@code cutoffMs}. */
    static void deleteExpired(DbPool chars, long cutoffMs) throws SQLException {
        try (Connection c = chars.get()) {
            List<Integer> expired = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT character_id FROM archived_character WHERE deleted_at < ?")) {
                ps.setLong(1, cutoffMs);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        expired.add(rs.getInt(1));
                    }
                }
            }
            for (int guid : expired) {
                delete(c, guid);
            }
        }
    }
}
