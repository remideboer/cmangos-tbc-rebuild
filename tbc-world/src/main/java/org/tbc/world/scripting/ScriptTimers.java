package org.tbc.world.scripting;

import org.tbc.world.entity.Creature;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/** The timers of one NPC. They run in Java: the script is only called when one is due. */
final class ScriptTimers {
    static final int MIN_MS = 100;
    static final int MAX_MS = 24 * 3600 * 1000;
    static final int MAX_TIMERS = 50;
    /** A function that returns false could not do its work now, such as a spell out of range. */
    static final int RETRY_MS = 500;
    private static final int ANY_HEALTH = 100;

    private List<Timer> timers = List.of();

    private static final class Timer {
        final Object function;
        final int min;
        final int max;
        final boolean repeats;
        /** It waits until the NPC has at most this much health, in percent. */
        final int belowPct;
        int leftMs;

        Timer(Object function, int min, int max, boolean repeats, int belowPct) {
            this.function = function;
            this.min = min;
            this.max = max;
            this.repeats = repeats;
            this.belowPct = belowPct;
            this.leftMs = draw();
        }

        int draw() {
            return ThreadLocalRandom.current().nextInt(min, max + 1);
        }
    }

    void add(int min, int max, boolean repeats, Object function) {
        add(new Timer(function, min, max, repeats, ANY_HEALTH));
    }

    /** Once, as soon as the NPC has at most {@code pct} percent health. */
    void below(int pct, Object function) {
        add(new Timer(function, 0, 0, false, pct));
    }

    private void add(Timer timer) {
        if (timers.size() >= MAX_TIMERS) {
            throw new ScriptFault("an NPC can have " + MAX_TIMERS + " timers");
        }
        List<Timer> more = new ArrayList<>(timers);
        // Those that wait for a health go first, so that a heal on a timer cannot lift it over that health just before.
        more.add(timer.belowPct == ANY_HEALTH ? more.size() : waitingForHealth(), timer);
        timers = more;
    }

    private int waitingForHealth() {
        return (int) timers.stream().filter(timer -> timer.belowPct != ANY_HEALTH).count();
    }

    void clear() {
        timers = List.of();
    }

    /** The clock runs for at least one of them. */
    boolean running() {
        return timers.stream().anyMatch(timer -> timer.belowPct == ANY_HEALTH);
    }

    /** {@code run} may add timers or clear them all. */
    void advance(int diffMs, Creature c, Function<Object, Object> run) {
        for (Timer timer : List.copyOf(timers)) {
            if (!timers.contains(timer) || 100L * c.health() > (long) timer.belowPct * c.maxHealth()) {
                continue;
            }
            timer.leftMs -= diffMs;
            if (timer.leftMs > 0) {
                continue;
            }
            boolean retry = Boolean.FALSE.equals(run.apply(timer.function));
            timer.leftMs = retry ? RETRY_MS : timer.draw();
            if (!retry && !timer.repeats) {
                timers = timers.stream().filter(t -> t != timer).toList();
            }
        }
    }
}
