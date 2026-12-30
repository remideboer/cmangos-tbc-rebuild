package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.PathType;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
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
        return walksUpTo(world, companion, body, prey);
    }

    /** Whether there is a walk to {@code goal}; the one that the companion is on counts. */
    static boolean walksUpTo(World world, Companion companion, Creature body, Unit goal) {
        long now = world.nowMs();
        if (now < companion.noWayUntilMs) {
            return false;
        }
        // The walk itself can find out that the way ends too early.
        boolean gaveUp = body.chaseUnreachable;
        body.chaseUnreachable = false;
        if (!gaveUp && body.motion.type() == MotionMaster.CHASE && body.motion.target() == goal) {
            return true;
        }
        if (gaveUp || !leadsTo(world, body, goal.x, goal.y, goal.z, MeleeReach.meleeRange(body, goal), MAX_DETOUR_YARDS)) {
            companion.noWayUntilMs = now + RETRY_MS;
            return false;
        }
        return true;
    }

    /** Along the mesh, or in a straight line where there is none, and ending {@code within} yards. */
    static boolean leadsTo(World world, Creature body, float toX, float toY, float toZ, float within, float longest) {
        PathFinder.Result path = world.pathFinder().calculate(body.mapId, body.x, body.y, body.z,
                toX, toY, toZ, false, false);
        boolean straight = (path.type() & PathType.NOT_USING_PATH) != 0
                && world.surfaces().lineOfSight().clearMove(body.mapId, body.x, body.y, body.z, toX, toY, toZ);
        if ((path.type() & PathType.NORMAL) == 0 && !straight || path.points().isEmpty()) {
            return false;
        }
        double length = 0;
        float x = body.x;
        float y = body.y;
        float z = body.z;
        for (Waypoint p : path.points()) {
            length += Math.hypot(p.x() - x, p.y() - y);
            x = p.x();
            y = p.y();
            z = p.z();
        }
        return length <= longest && Math.hypot(toX - x, toY - y) <= within
                && Math.abs(toZ - z) <= LineOfSight.FLOOR_STEP_YARDS;
    }
}
