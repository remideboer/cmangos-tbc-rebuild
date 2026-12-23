package org.tbc.world.ecology;

import java.util.List;

/**
 * One authored habitat: a fixed list of creature spawns that share one recovery clock.
 *
 * @param npc creature entry every spawn must have
 * @param recoveryMs one creature of the habitat returns per this interval
 */
public record HabitatSpec(String id, String name, int map, int npc, long recoveryMs, List<Integer> spawns) {
    /** The database column of the id. */
    static final int MAX_ID = 64;

    public HabitatSpec {
        if (id == null || id.isBlank() || id.length() > MAX_ID) {
            throw new IllegalArgumentException("a habitat needs an id of 1 to " + MAX_ID + " characters");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(id + ": no name");
        }
        if (recoveryMs <= 0) {
            throw new IllegalArgumentException(id + ": recoveryMinutes must be above 0");
        }
        if (spawns == null || spawns.isEmpty() || spawns.stream().distinct().count() != spawns.size()) {
            throw new IllegalArgumentException(id + ": spawns is empty or lists one twice");
        }
        spawns = spawns.stream().sorted().toList();
    }
}
