package org.tbc.world.ecology;

import org.tbc.world.ai.Waypoint;
import org.tbc.world.entity.Creature;

import java.util.List;

/**
 * Members of a habitat keep apart while they wander: none picks a point within {@code spacingYards} of where another
 * living member stands or is going. Who starts too close may go anywhere that is clearly less crowded. Combat, evade
 * and scripts are not limited; nobody is moved against its own walk.
 */
final class HabitatSpacing {
    /** A crowded animal must gain at least this much, or it would shuffle on the spot. */
    private static final double GAIN_YARDS = 2;

    private HabitatSpacing() {}

    static void apply(List<Creature> members, HabitatSpec spec) {
        for (Creature c : members) {
            if (spec.roamYards() > 0) {
                c.spawnDist = spec.roamYards();
                c.motion.moveIdle();
                c.startOocMotion();
            }
            if (spec.spacingYards() > 0) {
                c.motion.roamRule((self, x, y) -> allows(members, self, x, y, spec.spacingYards()));
            }
        }
    }

    private static boolean allows(List<Creature> members, Creature self, float x, float y, float spacing) {
        double there = nearest(members, self, x, y);
        return there >= spacing || there >= nearest(members, self, self.x, self.y) + GAIN_YARDS;
    }

    private static double nearest(List<Creature> members, Creature self, float x, float y) {
        double nearest = Double.MAX_VALUE;
        for (Creature other : members) {
            if (other != self && other.alive()) {
                Waypoint going = other.motion.roamDestination();
                nearest = Math.min(nearest, going == null ? Math.hypot(other.x - x, other.y - y)
                        : Math.hypot(going.x() - x, going.y() - y));
            }
        }
        return nearest;
    }
}
