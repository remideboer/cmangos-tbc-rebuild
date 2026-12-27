package org.tbc.world.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/** TP-SL34-832: on which day a holiday starts, with rows as they are in the world tables. */
class EventCalendarTest {
    private static final int YEAR = 525_600;
    private static final LocalDateTime HORIZON = LocalDateTime.of(2025, 12, 31, 0, 0);

    private static EventCalendar.Row row(int schedule, LocalDateTime start, LocalDateTime end, int every, int length) {
        return new EventCalendar.Row(1, schedule, start, end, every, length, 0);
    }

    private static boolean on(EventCalendar.Row row, int year, int month, int day, int hour) {
        return EventCalendar.runs(row, LocalDateTime.of(year, month, day, hour, 0));
    }

    @Test
    void winterVeilStartsInDecemberAndEndsInJanuaryEveryYear() {
        for (int type : new int[] {1, 11}) {
            EventCalendar.Row veil = row(type, LocalDateTime.of(2012, 12, 15, 8, 0), HORIZON, YEAR, 25_920);
            assertFalse(on(veil, 2026, 12, 15, 7));
            assertTrue(on(veil, 2026, 12, 15, 8));
            assertTrue(on(veil, 2026, 12, 27, 12));
            assertTrue(on(veil, 2027, 1, 2, 7));
            assertFalse(on(veil, 2027, 1, 2, 8));
            assertFalse(on(veil, 2026, 7, 1, 12));
            assertFalse(on(veil, 2012, 12, 14, 12), "not before the first time");
        }
    }

    @Test
    void theNightComesEveryDay() {
        EventCalendar.Row night = row(1, LocalDateTime.of(2011, 1, 1, 21, 0), HORIZON, 1440, 510);
        assertTrue(on(night, 2026, 7, 1, 21));
        assertTrue(on(night, 2026, 7, 2, 5));
        assertFalse(on(night, 2026, 7, 2, 6));
        assertFalse(on(night, 2026, 7, 2, 20));
    }

    @Test
    void whatWasMeantForAFewDaysStaysOver() {
        EventCalendar.Row concert = row(1, LocalDateTime.of(2011, 10, 22, 0, 0), LocalDateTime.of(2011, 10, 24, 0, 0), 60, 5);
        assertTrue(on(concert, 2011, 10, 23, 4));
        assertFalse(on(concert, 2026, 10, 23, 4));
        LocalDateTime never = LocalDateTime.of(1970, 1, 1, 0, 0);
        assertFalse(on(row(1, never, never, YEAR, 1440), 2026, 1, 1, 0));
        assertFalse(on(row(1, null, null, YEAR, 1440), 2026, 1, 1, 0));
        assertFalse(on(row(0, never, HORIZON, YEAR, 1440), 2026, 1, 1, 0), "the server starts these itself");
        assertFalse(on(row(1, never, HORIZON, 0, 1440), 2026, 1, 1, 0));
    }

    @Test
    void theDarkmoonFaireComesInTheFirstWholeWeekOfTheMonth() {
        // The first Monday of July 2026 is the 6th, of September the 7th, of August the 3rd.
        int open = 8640;
        assertFalse(on(row(2, null, null, YEAR, open), 2026, 7, 5, 23));
        assertTrue(on(row(2, null, null, YEAR, open), 2026, 7, 6, 0));
        assertTrue(on(row(2, null, null, YEAR, open), 2026, 7, 11, 23));
        assertFalse(on(row(2, null, null, YEAR, open), 2026, 7, 12, 0));
        assertFalse(on(row(2, null, null, YEAR, open), 2026, 8, 4, 0), "another place in August");
        assertTrue(on(row(3, null, null, YEAR, open), 2026, 8, 4, 0));
        assertTrue(on(row(4, null, null, YEAR, open), 2026, 9, 7, 0));
        // Built on the Saturday and the Sunday before, for August still in the first days of that month.
        assertTrue(on(row(5, null, null, YEAR, 4320), 2026, 7, 4, 12));
        assertFalse(on(row(5, null, null, YEAR, 4320), 2026, 7, 5, 12));
        assertTrue(on(row(8, null, null, YEAR, 2880), 2026, 7, 5, 12));
        assertTrue(on(row(6, null, null, YEAR, 4320), 2026, 8, 1, 12));
        assertTrue(on(row(7, null, null, YEAR, 4320), 2025, 11, 29, 12), "December 2025 starts on a Monday");
        assertTrue(on(row(10, null, null, YEAR, 2880), 2025, 11, 30, 12));
    }

    @Test
    void easterAndTheChineseNewYearMove() {
        assertEquals(LocalDate.of(2024, 3, 31), EventCalendar.easter(2024));
        assertEquals(LocalDate.of(2025, 4, 20), EventCalendar.easter(2025));
        assertEquals(LocalDate.of(2026, 4, 5), EventCalendar.easter(2026));
        assertEquals(LocalDate.of(2027, 3, 28), EventCalendar.easter(2027));
        LocalDate[] newYears = {LocalDate.of(2020, 1, 25), LocalDate.of(2021, 2, 12), LocalDate.of(2022, 2, 1),
            LocalDate.of(2023, 1, 22), LocalDate.of(2024, 2, 10), LocalDate.of(2025, 1, 29), LocalDate.of(2026, 2, 17),
            LocalDate.of(2027, 2, 6), LocalDate.of(2028, 1, 26), LocalDate.of(2029, 2, 13), LocalDate.of(2030, 2, 3)};
        for (LocalDate day : newYears) {
            assertEquals(day, EventCalendar.lunarNewYear(day.getYear()));
        }
        assertTrue(on(row(13, null, null, YEAR, 10_080), 2026, 4, 5, 0));
        assertFalse(on(row(13, null, null, YEAR, 10_080), 2026, 4, 12, 0));
        assertTrue(on(row(12, null, null, YEAR, 21_600), 2026, 3, 3, 0));
        assertFalse(on(row(12, null, null, YEAR, 21_600), 2026, 3, 4, 0));
    }
}
