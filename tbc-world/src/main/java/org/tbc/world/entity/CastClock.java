package org.tbc.world.entity;

/** The time of a cast bar that a blow can set back. Spell::GetNextDelayAtDamageMsTime. */
public final class CastClock {
    private static final int FIRST_MS = 1_000;
    private static final int LESS_MS = 200;

    private final int fullMs;
    private int leftMs;
    private int blows;

    public CastClock(int fullMs) {
        this.fullMs = Math.max(0, fullMs);
        this.leftMs = this.fullMs;
    }

    /** A second for the first blow, and less for each one after it. */
    public static int delayMs(int blowsBefore) {
        return Math.max(LESS_MS, FIRST_MS - blowsBefore * LESS_MS);
    }

    public int leftMs() {
        return leftMs;
    }

    public void pass(int ms) {
        leftMs = Math.max(0, leftMs - Math.max(0, ms));
    }

    /** What the blow cost: the bar never goes back past its start. */
    public int struck() {
        int delay = Math.min(delayMs(blows++), fullMs - leftMs);
        leftMs += delay;
        return delay;
    }
}
