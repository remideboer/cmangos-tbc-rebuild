package org.tbc.world.living;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * One situation per zone. Empty zones are not updated. The first player to arrive hails it;
 * the last one to leave lets the next arrival hail again.
 */
public final class SituationBoard {
    /** Game-event ids for a zone camp. High enough that a missing event row is a no-op spawn. */
    public static final int CAMP_EVENT_BASE = 2_100_000;
    public static final int REINFORCE_EVENT_BASE = 2_200_000;

    private final Map<Integer, Situation> byZone = new HashMap<>();
    private final Map<Integer, Set<Long>> present = new HashMap<>();

    /** The situation for this zone, creating a dormant one the first time someone asks. */
    public Situation at(int zoneId) {
        if (zoneId <= 0) {
            return null;
        }
        return byZone.computeIfAbsent(zoneId, SituationBoard::dormant);
    }

    /** @return directives only when this guid is the first one currently in the zone */
    public Situation.Advance enter(int zoneId, long guid) {
        if (zoneId <= 0 || guid == 0L) {
            return Situation.Advance.none();
        }
        Situation current = at(zoneId);
        Set<Long> who = present.computeIfAbsent(zoneId, z -> new HashSet<>());
        if (!who.add(guid) || who.size() > 1) {
            return new Situation.Advance(current, java.util.List.of());
        }
        return store(zoneId, current.advance(Fact.GROUP_ENTERED));
    }

    /** @return directives only when this guid was the last one in the zone */
    public Situation.Advance leave(int zoneId, long guid) {
        if (zoneId <= 0 || guid == 0L) {
            return Situation.Advance.none();
        }
        Set<Long> who = present.get(zoneId);
        if (who == null || !who.remove(guid)) {
            return new Situation.Advance(at(zoneId), java.util.List.of());
        }
        if (!who.isEmpty()) {
            return new Situation.Advance(at(zoneId), java.util.List.of());
        }
        present.remove(zoneId);
        return store(zoneId, at(zoneId).advance(Fact.GROUP_LEFT));
    }

    /** The first kill in a zone the player is standing in. */
    public Situation.Advance bloodied(int zoneId) {
        if (zoneId <= 0) {
            return Situation.Advance.none();
        }
        return store(zoneId, at(zoneId).advance(Fact.CAMP_BLOODIED));
    }

    private Situation.Advance store(int zoneId, Situation.Advance advanced) {
        if (advanced.situation() != null) {
            byZone.put(zoneId, advanced.situation());
        }
        return advanced;
    }

    private static Situation dormant(int zoneId) {
        return new Situation(zoneId, zoneId, SituationState.DORMANT,
                CAMP_EVENT_BASE + zoneId, REINFORCE_EVENT_BASE + zoneId, 0, false, false);
    }
}
