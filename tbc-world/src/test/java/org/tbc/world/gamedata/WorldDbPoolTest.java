package org.tbc.world.gamedata;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ADR-0006: a query that fails while the server starts stops the start, even when its reader goes on. */
class WorldDbPoolTest {
    private final WorldDbPool pool = new WorldDbPool("jdbc:h2:mem:watched_" + UUID.randomUUID()
            + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "watched");

    /** As the readers do: go on without the rows. */
    private void read(String sql, String column) {
        try (Connection c = pool.get(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rs.getInt(column);
            }
        } catch (SQLException e) {
            // the reader forgets it
        }
    }

    private void run(String sql) throws SQLException {
        try (Connection c = pool.get(); Statement st = c.createStatement()) {
            st.execute(sql);
        }
    }

    @Test
    void allFailuresOfAStartShouldBeReportedTogether() throws Exception {
        run("CREATE TABLE quest_template (entry INT, title VARCHAR(20))");
        run("INSERT INTO quest_template VALUES (1, 'A quest')");
        read("SELECT entry FROM npc_vendor", "entry");
        read("SELECT nothing FROM quest_template", "nothing");
        read("SELECT * FROM quest_template", "reward");
        read("SELECT title FROM quest_template", "title");

        String report = assertThrows(IllegalStateException.class, pool::startIsOver).getMessage();

        assertTrue(report.contains("that failed: 4"), report);
        assertTrue(report.contains("in: SELECT entry FROM npc_vendor"), report);
        assertTrue(report.contains("in: SELECT nothing FROM quest_template"), report);
        assertTrue(report.contains("in: SELECT * FROM quest_template"), report);
        assertTrue(report.contains("in: SELECT title FROM quest_template"), report);
    }

    @Test
    void anAbsenceThatWasChosenShouldNotStopTheStart() throws Exception {
        run("CREATE TABLE quest_template (entry INT)");
        read("SELECT entry, RewFactionFlags FROM quest_template", "entry");
        read("SELECT Id FROM spell_group_spell", "Id");

        assertDoesNotThrow(pool::startIsOver);
    }

    @Test
    void anotherErrorAboutAChosenNameShouldStopTheStart() throws Exception {
        run("CREATE TABLE quest_template (RewFactionFlags VARCHAR(9))");
        run("INSERT INTO quest_template VALUES ('many')");
        read("SELECT RewFactionFlags FROM quest_template", "RewFactionFlags");

        assertThrows(IllegalStateException.class, pool::startIsOver);
    }

    @Test
    void aLongQueryShouldBeCutInTheReport() {
        read("SELECT " + "entry, ".repeat(60) + "entry FROM npc_vendor", "entry");

        String report = assertThrows(IllegalStateException.class, pool::startIsOver).getMessage();

        assertTrue(report.endsWith("..."), report);
    }

    @Test
    void aFailureAfterTheStartShouldNotBeKept() throws Exception {
        pool.startIsOver();
        read("SELECT entry FROM npc_vendor", "entry");

        assertDoesNotThrow(pool::startIsOver);
        try (Connection c = pool.get()) {
            assertFalse(java.lang.reflect.Proxy.isProxyClass(c.getClass())
                    && java.lang.reflect.Proxy.getInvocationHandler(c).getClass().getName().contains("FailedQueries"));
        }
    }

    @Test
    void aDatabaseThatCannotBeReachedShouldStopTheStart() {
        pool.close();
        assertThrows(SQLException.class, pool::get);

        String report = assertThrows(IllegalStateException.class, pool::startIsOver).getMessage();

        assertTrue(report.contains("a connection to the world database"), report);
    }

    @Test
    void theSameFailureShouldBeReportedOnce() {
        read("SELECT entry FROM npc_vendor", "entry");
        read("SELECT entry FROM npc_vendor", "entry");

        String report = assertThrows(IllegalStateException.class, pool::startIsOver).getMessage();

        assertEquals(2, report.lines().count(), report);
    }
}
