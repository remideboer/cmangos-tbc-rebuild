package org.tbc.world.world;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/** The time of the world in milliseconds. It moves to the wall clock at the start of a tick, plus what a test added. */
public final class WorldClock {
    private final AtomicLong now = new AtomicLong(System.currentTimeMillis());
    /** What {@link #advance} added, so that a ticked clock stays ahead of wall time (tests; 0 in production). */
    private final AtomicLong added = new AtomicLong();
    private volatile LongSupplier wall = System::currentTimeMillis;

    public long now() {
        return now.get();
    }

    void tick() {
        now.set(wall.getAsLong() + added.get());
    }

    public void advance(long deltaMs) {
        now.addAndGet(deltaMs);
        added.addAndGet(deltaMs);
    }

    /** From here on only {@link #advance} moves the clock: how fast the computer is does not matter to a rehearsal. */
    public void standStillAt(long ms) {
        wall = () -> ms;
        added.set(0);
        now.set(ms);
    }
}
