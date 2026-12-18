package org.tbc.world.living;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Test
    void advanceWhenGroupEntersShouldHailOnceAndStayOpen() {
        Situation dormant = new Situation(12, 12, SituationState.DORMANT, 40, 41, 0, false, false);

        Situation.Advance first = dormant.advance(Fact.GROUP_ENTERED);
        Situation.Advance second = first.situation().advance(Fact.GROUP_ENTERED);

        assertEquals(SituationState.ACTIVE, first.situation().state());
        assertTrue(first.situation().hailed());
        assertEquals(List.of(new Directive.Say(Situation.ARRIVAL)), first.directives());
        assertTrue(second.directives().isEmpty());
    }

    @Test
    void advanceWhenFirstBloodShouldStartReinforcementsOnce() {
        Situation hailed = new Situation(12, 12, SituationState.ACTIVE, 40, 41, 0, true, false);

        Situation.Advance first = hailed.advance(Fact.CAMP_BLOODIED);
        Situation.Advance second = first.situation().advance(Fact.CAMP_BLOODIED);

        assertEquals(SituationState.ACTIVE, first.situation().state());
        assertTrue(first.situation().bloodied());
        assertEquals(List.of(new Directive.StartEvent(41), new Directive.Say(Situation.BLOODIED)), first.directives());
        assertTrue(second.directives().isEmpty());
    }

    @Test
    void advanceWhenGroupWipesShouldStayActiveAndStopReinforcements() {
        Situation fighting = new Situation(12, 12, SituationState.ACTIVE, 40, 41, 9001, true, true);

        Situation.Advance wiped = fighting.advance(Fact.GROUP_WIPED);

        assertEquals(SituationState.ACTIVE, wiped.situation().state());
        assertTrue(wiped.situation().hailed());
        assertFalse(wiped.situation().bloodied());
        assertEquals(List.of(new Directive.StopEvent(41), new Directive.Say(Situation.BROKEN)), wiped.directives());
    }
}
