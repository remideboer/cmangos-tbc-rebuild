package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.Statement;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

/** TP-SL34-826: a daily quest stays done after logging in again, until the next day. Honor stays too. */
class DailyQuestPersistTest {
    private static final int DAILY = 11_000;

    private final SavedRows saved = new SavedRows();

    private static Player player() {
        Player p = new Player();
        p.guid = 12;
        return p;
    }

    @Test
    void doneTodayStaysDoneAndYesterdayDoesNotCount() throws Exception {
        try (DbPool chars = GameDb.h2("daily"); Connection c = chars.get();
             Statement st = c.createStatement()) {
            GameDb.character(chars, 12, 1, "Daily");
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
    void honorComesBackAtLogin() throws Exception {
        try (DbPool chars = GameDb.h2("honor")) {
            GameDb.character(chars, 12, 1, "Honored");
            GameDb.run(chars, "UPDATE player_character SET honor = 340");
            Player again = new CharacterStore(chars).load(1, 12, null);
            assertEquals(340, again.honorPoints);
            assertEquals(340, again.getInt(UpdateFields.PLAYER_FIELD_HONOR_CURRENCY));
        }
    }
}
