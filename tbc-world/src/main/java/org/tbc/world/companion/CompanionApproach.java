package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.PathType;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.world.World;

/**
 * The way to an enemy that a hill, a rock or a wall hides (D-31). A companion walks there as a pet does, provided the
 * walk is on the mesh, ends beside the enemy and is no expedition.
 */
final class CompanionApproach {
    /** A longer walk leaves the owner alone and pulls whatever stands on the way. */
    static final float MAX_DETOUR_YARDS = 100f;
    /** After a search without a result it does not search again on every step. */
    static final int RETRY_MS = 1_000;

    private CompanionApproach() {
    }

    static boolean walksTo(World world, Companion companion, Creature body, Creature prey, LineOfSight los) {
        if (!los.sameFloor(body, prey)) {
            return false;
        }
        long now = world.nowMs();
        if (now < companion.noWayUntilMs) {
            return false;
        }
        // The walk itself can find out that the way ends too early.
        boolean gaveUp = body.chaseUnreachable;
        body.chaseUnreachable = false;
        if (!gaveUp && body.motion.type() == MotionMaster.CHASE && body.motion.target() == prey) {
            return true;
        }
        if (gaveUp || !leadsTo(world, body, prey)) {
            companion.noWayUntilMs = now + RETRY_MS;
            return false;
        }
        return true;
    }

    private static boolean leadsTo(World world, Creature body, Creature prey) {
        PathFinder.Result path = world.pathFinder().calculate(body.mapId, body.x, body.y, body.z,
                prey.x, prey.y, prey.z, false, false);
        if ((path.type() & PathType.NORMAL) == 0 || path.points().isEmpty()) {
            return false;
        }
        double length = 0;
        float x = body.x;
        float y = body.y;
        for (Waypoint p : path.points()) {
            length += Math.hypot(p.x() - x, p.y() - y);
            x = p.x();
            y = p.y();
        }
        return length <= MAX_DETOUR_YARDS && Math.hypot(prey.x - x, prey.y - y) <= Combat.meleeRange(body, prey);
    }
}
