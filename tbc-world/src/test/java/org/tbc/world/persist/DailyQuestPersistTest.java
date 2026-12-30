package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

/** TP-SL34-826: a daily quest stays done after logging in again, until the next day. Honor stays too. */
class DailyQuestPersistTest {
    private static final int DAILY = 11_000;

    private static Connection database() throws SQLException {
        return DriverManager.getConnection(url(), "sa", "");
    }

    private static String url() {
        return "jdbc:h2:mem:daily_" + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL";
    }

    private final SavedRows saved = new SavedRows();

    private static Player player() {
        Player p = new Player();
        p.guid = 12;
        return p;
    }

    @Test
    void doneTodayStaysDoneAndYesterdayDoesNotCount() throws Exception {
        try (DbPool chars = new DbPool(url(), "sa", "", "daily-test"); Connection c = chars.get();
             Statement st = c.createStatement()) {
            OwnTables.CHARACTERS.update(chars);
            Player p = player();
            DailyQuestPersist.write(c, p, saved);
            Player fresh = player();
            DailyQuestPersist.load(c, fresh);
            assertEquals(Set.of(), fresh.dailyQuestDone);

            p.dailyQuestDone.add(DAILY);
            DailyQuestPersist.write(c, p, saved);
            DailyQuestPersist.load(c, fresh);
            assertEquals(Set.of(DAILY), fresh.dailyQuestDone);

            st.executeUpdate("UPDATE character_daily_quest SET quest_day = quest_day - 1");
            Player nextDay = player();
            DailyQuestPersist.load(c, nextDay);
            assertEquals(Set.of(), nextDay.dailyQuestDone);
            DailyQuestPersist.write(c, nextDay, saved);
            assertEquals(false, st.executeQuery("SELECT 1 FROM character_daily_quest").next());
        }
    }

    @Test
    void honorStays() throws Exception {
        try (Connection c = database(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE characters (guid INT PRIMARY KEY, totalHonorPoints INT DEFAULT 0 NOT NULL)");
            st.execute("INSERT INTO characters (guid) VALUES (12)");
            Player p = player();
            HonorPersist.write(c, p);
            p.honorPoints = 340;
            HonorPersist.write(c, p);
            Player again = player();
            HonorPersist.load(c, again);
            assertEquals(340, again.honorPoints);
            assertEquals(340, again.getInt(UpdateFields.PLAYER_FIELD_HONOR_CURRENCY));
        }
    }
}
