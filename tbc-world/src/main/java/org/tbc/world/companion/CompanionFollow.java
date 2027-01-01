package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.KeepingStep;
import org.tbc.world.entity.Player;
import org.tbc.world.map.CreatureGrounding;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.SurfaceResult;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets a companion walk with its owner in peace: along the path to its own place in the group, as fast as the owner,
 * and back beside the owner when it is stuck.
 *
 * <p>Changes when: the way in which a companion follows changes. Walking to an enemy is in {@link CompanionBehavior}.
 * <p>Works with: {@link MotionMaster} (moves the body), {@link CompanionViewers} (shows the steps).
 */
public final class CompanionFollow {
    /**
     * A tighter gate restarts the client spline every yard and the model hitches at high FPS.
     * ~2.5 yd is the follow that stayed smooth while the owner ran.
     */
    private static final float FOLLOW_REPATH_RANGE = 2.5f;
    /** Stop stepping when this close to the commanded follow slot. */
    private static final float FOLLOW_ARRIVAL_RANGE = 0.75f;
    /** Continuous follow block before the body is placed at the owner. */
    static final long FOLLOW_STUCK_MS = 3000;
    /** Within this distance of the owner a blocked body stays put. */
    static final float FOLLOW_STUCK_MIN_YARDS = 5f;
    /**
     * A follow chord this short steps straight when the vmap is clear.
     * Detour is reserved for a longer catch-up or a blocked chord.
     */
    private static final float FOLLOW_DIRECT_YARDS = 8f;

    static void followOwner(World world, Player owner, Creature body) {
        followOwner(world, owner, body, 50);
    }

    /**
     * CMaNGOS FollowMovementGenerator–shaped catch-up: repath only when the slot moves
     * beyond {@link #FOLLOW_REPATH_RANGE}, advance the body over time (no per-tick snap),
     * walk when the owner walks / near the slot, run when catching up.
     */
    static void followOwner(World world, Player owner, Creature body, int diff) {
        Companion c = owner.companion;
        if (c == null) {
            int bodySlot = CompanionService.slotOfBody(owner, body);
            c = bodySlot >= 0 ? CompanionService.companionAt(owner, bodySlot) : null;
        }
        if (c == null) {
            return;
        }
        int slot = CompanionService.slotOf(owner, c);
        if (slot < 0) {
            slot = 0;
        }
        float oldX = body.x;
        float oldY = body.y;
        body.speeds.walkSpeed(owner.speeds.walkSpeed());
        SurfaceQuery surfaces = world.surfaces();
        int steps = CompanionService.followSteps(owner, c.snapshot(), slot);
        float[] slotPos = steps == CompanionService.flankSteps(slot)
                ? CompanionService.separateFollowSlot(owner, slot, CompanionService.followPosition(owner, slot))
                : CompanionService.followPositionSteps(owner, steps);
        SurfaceResult slotGround =
                surfaces.query(owner.mapId, slotPos[0], slotPos[1], slotPos[2], body.inhabitType);
        slotPos[2] = SurfaceQuery.resolveOrHint(slotGround, slotPos[2]);
        float toSlotX = slotPos[0] - body.x;
        float toSlotY = slotPos[1] - body.y;
        float toSlotZ = slotPos[2] - body.z;
        float toSlot = (float) Math.sqrt(toSlotX * toSlotX + toSlotY * toSlotY + toSlotZ * toSlotZ);
        if (!c.hasBroadcastPos) {
            c.lastBroadcastX = slotPos[0];
            c.lastBroadcastY = slotPos[1];
            c.lastBroadcastZ = slotPos[2];
            c.hasBroadcastPos = true;
        }
        float slotFromDestX = slotPos[0] - c.lastBroadcastX;
        float slotFromDestY = slotPos[1] - c.lastBroadcastY;
        float slotFromDestZ = slotPos[2] - c.lastBroadcastZ;
        float slotFromDestSq = slotFromDestX * slotFromDestX
                + slotFromDestY * slotFromDestY
                + slotFromDestZ * slotFromDestZ;
        boolean needZ = Math.abs(slotPos[2] - c.lastBroadcastZ) > CreatureGrounding.SNAP_EPSILON;
        float repathRange = followRepathRange(owner);
        boolean needRepath = slotFromDestSq > repathRange * repathRange || needZ;
        if (!needRepath && toSlot <= FOLLOW_ARRIVAL_RANGE) {
            body.relocate(body.x, body.y, slotPos[2], owner.o);
            body.mapId = owner.mapId;
            return;
        }
        float destX;
        float destY;
        float destZ;
        if (!needRepath) {
            // Slot drifted inside the spline gate. Walk the chord; do not query the mesh.
            destX = slotPos[0];
            destY = slotPos[1];
            destZ = slotPos[2];
        } else {
            List<org.tbc.world.ai.Waypoint> points = followPath(world, body, slotPos, owner.z);
            if (points == null) {
                stopFollowAtGeometry(world, owner, body, c);
                return;
            }
            org.tbc.world.ai.Waypoint stepTo = points.get(0);
            if (needZ || toSlot > FOLLOW_ARRIVAL_RANGE) {
                float speed = followSpeed(owner, toSlot);
                c.followSplineSpeed = speed;
                c.followBlocked = false;
                byte[] spline = points.size() == 1
                        ? MotionMaster.monsterMove(body, stepTo.x(), stepTo.y(), stepTo.z(), speed)
                        : MotionMaster.monsterMove(body, points, speed);
                CompanionViewers.broadcastMove(world, owner, body, spline);
                c.lastBroadcastX = slotPos[0];
                c.lastBroadcastY = slotPos[1];
                // Track the slot, not the path end: an unreachable slot (beside a bridge) keeps
                // its own Z, and comparing it to the floored path end re-pathed every tick.
                c.lastBroadcastZ = slotPos[2];
            } else {
                c.lastBroadcastX = slotPos[0];
                c.lastBroadcastY = slotPos[1];
                c.lastBroadcastZ = slotPos[2];
            }
            if (toSlot <= FOLLOW_ARRIVAL_RANGE) {
                body.relocate(body.x, body.y, slotPos[2], owner.o);
                body.mapId = owner.mapId;
                return;
            }
            destX = stepTo.x();
            destY = stepTo.y();
            destZ = stepTo.z();
        }

        float dx = destX - body.x;
        float dy = destY - body.y;
        float dz = destZ - body.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 1e-4f || toSlot <= FOLLOW_ARRIVAL_RANGE) {
            body.relocate(body.x, body.y, slotPos[2], owner.o);
            body.mapId = owner.mapId;
            return;
        }
        float speed = c.followSplineSpeed > 0f ? c.followSplineSpeed : followSpeed(owner, dist);
        float step = speed * (Math.max(0, diff) / 1000f);
        if (step > dist) {
            step = dist;
        }
        float nx = body.x + dx / dist * step;
        float ny = body.y + dy / dist * step;
        float nz = body.z + dz / dist * step;
        float o = (float) Math.atan2(dy, dx);
        if (o < 0) {
            o += (float) (Math.PI * 2);
        }
        // Wall test at the floor found from the owner's Z, not from a point already inside the slab.
        float fromZ = SurfaceQuery.allowedPositionZ(
                surfaces, body.mapId, body.x, body.y, body.z, owner.z, body.inhabitType);
        float z = SurfaceQuery.allowedPositionZ(
                surfaces, body.mapId, nx, ny, nz, owner.z, body.inhabitType);
        SurfaceResult ground = surfaces.query(body.mapId, nx, ny, z, body.inhabitType);
        if (ground.blocksGroundMove()
                || !surfaces.lineOfSight().clearMove(body.mapId, body.x, body.y, fromZ, nx, ny, z)) {
            stopFollowAtGeometry(world, owner, body, c);
            return;
        }
        body.relocate(nx, ny, z, o);
        body.mapId = owner.mapId;
        world.map(owner.mapId, owner.instanceId).reindex(body, oldX, oldY);
    }

    /**
     * First mesh waypoint toward the slot. Null when there is no path or the chord is blocked.
     */
    private static List<org.tbc.world.ai.Waypoint> followPath(World world, Creature body, float[] slotPos,
            float masterZ) {
        SurfaceQuery surfaces = world.surfaces();
        float fromZ = SurfaceQuery.allowedPositionZ(
                surfaces, body.mapId, body.x, body.y, body.z, masterZ, body.inhabitType);
        float dx = slotPos[0] - body.x;
        float dy = slotPos[1] - body.y;
        float dz = slotPos[2] - body.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist <= FOLLOW_DIRECT_YARDS
                && surfaces.lineOfSight().clearMove(
                        body.mapId, body.x, body.y, fromZ, slotPos[0], slotPos[1], slotPos[2])) {
            float z = SurfaceQuery.allowedPositionZ(
                    surfaces, body.mapId, slotPos[0], slotPos[1], slotPos[2], masterZ, body.inhabitType);
            return List.of(new org.tbc.world.ai.Waypoint(slotPos[0], slotPos[1], z));
        }
        org.tbc.world.ai.PathFinder.Result path = world.pathFinder().calculate(
                body.mapId, body.x, body.y, body.z, slotPos[0], slotPos[1], slotPos[2], false, false);
        if (path.nopath() || !path.usable() || path.points().isEmpty()) {
            return null;
        }
        List<org.tbc.world.ai.Waypoint> points = floorPath(surfaces, body, path.points(), masterZ);
        org.tbc.world.ai.Waypoint first = points.get(0);
        SurfaceResult ground = surfaces.query(body.mapId, first.x(), first.y(), first.z(), body.inhabitType);
        boolean losBlocked = !surfaces.lineOfSight().clearMove(
                body.mapId, body.x, body.y, fromZ, first.x(), first.y(), first.z());
        if (losBlocked) {
            return null;
        }
        if ((path.type() & org.tbc.world.ai.PathType.SHORTCUT) != 0 && ground.blocksGroundMove()) {
            return null;
        }
        return points;
    }

    /** NormalizePath: each point is UpdateAllowedPositionZ from the master's client Z. */
    private static List<org.tbc.world.ai.Waypoint> floorPath(SurfaceQuery surfaces, Creature body,
            List<org.tbc.world.ai.Waypoint> points, float masterZ) {
        List<org.tbc.world.ai.Waypoint> floored = new ArrayList<>(points.size());
        for (org.tbc.world.ai.Waypoint p : points) {
            float z = SurfaceQuery.allowedPositionZ(
                    surfaces, body.mapId, p.x(), p.y(), p.z(), masterZ, body.inhabitType);
            floored.add(new org.tbc.world.ai.Waypoint(p.x(), p.y(), z));
        }
        return floored;
    }

    private static boolean blockedFollow(SurfaceQuery surfaces, Creature body, float[] dest,
            SurfaceResult ground) {
        return blockedFollow(surfaces, body, dest[0], dest[1], dest[2], ground);
    }

    private static boolean blockedFollow(SurfaceQuery surfaces, Creature body, float x, float y, float z,
            SurfaceResult ground) {
        return ground.blocksGroundMove()
                || !surfaces.lineOfSight().clearMove(body.mapId, body.x, body.y, body.z, x, y, z);
    }

    static void stopFollowAtGeometry(World world, Player owner, Creature body, Companion companion) {
        long now = world.nowMs();
        if (companion.followBlocked) {
            if (now - companion.followBlockedSinceMs >= FOLLOW_STUCK_MS) {
                unstickToOwner(world, owner, body, companion);
            }
            return;
        }
        companion.followBlocked = true;
        companion.followBlockedSinceMs = now;
        CompanionViewers.broadcastMove(world, owner, body, MotionMaster.monsterMoveStop(body, CompanionCasting.FACING_SPLINE_ID));
    }

    /**
     * Blocked for {@link #FOLLOW_STUCK_MS} while it does not fight itself, and not next to the owner or with a wall in
     * between: place the body on the owner's floor. The owner may be fighting: behind a wall a companion helps nobody
     * (D-86). The stop spline carries the new start position, so the client snaps there.
     */
    static boolean unstickToOwner(World world, Player owner, Creature body, Companion companion) {
        if (body.inCombat || body.mapId != owner.mapId) {
            return false;
        }
        float dx = owner.x - body.x;
        float dy = owner.y - body.y;
        float dz = owner.z - body.z;
        if (dx * dx + dy * dy + dz * dz <= FOLLOW_STUCK_MIN_YARDS * FOLLOW_STUCK_MIN_YARDS
                && world.surfaces().lineOfSight().clear(body, owner)) {
            return false;
        }
        placeAtOwner(world, owner, body, companion);
        return true;
    }

    static void placeAtOwner(World world, Player owner, Creature body, Companion companion) {
        float oldX = body.x;
        float oldY = body.y;
        body.relocate(owner.x, owner.y, owner.z, owner.o);
        world.map(owner.mapId, owner.instanceId).reindex(body, oldX, oldY);
        companion.followBlocked = false;
        companion.hasBroadcastPos = false;
        CompanionViewers.broadcastMove(world, owner, body, MotionMaster.monsterMoveStop(body, CompanionCasting.FACING_SPLINE_ID));
    }

    /** At the pace of the owner, a little faster when behind; a short walk to its place when the owner stands. */
    static float followSpeed(Player owner, float distanceToGoal) {
        float pace = followPace(owner);
        if (!KeepingStep.moves(owner) && distanceToGoal <= FOLLOW_REPATH_RANGE) {
            return owner.speeds.walkSpeed();
        }
        return pace <= UpdateBuilder.WALK && !KeepingStep.walks(owner) ? pace
                : KeepingStep.speed(owner, pace, distanceToGoal);
    }

    private static float followPace(Player owner) {
        return CompanionRiding.rides(owner) && !KeepingStep.walks(owner) ? CompanionRiding.speed(owner) : KeepingStep.pace(owner);
    }

    /** How far its place moves before it gets a new way. */
    private static float followRepathRange(Player owner) {
        return KeepingStep.moves(owner)
                ? Math.min(FOLLOW_REPATH_RANGE, KeepingStep.newWayAfter(followPace(owner))) : FOLLOW_REPATH_RANGE;
    }

    private CompanionFollow() {
    }
}
