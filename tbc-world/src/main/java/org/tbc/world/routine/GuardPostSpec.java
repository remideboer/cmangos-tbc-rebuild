package org.tbc.world.routine;

import java.util.List;

/**
 * One authored guard post: two creature spawns that take turns at one place.
 *
 * @param npc creature entry both spawns must have
 */
public record GuardPostSpec(String id, String name, int map, int npc, long shiftMs, List<Integer> guards,
                            Place post, Place rest) {
    public record Place(float x, float y, float z, float o) {}

    public GuardPostSpec {
        if (id == null || id.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("a guard post needs an id and a name");
        }
        if (shiftMs <= 0) {
            throw new IllegalArgumentException(id + ": shiftMinutes must be above 0");
        }
        if (guards == null || guards.size() != 2 || guards.get(0).equals(guards.get(1))) {
            throw new IllegalArgumentException(id + ": a post has two different guards");
        }
        if (post == null || rest == null) {
            throw new IllegalArgumentException(id + ": post and rest need x, y, z and o");
        }
        guards = List.copyOf(guards);
    }
}
