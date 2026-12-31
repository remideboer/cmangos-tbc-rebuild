package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Writes rows that may be there already, in one statement per row: a new row is inserted, an old one gets the new
 * values and stays the same row. So rows that belong to it, by a foreign key with a cascade, stay too; a DELETE with an
 * INSERT after it would take them along.
 *
 * <p>Only for a table whose primary key is its only unique key: MySQL would also update the row of somebody else that
 * collides on another one.
 */
record Upsert(String table, List<String> columns) {
    static Upsert of(String table, String... columns) {
        return new Upsert(table, List.of(columns));
    }

    String sql() {
        return "INSERT INTO " + table + " (" + String.join(",", columns) + ") VALUES (?"
                + ",?".repeat(columns.size() - 1) + ") ON DUPLICATE KEY UPDATE "
                + columns.stream().map(c -> c + "=VALUES(" + c + ")").collect(Collectors.joining(","));
    }

    /** {@code rows} have their values in the order of the columns. */
    void write(Connection c, Collection<List<Object>> rows) throws SQLException {
        if (rows.isEmpty()) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement(sql())) {
            for (List<Object> row : rows) {
                for (int i = 0; i < row.size(); i++) {
                    ps.setObject(i + 1, row.get(i));
                }
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    void write(Connection c, List<Object> row) throws SQLException {
        write(c, (Collection<List<Object>>) List.of(row));
    }
}
