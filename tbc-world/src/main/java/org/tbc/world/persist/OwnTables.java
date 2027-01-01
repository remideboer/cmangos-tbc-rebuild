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
 * Brings the tables of this server up to date, before anything else uses them. Every database has
 * its own numbered files under {@code resources/db}, and remembers in {@code own_tables_version} which it has had.
 * docs/adr/0005-own-tables-in-numbered-sql-files.md
 *
 * <p>Changes when: a file is added. A file that was in a release never changes.
 * <p>Works with: {@link SqlScript} (the statements of a file), {@link CharacterStore} and {@link ContentBuilder}
 * (start it).
 */
public final class OwnTables {
    private static final Logger log = LoggerFactory.getLogger(OwnTables.class);
    private static final String COLUMN_EXISTS = "42S21";
    /** ER_BINLOG_CREATE_ROUTINE_NEED_SUPER: with a binary log only root may make a trigger. */
    private static final int NO_TRIGGERS = 1419;
    /** What happened in the game: the characters and what is theirs. */
    public static final OwnTables GAME = new OwnTables("game", List.of("0001_tables.sql", "0002_guards.sql"));
    /** What the world is; built again at any moment by {@link ContentBuilder}. */
    static final OwnTables CONTENT = new OwnTables("content", List.of("0001_loot.sql", "0002_items.sql"));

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
            refuseCmangos(c);
            int done = version(c);
            for (String file : files) {
                int number = number(file);
                if (number > done) {
                    try {
                        run(c, file);
                    } catch (SQLException e) {
                        if (e.getErrorCode() != NO_TRIGGERS) {
                            throw e;
                        }
                        log.warn("{} database: {} waits, nothing guards against a slip in a DELETE by hand. MySQL "
                                + "wants SET PERSIST log_bin_trust_function_creators = 1 from its root user first",
                                database, file);
                        return;
                    }
                    remember(c, number, file);
                    log.info("{} database: applied {}", database, file);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("the " + database + " database cannot be brought up to date: " + e.getMessage(), e);
        }
    }

    /** Making our tables beside the old ones would look as if all characters are gone. */
    private void refuseCmangos(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT 1 FROM characters LIMIT 1")) {
            throw new SQLException("it still has the tables of CMaNGOS. Convert it into a new database, see "
                    + "docs/game-database.md");
        } catch (SQLException e) {
            if (!MissingTable.is(e)) {
                throw e;
            }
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
                        throw new SQLException(file + ": " + e.getMessage(), e.getSQLState(), e.getErrorCode(), e);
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
