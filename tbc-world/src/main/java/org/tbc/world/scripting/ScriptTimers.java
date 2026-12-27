package org.tbc.world.scripting;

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

    private List<Timer> timers = List.of();

    private static final class Timer {
        final Object function;
        final int min;
        final int max;
        final boolean repeats;
        int leftMs;

        Timer(Object function, int min, int max, boolean repeats) {
            this.function = function;
            this.min = min;
            this.max = max;
            this.repeats = repeats;
            this.leftMs = draw();
        }

        int draw() {
            return ThreadLocalRandom.current().nextInt(min, max + 1);
        }
    }

    void add(int min, int max, boolean repeats, Object function) {
        if (timers.size() >= MAX_TIMERS) {
            throw new ScriptFault("an NPC can have " + MAX_TIMERS + " timers");
        }
        List<Timer> more = new ArrayList<>(timers);
        more.add(new Timer(function, min, max, repeats));
        timers = more;
    }

    void clear() {
        timers = List.of();
    }

    /** {@code run} may add timers or clear them all. */
    void advance(int diffMs, Function<Object, Object> run) {
        for (Timer timer : List.copyOf(timers)) {
            if (!timers.contains(timer)) {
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
