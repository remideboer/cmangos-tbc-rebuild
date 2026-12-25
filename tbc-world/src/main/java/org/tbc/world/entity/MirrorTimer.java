package org.tbc.world.entity;

/**
 * One bar above the action of the player: breath, fatigue (Player.cpp MirrorTimer). It runs out while the danger lasts
 * and fills ten times as fast afterwards. Once it is empty it pulses: at once, and then every two seconds.
 */
public final class MirrorTimer {
    public static final int DRAINS = -1;
    public static final int REFILLS = 10;
    private static final int PULSE_MS = 2_000;

    private int durationMs;
    private int spentMs;
    private int sincePulseMs;
    private int scale = REFILLS;
    private boolean active;
    private boolean changed;

    /** One world step. True when the empty bar bites. {@code durationMs} is the length of the full bar. */
    public boolean step(boolean danger, int durationMs, int diff) {
        if (!active) {
            if (danger) {
                active = true;
                changed = true;
                scale = DRAINS;
                spentMs = 0;
                sincePulseMs = 0;
                this.durationMs = durationMs;
            }
            return false;
        }
        aim(danger, durationMs);
        return danger ? drain(diff) : refill(diff);
    }

    private void aim(boolean danger, int length) {
        int now = danger ? DRAINS : REFILLS;
        if (scale != now || danger && durationMs != length) {
            scale = now;
            durationMs = danger ? length : durationMs;
            spentMs = Math.min(spentMs, durationMs);
            changed = true;
        }
    }

    private boolean drain(int diff) {
        if (spentMs < durationMs) {
            spentMs = Math.min(durationMs, spentMs + diff);
            sincePulseMs = 0;
            return spentMs == durationMs;
        }
        sincePulseMs += diff;
        if (sincePulseMs < PULSE_MS) {
            return false;
        }
        sincePulseMs -= PULSE_MS;
        return true;
    }

    private boolean refill(int diff) {
        spentMs -= diff * REFILLS;
        if (spentMs <= 0) {
            stop();
        }
        return false;
    }

    public void stop() {
        changed |= active;
        active = false;
    }

    public boolean active() {
        return active;
    }

    public int remainingMs() {
        return durationMs - spentMs;
    }

    public int durationMs() {
        return durationMs;
    }

    public int scale() {
        return scale;
    }

    void showAgain() {
        changed = active;
    }

    /** True once after the client has to hear of it. */
    public boolean takeChange() {
        boolean was = changed;
        changed = false;
        return was;
    }
}
