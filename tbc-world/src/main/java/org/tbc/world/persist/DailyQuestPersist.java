package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.tbc.world.content.QuestDay;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/**
 * The daily quests that a character did today ({@code character_daily_quest}). With the day beside them, a server that
 * was off at the reset does not keep them closed.
 */
final class DailyQuestPersist {
    private static final SavedRows.Table DONE =
            SavedRows.Table.of("character_daily_quest", 1, "quest_id", "quest_day");

    private DailyQuestPersist() {}

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        int guid = Guid.low(p.guid);
        long today = today();
        List<List<Object>> rows = new ArrayList<>();
        for (int quest : p.dailyQuestDone) {
            rows.add(List.of(quest, today));
        }
        saved.write(c, DONE, guid, rows);
    }

    static void load(Connection c, Player p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT quest_id FROM character_daily_quest WHERE character_id = ? AND quest_day = ?")) {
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
}
