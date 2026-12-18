package org.tbc.world.living;

import java.util.List;

/**
 * One living situation. {@link #advance} returns a new result and does not change this value.
 * A dormant situation does not start its camp; that waits for a later pressure fact.
 */
public record Situation(int id, SituationState state, int campEventId, int followUpQuestId) {
    /** The situation after a fact, and the directives that fact produced. */
    public record Advance(Situation situation, List<Directive> directives) {}

    public Advance advance(Fact fact) {
        if (state == SituationState.ACTIVE && fact == Fact.CAMP_CLEARED) {
            return new Advance(
                    new Situation(id, SituationState.RESOLVED, campEventId, followUpQuestId),
                    List.of(new Directive.StopEvent(campEventId), new Directive.OfferQuest(followUpQuestId)));
        }
        return new Advance(this, List.of());
    }
}
