package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.content.Content;
import org.tbc.world.content.ObjectMgr;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Characterization: daily reset boundary advances once when due. */
class QuestTickServiceTest {
    @Test
    void tickWhenPastDailyBoundaryShouldAdvanceNextReset() {
        QuestTickService q = new QuestTickService();
        q.setNextDailyResetMs(100);
        Content content = new Content(new ObjectMgr());
        q.tick(100, List.of(), content);
        assertEquals(100 + 86_400_000L, q.nextDailyResetMs());
        q.tick(101, List.of(), content);
        assertEquals(100 + 86_400_000L, q.nextDailyResetMs());
    }

    @Test
    void tickWhenUnsetShouldInitializeBoundaryWithoutReset() {
        QuestTickService q = new QuestTickService();
        Content content = new Content(new ObjectMgr());
        q.tick(50, List.of(), content);
        assertEquals(50 + 86_400_000L, q.nextDailyResetMs());
    }
}
