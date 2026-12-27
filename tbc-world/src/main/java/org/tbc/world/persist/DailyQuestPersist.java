package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.ZoneId;

import org.tbc.world.content.QuestDay;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/**
 * The daily quests that a character did today ({@code character_daily_quest}). With the day beside them, a server that
 * was off at the reset does not keep them closed. The table appears with the first daily quest.
 */
final class DailyQuestPersist {
    private DailyQuestPersist() {}

    static void write(Connection c, Player p) throws SQLException {
        if (!hasTable(c)) {
            if (p.dailyQuestDone.isEmpty()) {
                return;
            }
            // CREATE TABLE commits the open save in MySQL, so only when it is really missing.
            try (Statement st = c.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS character_daily_quest (guid INT NOT NULL, quest INT NOT NULL, "
                        + "quest_day INT NOT NULL, PRIMARY KEY (guid, quest))");
            }
        }
        try (PreparedStatement del = c.prepareStatement("DELETE FROM character_daily_quest WHERE guid = ?")) {
            del.setInt(1, Guid.low(p.guid));
            del.executeUpdate();
        }
        try (PreparedStatement ins = c.prepareStatement(
                "INSERT INTO character_daily_quest (guid, quest, quest_day) VALUES (?, ?, ?)")) {
            for (int quest : p.dailyQuestDone) {
                ins.setInt(1, Guid.low(p.guid));
                ins.setInt(2, quest);
                ins.setLong(3, today());
                ins.addBatch();
            }
            ins.executeBatch();
        }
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

    private static boolean hasTable(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1 FROM character_daily_quest WHERE guid = 0")) {
            return true;
        } catch (SQLException missing) {
            return false;
        }
    }
}
