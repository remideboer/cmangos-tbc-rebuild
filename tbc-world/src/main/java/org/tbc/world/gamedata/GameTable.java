package org.tbc.world.gamedata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs one query on the world database and makes a record of every row.
 *
 * <p>Changes when: it is decided anew what happens after a query that fails.
 * <p>Works with: the readers of this package (they give the query and the shape of a row).
 */
final class GameTable {
    private static final Logger log = LoggerFactory.getLogger(GameTable.class);

    interface Row<T> {
        T read(ResultSet rs) throws SQLException;
    }

    private GameTable() {
    }

    /** Empty after a query that fails: the rules that need these rows then do nothing. */
    static <T> List<T> rows(Connection c, String what, String sql, Row<T> row) {
        List<T> out = new ArrayList<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                out.add(row.read(rs));
            }
            return out;
        } catch (SQLException e) {
            log.warn("{} not loaded: {}", what, e.getMessage());
            return List.of();
        }
    }

    /**
     * Whole numbers in the world database are unsigned. {@code getInt} throws from 2147483648 up, which is a normal
     * value for a word of flags; the low 32 bits are what the rest of the server works with.
     */
    static int bits(ResultSet rs, String column) throws SQLException {
        return (int) rs.getLong(column);
    }

    /** All 64 bits of an unsigned bigint, for which {@code getLong} throws. */
    static long mask(ResultSet rs, String column) throws SQLException {
        java.math.BigDecimal value = rs.getBigDecimal(column);
        return value == null ? 0L : value.longValue();
    }
}
