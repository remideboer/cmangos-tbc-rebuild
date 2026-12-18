package org.tbc.world.living;

import java.util.ArrayList;
import java.util.List;

/**
 * One living situation for a single zone. {@link #advance} returns a new result and does not
 * change this value. A dormant situation does not start its camp until someone is here.
 */
public record Situation(int id, int zoneId, SituationState state, int campEventId, int reinforceEventId,
        int followUpQuestId, boolean hailed, boolean bloodied) {
    public static final String ARRIVAL = "The wilds here take notice of your arrival.";
    public static final String BLOODIED = "Steel answers the first blow.";
    public static final String BROKEN = "The attack breaks off.";

    /** The situation after a fact, and the directives that fact produced. */
    public record Advance(Situation situation, List<Directive> directives) {
        public static Advance none() {
            return new Advance(null, List.of());
        }
    }

    /** Older callers that do not care which zone the camp sits in. */
    public Situation(int id, SituationState state, int campEventId, int followUpQuestId) {
        this(id, 0, state, campEventId, 0, followUpQuestId, false, false);
    }

    public Advance advance(Fact fact) {
        if (fact == null || state == SituationState.RESOLVED) {
            return stay();
        }
        return switch (fact) {
            case CAMP_CLEARED -> clear();
            case GROUP_ENTERED -> enter();
            case CAMP_BLOODIED -> bloody();
            case GROUP_WIPED -> wipe();
            case GROUP_LEFT -> leave();
            case RUMOR -> stay();
        };
    }

    private Advance clear() {
        if (state != SituationState.ACTIVE) {
            return stay();
        }
        List<Directive> out = new ArrayList<>();
        out.add(new Directive.StopEvent(campEventId));
        if (bloodied && reinforceEventId > 0) {
            out.add(new Directive.StopEvent(reinforceEventId));
        }
        if (followUpQuestId > 0) {
            out.add(new Directive.OfferQuest(followUpQuestId));
        }
        return new Advance(copy(SituationState.RESOLVED, hailed, false), List.copyOf(out));
    }

    private Advance enter() {
        if (hailed) {
            return stay();
        }
        return new Advance(copy(SituationState.ACTIVE, true, bloodied), List.of(new Directive.Say(ARRIVAL)));
    }

    private Advance bloody() {
        if (state != SituationState.ACTIVE || bloodied) {
            return stay();
        }
        List<Directive> out = new ArrayList<>();
        if (reinforceEventId > 0) {
            out.add(new Directive.StartEvent(reinforceEventId));
        }
        out.add(new Directive.Say(BLOODIED));
        return new Advance(copy(SituationState.ACTIVE, hailed, true), List.copyOf(out));
    }

    private Advance wipe() {
        if (state != SituationState.ACTIVE) {
            return stay();
        }
        return recover(true);
    }

    private Advance leave() {
        if (state != SituationState.ACTIVE) {
            return stay();
        }
        return recover(false);
    }

    /** Stop a reinforcement wave. A wipe keeps the hail; leaving lets the next arrival hail again. */
    private Advance recover(boolean keepHail) {
        List<Directive> out = new ArrayList<>();
        if (bloodied && reinforceEventId > 0) {
            out.add(new Directive.StopEvent(reinforceEventId));
        }
        out.add(new Directive.Say(BROKEN));
        return new Advance(copy(SituationState.ACTIVE, keepHail && hailed, false), List.copyOf(out));
    }

    private Advance stay() {
        return new Advance(this, List.of());
    }

    private Situation copy(SituationState next, boolean nextHailed, boolean nextBloodied) {
        return new Situation(id, zoneId, next, campEventId, reinforceEventId, followUpQuestId,
                nextHailed, nextBloodied);
    }
}
