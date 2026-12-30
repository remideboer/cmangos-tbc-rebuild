package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Brings the tables that this server adds to a database up to date, before anything else uses them. Every database has
 * its own numbered files under {@code resources/db}, and remembers in {@code own_tables_version} which it has had.
 * docs/adr/0005-own-tables-in-numbered-sql-files.md
 *
 * <p>Changes when: a file is added. A file that was in a release never changes.
 * <p>Works with: {@link SqlScript} (the statements of a file), {@link CharacterStore} (starts it).
 */
public final class OwnTables {
    private static final Logger log = LoggerFactory.getLogger(OwnTables.class);
    private static final String COLUMN_EXISTS = "42S21";
    public static final OwnTables CHARACTERS = new OwnTables("characters", List.of("0001_tables_of_this_server.sql"));

    private final String database;
    private final List<String> files;

    OwnTables(String database, List<String> files) {
        this.database = database;
        this.files = files;
    }

    List<String> files() {
        return files;
    }

    /** Without these tables every save would fail, so a file that goes wrong stops the server. */
    public void update(DbPool pool) {
        try (Connection c = pool.get()) {
            int done = version(c);
            for (String file : files) {
                int number = number(file);
                if (number > done) {
                    run(c, file);
                    remember(c, number, file);
                    log.info("{} database: applied {}", database, file);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("the " + database + " database cannot be brought up to date: " + e.getMessage(), e);
        }
    }

    private static int version(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS own_tables_version (version INT NOT NULL PRIMARY KEY, "
                    + "file VARCHAR(100) NOT NULL)");
            try (ResultSet rs = st.executeQuery("SELECT MAX(version) FROM own_tables_version")) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    static int number(String file) {
        return Integer.parseInt(file.substring(0, file.indexOf('_')));
    }

    private void run(Connection c, String file) throws SQLException {
        try (Statement st = c.createStatement()) {
            for (String sql : SqlScript.statements(text(file))) {
                try {
                    st.execute(sql);
                } catch (SQLException e) {
                    // MySQL has no ADD COLUMN IF NOT EXISTS.
                    if (!COLUMN_EXISTS.equals(e.getSQLState())) {
                        throw new SQLException(file + ": " + e.getMessage(), e.getSQLState(), e);
                    }
                }
            }
        }
    }

    private static void remember(Connection c, int number, String file) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO own_tables_version (version, file) VALUES (?, ?)")) {
            ps.setInt(1, number);
            ps.setString(2, file);
            ps.executeUpdate();
        }
    }

    private String text(String file) {
        String path = "/db/" + database + "/" + file;
        try (InputStream in = OwnTables.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException(path + " is missing from the server");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
