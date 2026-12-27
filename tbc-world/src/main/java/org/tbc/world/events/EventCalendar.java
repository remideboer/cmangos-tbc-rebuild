package org.tbc.world.events;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

/**
 * When a row of game_event runs. CMaNGOS GameEventMgr::ComputeEventStartAndEndTime and CheckOneGameEvent, with two
 * differences: an event of once a year starts on its date every year (365 days would drift), and the last day of a
 * row that is meant for years does not count (the tables end most of them in 2025).
 */
final class EventCalendar {
    private static final int BY_SERVER = 0;
    private static final int BY_DATE = 1;
    private static final int YEARLY = 11;
    private static final int LUNAR_NEW_YEAR = 12;
    private static final int EASTER = 13;
    private static final int YEAR_MINUTES = 365 * 24 * 60;
    /** The Darkmoon Faire: open 2 to 4, first building day 5 to 7, second 8 to 10; one place each month in turn. */
    private static final int FAIRE = 2;
    private static final int PLACES = 3;
    /** Days from the first Monday of the month, and how many days it takes, in the order above. */
    private static final int[][] FAIRE_DAYS = {{0, 7}, {-2, 1}, {-1, 1}};

    private EventCalendar() {}

    /** @param every and {@code length} in minutes. */
    record Row(int event, int schedule, LocalDateTime start, LocalDateTime end, int every, int length, int linkedTo) {
    }

    static boolean runs(Row row, LocalDateTime now) {
        if (row.schedule() == BY_SERVER || row.length() <= 0 || row.every() < row.length()) {
            return false;
        }
        return switch (row.schedule()) {
            case BY_DATE, YEARLY -> byDate(row, now);
            case LUNAR_NEW_YEAR -> within(lunarNewYear(now.getYear()).atStartOfDay(), row.length(), now);
            case EASTER -> within(easter(now.getYear()).atStartOfDay(), row.length(), now);
            default -> row.schedule() >= FAIRE && row.schedule() < YEARLY && faire(row, now);
        };
    }

    private static boolean byDate(Row row, LocalDateTime now) {
        if (row.start() == null || row.end() == null || now.isBefore(row.start())
                || Duration.between(row.start(), row.end()).toMinutes() < YEAR_MINUTES && !now.isBefore(row.end())) {
            return false;
        }
        if (row.every() == YEAR_MINUTES) {
            LocalDateTime thisYear = row.start().withYear(now.getYear());
            return within(thisYear, row.length(), now) || within(thisYear.minusYears(1), row.length(), now);
        }
        return Duration.between(row.start(), now).toMinutes() % row.every() < row.length();
    }

    private static boolean within(LocalDateTime start, int minutes, LocalDateTime now) {
        return !now.isBefore(start) && now.isBefore(start.plusMinutes(minutes));
    }

    /** The building days can fall in the month before. */
    private static boolean faire(Row row, LocalDateTime now) {
        int place = (row.schedule() - FAIRE) % PLACES;
        int[] days = FAIRE_DAYS[(row.schedule() - FAIRE) / PLACES];
        return faire(now.toLocalDate(), place, days, row, now)
                || faire(now.toLocalDate().plusMonths(1), place, days, row, now);
    }

    private static boolean faire(LocalDate month, int place, int[] days, Row row, LocalDateTime now) {
        LocalDateTime start = month.with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY)).plusDays(days[0]).atStartOfDay();
        return (month.getMonthValue() - 1) % PLACES == place && within(start, row.length(), now)
                && now.isBefore(start.plusDays(days[1]));
    }

    /** Gregorian Easter Sunday. */
    static LocalDate easter(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30;
        int l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int days = h + l - 7 * m + 114;
        return LocalDate.of(year, days / 31, days % 31 + 1);
    }

    /** The day in China of the second new moon after the winter solstice of the year before. */
    static LocalDate lunarNewYear(int year) {
        LocalDateTime solstice = LocalDate.of(year - 1, 12, 21).atStartOfDay();
        int moon = (int) Math.floor((year - 1 + 0.9 - 2000) * 12.3685);
        while (newMoonInChina(moon).isBefore(solstice.plusDays(1))) {
            moon++;
        }
        return newMoonInChina(moon + 1).toLocalDate();
    }

    /** Meeus, Astronomical Algorithms, chapter 49: the largest terms, good to within half an hour. */
    private static LocalDateTime newMoonInChina(int moon) {
        double t = moon / 1236.85;
        double sun = Math.toRadians(2.5534 + 29.10535670 * moon);
        double anomaly = Math.toRadians(201.5643 + 385.81693528 * moon + 0.0107582 * t * t);
        double latitude = Math.toRadians(160.7108 + 390.67050284 * moon);
        double days = 5.09766 + 29.530588861 * moon + 0.00015437 * t * t - 0.40720 * Math.sin(anomaly)
                + 0.17241 * Math.sin(sun) + 0.01608 * Math.sin(2 * anomaly) + 0.01039 * Math.sin(2 * latitude)
                + 0.00739 * Math.sin(anomaly - sun) - 0.00514 * Math.sin(anomaly + sun);
        return LocalDateTime.of(2000, 1, 1, 12, 0).plusSeconds(Math.round((days + 8 / 24.0) * 86_400));
    }
}
