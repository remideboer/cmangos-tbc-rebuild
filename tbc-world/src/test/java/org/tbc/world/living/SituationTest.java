package org.tbc.world.living;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** One situation decides camp and follow-up directives. No world, no SQL. */
class SituationTest {
    private static final int CAMP = 40;
    private static final int FOLLOW_UP = 9001;

    @Test
    void advanceWhenCampClearedShouldResolveAndStopTheCamp() {
        Situation active = new Situation(1, SituationState.ACTIVE, CAMP, FOLLOW_UP);

        Situation.Advance advanced = active.advance(Fact.CAMP_CLEARED);

        assertEquals(SituationState.ACTIVE, active.state());
        assertEquals(SituationState.RESOLVED, advanced.situation().state());
        assertEquals(1, advanced.situation().id());
        assertEquals(CAMP, advanced.situation().campEventId());
        assertEquals(FOLLOW_UP, advanced.situation().followUpQuestId());
        assertEquals(List.of(new Directive.StopEvent(CAMP), new Directive.OfferQuest(FOLLOW_UP)),
                advanced.directives());
    }

    @Test
    void advanceWhenRumorShouldStayActive() {
        Situation active = new Situation(1, SituationState.ACTIVE, CAMP, FOLLOW_UP);

        Situation.Advance advanced = active.advance(Fact.RUMOR);

        assertEquals(SituationState.ACTIVE, advanced.situation().state());
        assertTrue(advanced.directives().isEmpty());
    }

    @Test
    void advanceWhenCampAlreadyClearedShouldNotRepeatDirectives() {
        Situation resolved = new Situation(1, SituationState.RESOLVED, CAMP, FOLLOW_UP);

        Situation.Advance advanced = resolved.advance(Fact.CAMP_CLEARED);

        assertEquals(SituationState.RESOLVED, advanced.situation().state());
        assertTrue(advanced.directives().isEmpty());
    }
}
