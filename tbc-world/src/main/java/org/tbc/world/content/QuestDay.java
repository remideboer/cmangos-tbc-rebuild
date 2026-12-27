package org.tbc.world.content;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** The day of the daily quests: it starts at six in the morning. CMaNGOS Quests.Daily.ResetHour. */
public final class QuestDay {
    private static final int RESET_HOUR = 6;

    private QuestDay() {}

    /** The number of the day in which this moment falls. */
    public static long of(long ms, ZoneId zone) {
        return shifted(ms, zone).toLocalDate().toEpochDay();
    }

    public static long nextReset(long ms, ZoneId zone) {
        return shifted(ms, zone).toLocalDate().plusDays(1).atTime(RESET_HOUR, 0).atZone(zone).toInstant().toEpochMilli();
    }

    private static ZonedDateTime shifted(long ms, ZoneId zone) {
        return Instant.ofEpochMilli(ms).atZone(zone).toLocalDateTime().minusHours(RESET_HOUR).atZone(zone);
    }
}
