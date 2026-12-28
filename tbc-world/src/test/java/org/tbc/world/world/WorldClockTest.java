package org.tbc.world.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WorldClockTest {
    @Test
    void whatATestAddsStaysAfterATick() {
        WorldClock clock = new WorldClock();
        long before = System.currentTimeMillis();
        clock.advance(60_000);
        clock.tick();
        assertTrue(clock.now() >= before + 60_000, "a tick takes the clock back to the wall");
    }

    @Test
    void aClockThatStandsStillMovesOnlyWhenItIsAdvanced() throws InterruptedException {
        WorldClock clock = new WorldClock();
        clock.advance(5);
        clock.standStillAt(1_000);
        Thread.sleep(3);
        clock.tick();
        assertEquals(1_000, clock.now());
        clock.advance(100);
        clock.tick();
        assertEquals(1_100, clock.now());
    }
}
