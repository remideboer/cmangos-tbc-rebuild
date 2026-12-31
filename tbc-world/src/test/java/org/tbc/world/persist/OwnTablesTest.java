package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The tables of this server are there before the first save, and no file is left out. */
public class OwnTablesTest {
    private static DbPool database() {
        return new DbPool("jdbc:h2:mem:own_" + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1",
                "sa", "", "own-tables");
    }

    private static void run(DbPool pool, String... sql) throws SQLException {
        try (Connection c = pool.get(); Statement st = c.createStatement()) {
            for (String s : sql) {
                st.execute(s);
            }
        }
    }

    private static List<String> column(DbPool pool, String sql) throws SQLException {
        List<String> out = new ArrayList<>();
        try (Connection c = pool.get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                out.add(rs.getString(1));
            }
        }
        return out;
    }

    @Test
    void updateWhenTheDatabaseIsNewShouldMakeEveryTableOnce() throws SQLException {
        try (DbPool pool = database()) {
            GameDb.create(pool);
            OwnTables.GAME.update(pool);
            assertEquals(List.of("0"), column(pool, "SELECT COUNT(*) FROM player_character"));
            assertEquals(List.of("auction_house", "post_office"), column(pool, "SELECT kind FROM owner ORDER BY kind"));
        }
    }

    /** docs/adr/0011-no-null-columns.md */
    @Test
    void noColumnMayBeNull() throws SQLException {
        try (DbPool pool = database()) {
            GameDb.create(pool);
            assertEquals(List.of(), column(pool, "SELECT CONCAT(table_name, '.', column_name) FROM "
                    + "information_schema.columns WHERE table_schema = 'PUBLIC' AND is_nullable = 'YES'"));
        }
    }

    @Test
    void updateWhenAFileGoesWrongShouldStopTheServerAndTryThatFileAgain() throws SQLException {
        OwnTables broken = new OwnTables("test", List.of("0001_good.sql", "0002_broken.sql"));
        try (DbPool pool = database()) {
            String message = assertThrows(IllegalStateException.class, () -> broken.update(pool)).getMessage();
            assertTrue(message.contains("test database") && message.contains("0002_broken.sql"), message);
            assertEquals(List.of("1"), column(pool, "SELECT version FROM own_tables_version"));
            run(pool, "CREATE TABLE made_by_hand (id INT)");
            broken.update(pool);
            assertEquals(List.of("1", "2"), column(pool, "SELECT version FROM own_tables_version ORDER BY version"));
        }
    }

    /** What MySQL answers to CREATE TRIGGER when it keeps a binary log and the user is not root. */
    public static void noTriggers() throws SQLException {
        throw new SQLException("You do not have the SUPER privilege and binary logging is enabled", "HY000", 1419);
    }

    /** TP-SL34-1263 */
    @Test
    void updateWhenMySqlAllowsNoTriggersShouldStartWithoutAndTryAgainNextTime() throws SQLException {
        OwnTables guarded = new OwnTables("test", List.of("0001_good.sql", "0003_guards.sql"));
        try (DbPool pool = database()) {
            run(pool, "CREATE ALIAS MAKE_TRIGGER FOR '" + OwnTablesTest.class.getName() + ".noTriggers'");
            guarded.update(pool);
            assertEquals(List.of("1"), column(pool, "SELECT version FROM own_tables_version"));
            run(pool, "DROP ALIAS MAKE_TRIGGER", "CREATE ALIAS MAKE_TRIGGER FOR 'java.lang.System.gc'");
            guarded.update(pool);
            assertEquals(List.of("1", "3"), column(pool, "SELECT version FROM own_tables_version ORDER BY version"));
        }
    }

    @Test
    void updateWhenAFileIsNotInTheServerShouldSaySo() {
        try (DbPool pool = database()) {
            OwnTables lost = new OwnTables("test", List.of("0001_nowhere.sql"));
            assertTrue(assertThrows(IllegalStateException.class, () -> lost.update(pool)).getMessage()
                    .contains("/db/test/0001_nowhere.sql"));
        }
    }

    /** A file that nobody lists would never run, and two files with one number would lose one of them. */
    @Test
    void filesShouldBeListedAndNumberedWithoutGaps() throws Exception {
        Path dir = Path.of(OwnTables.class.getResource("/db/game").toURI());
        List<String> files;
        try (var found = Files.list(dir)) {
            files = found.map(f -> f.getFileName().toString()).sorted().toList();
        }
        assertEquals(files, OwnTables.GAME.files());
        for (int i = 0; i < files.size(); i++) {
            assertEquals(i + 1, OwnTables.number(files.get(i)));
        }
    }

    @Test
    void statementsWhenATriggerHasSemicolonsShouldKeepItWhole() {
        assertEquals(List.of("CREATE TABLE a (\n  id INT\n)", "CREATE TRIGGER t BEFORE DELETE ON a FOR EACH ROW BEGIN\n  SET @x = 1;\nEND",
                "DROP TABLE a"), SqlScript.statements("""
                -- a comment; with a semicolon
                CREATE TABLE a (
                  id INT
                );

                DELIMITER $$
                CREATE TRIGGER t BEFORE DELETE ON a FOR EACH ROW BEGIN
                  SET @x = 1;
                END$$
                DELIMITER ;
                DROP TABLE a;
                """));
        assertThrows(IllegalArgumentException.class, () -> SqlScript.statements("SELECT 1"));
    }
}
