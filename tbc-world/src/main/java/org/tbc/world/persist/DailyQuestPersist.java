package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.tbc.world.content.QuestDay;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/**
 * The daily quests that a character did today ({@code character_daily_quest}). With the day beside them, a server that
 * was off at the reset does not keep them closed. The table appears with the first daily quest.
 */
final class DailyQuestPersist {
    private static final SavedRows.Table DONE =
            SavedRows.Table.of("character_daily_quest", 1, "quest", "quest_day");

    private DailyQuestPersist() {}

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        int guid = Guid.low(p.guid);
        if (!saved.knows(guid, DONE.name()) && !hasTable(c)) {
            if (p.dailyQuestDone.isEmpty()) {
                return;
            }
            // CREATE TABLE commits the open save in MySQL, so only when it is really missing.
            try (Statement st = c.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS character_daily_quest (guid INT NOT NULL, quest INT NOT NULL, "
                        + "quest_day INT NOT NULL, PRIMARY KEY (guid, quest))");
            }
        }
        long today = today();
        List<List<Object>> rows = new ArrayList<>();
        for (int quest : p.dailyQuestDone) {
            rows.add(List.of(quest, today));
        }
        saved.write(c, DONE, guid, rows);
    }

    static void load(Connection c, Player p) throws SQLException {
        if (!hasTable(c)) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT quest FROM character_daily_quest WHERE guid = ? AND quest_day = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            ps.setLong(2, today());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    p.dailyQuestDone.add(rs.getInt(1));
                }
            }
        }
    }

    private static long today() {
        return QuestDay.of(System.currentTimeMillis(), ZoneId.systemDefault());
    }

    private static boolean hasTable(Connection c) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1 FROM character_daily_quest WHERE guid = 0")) {
            return true;
        } catch (SQLException e) {
            if (!MissingTable.is(e)) {
                throw e;
            }
            return false;
        }
    }
}
