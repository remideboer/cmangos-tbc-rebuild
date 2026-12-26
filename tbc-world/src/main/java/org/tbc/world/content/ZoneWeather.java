package org.tbc.world.content;

import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * The weather of a zone, and how it goes on: Weather::ReGenerate. {@code chances} is the row of game_weather, in percent:
 * rain, snow and storm for spring, summer, fall and winter; empty for a zone where the sun always shines.
 */
public record ZoneWeather(int zone, Kind kind, float grade, List<Integer> chances) {
    /** WeatherType with the WeatherState of its light, medium and heavy form. */
    public enum Kind {
        FINE(0, 0, 0),
        RAIN(3, 4, 5),
        SNOW(6, 7, 8),
        STORM(22, 41, 42);

        private final int light;
        private final int medium;
        private final int heavy;

        Kind(int light, int medium, int heavy) {
            this.light = light;
            this.medium = medium;
            this.heavy = heavy;
        }
    }

    private static final float STEP = 0.33333334f;
    private static final float HEAVY = 0.6666667f;
    private static final float MOST = 0.9999f;
    private static final float LEAST = 0.0001f;
    private static final float SEEN = 0.27f;
    private static final float MEDIUM_FROM = 0.40f;
    private static final float HEAVY_FROM = 0.70f;
    private static final int SEASONS = 4;
    private static final int DAYS_PER_SEASON = 91;
    /** From January 1st to March 20th. */
    private static final int DAYS_TO_SPRING = 78;

    public static ZoneWeather fine(int zone, List<Integer> chances) {
        return new ZoneWeather(zone, Kind.FINE, 0f, chances);
    }

    /** {@code dayOfYear} counts from 0. */
    public static int season(int dayOfYear) {
        return (dayOfYear - DAYS_TO_SPRING + 365) / DAYS_PER_SEASON % SEASONS;
    }

    /** WeatherState, what the client shows. */
    public int state() {
        return grade < SEEN ? Kind.FINE.light
                : grade < MEDIUM_FROM ? kind.light : grade < HEAVY_FROM ? kind.medium : kind.heavy;
    }

    public ZoneWeather with(Kind next, float strength) {
        return new ZoneWeather(zone, next, strength >= 1f ? MOST : strength < 0f ? LEAST : strength, chances);
    }

    /** After one interval: the same, better, worse or something else. {@code roll} gives numbers from 0 up to 1. */
    public ZoneWeather next(int season, DoubleSupplier roll) {
        if (chances.isEmpty()) {
            return fine(zone, chances);
        }
        int turn = percent(roll);
        if (turn < 30) {
            return this;
        }
        boolean bad = kind != Kind.FINE;
        if (bad && turn < 60 && grade >= STEP) {
            return with(kind, grade - STEP);
        }
        if (bad && turn >= 60 && turn < 90) {
            return with(kind, grade + STEP);
        }
        if (bad && turn >= 90) {
            if (grade < STEP) {
                return with(kind, MOST);
            }
            if (grade > HEAVY && percent(roll) < 50) {
                return with(kind, grade - HEAVY);
            }
        }
        Kind other = pick(season, percent(roll));
        if (other == Kind.FINE) {
            return fine(zone, chances);
        }
        float more = turn < 90 ? 0f : percent(roll) < 50 ? STEP : HEAVY;
        return with(other, more + (float) roll.getAsDouble() * STEP);
    }

    private Kind pick(int season, int chance) {
        int rain = chances.get(season * 3);
        int snow = rain + chances.get(season * 3 + 1);
        int storm = snow + chances.get(season * 3 + 2);
        return chance < rain ? Kind.RAIN : chance < snow ? Kind.SNOW : chance < storm ? Kind.STORM : Kind.FINE;
    }

    private static int percent(DoubleSupplier roll) {
        return (int) (roll.getAsDouble() * 100);
    }
}
