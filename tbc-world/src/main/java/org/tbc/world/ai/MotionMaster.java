package org.tbc.world.ai;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.CreatureGrounding;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.SurfaceResult;
import org.tbc.world.map.Terrain;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.session.TaxiHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Straight-line chase and OOC random (navmesh PathFinder in later increment).
 * CMaNGOS: RandomMovementGenerator one spline until Finalized;
 * packet_builder WriteLinearPath last_idx = pointCount-3;
 * ChaseMovementGenerator GetNearPoint + SetInFront.
 */
public final class MotionMaster {
    public static final int IDLE = 0;
    /** DB `creature.MovementType` random. */
    public static final int RANDOM = 1;
    /** Combat chase — not a DB spawn type (waypoint is 2). */
    public static final int CHASE = 3;
    /** CMaNGOS HOME_MOTION_TYPE / MoveTargetedHome. */
    public static final int HOME = 4;
    /** Creature chase/face poll. CMaNGOS i_recheckDistance 250ms; animals ~150ms. */
    public static final int CHASE_REACTION_MS = 150;
    /** Any player move counts; CMaNGOS currentTargetPos != i_lastTargetPos. */
    private static final float TARGET_MOVE_YARDS = 1.0f;
    /** CMaNGOS HasInArc(0.01) on finalize. */
    private static final float FACE_RESEND_RAD = 0.01f;

    private int type = IDLE;
    private Unit target;
    /** Negative means normal melee reach; otherwise hold this range from chase target. */
    private float chaseDistance = -1f;
    private float wanderRadius;
    private float destX;
    private float destY;
    private float destZ;
    private float lastTargetX;
    private float lastTargetY;
    private boolean hasDest;
    private boolean splineSent;
    private boolean faceSent;
    /** Client still has FACING_TARGET from a chase launch until MonsterMoveStop (8606). */
    private boolean facingTargetBound;
    private boolean sentPacket;
    private int sincePacketMs;
    private int nextSplineId = 1;
    private float lastFaceO;
    private DoubleSupplier rng = ThreadLocalRandom.current()::nextDouble;
    /** Last launched client spline (CMaNGOS movespline) — used by InterruptMoving sync. */
    private float splineFromX;
    private float splineFromY;
    private float splineFromZ;
    private int splineDurationMs;
    private int splineElapsedMs;
    private boolean splineActive;
    private PathFinder pathFinder = PathFinder.straightLine();
    /** Null in tests that have no vmaps: shortcut stays allowed (LOS calc disabled). */
    private LineOfSight lineOfSight;
    private final List<Waypoint> pathRest = new ArrayList<>();

    public int type() {
        return type;
    }

    public void rng(DoubleSupplier rng) {
        this.rng = rng == null ? ThreadLocalRandom.current()::nextDouble : rng;
    }

    public void pathFinder(PathFinder pathFinder) {
        this.pathFinder = pathFinder == null ? PathFinder.straightLine() : pathFinder;
    }

    public void lineOfSight(LineOfSight lineOfSight) {
        this.lineOfSight = lineOfSight;
    }

    /** Path and sight used by creature chase and companion motion. */
    public void bindNavigation(PathFinder pathFinder, LineOfSight lineOfSight) {
        pathFinder(pathFinder);
        this.lineOfSight = lineOfSight;
    }

    public void moveChase(Unit victim) {
        moveChase(victim, -1f);
    }

    public void moveChase(Unit victim, float distance) {
        type = CHASE;
        target = victim;
        chaseDistance = distance;
        hasDest = false;
        splineSent = false;
        faceSent = false;
        facingTargetBound = false;
        sentPacket = false;
        sincePacketMs = CHASE_REACTION_MS;
        clearSpline();
    }

    public Unit target() {
        return target;
    }

    public float chaseDistance() {
        return chaseDistance;
    }

    public void moveRandom(float spawnDist) {
        type = RANDOM;
        target = null;
        chaseDistance = -1f;
        wanderRadius = spawnDist;
        hasDest = false;
        splineSent = false;
        faceSent = false;
        facingTargetBound = false;
        sentPacket = false;
        sincePacketMs = CHASE_REACTION_MS;
        clearSpline();
    }

    public void moveIdle() {
        type = IDLE;
        target = null;
        chaseDistance = -1f;
        hasDest = false;
        splineSent = false;
        faceSent = false;
        facingTargetBound = false;
        sentPacket = false;
        sincePacketMs = CHASE_REACTION_MS;
        clearSpline();
    }

    public void moveHome() {
        type = HOME;
        target = null;
        chaseDistance = -1f;
        hasDest = false;
        splineSent = false;
        faceSent = false;
        facingTargetBound = false;
        sentPacket = false;
        sincePacketMs = CHASE_REACTION_MS;
        clearSpline();
    }

    /** MoveSplineInit::Stop — InterruptMoving syncs to ComputePosition first, then MonsterMoveStop. */
    public byte[] stop(Creature c) {
        return stop(c, SurfaceQuery.fromHeight(Terrain.NONE));
    }

    public byte[] stop(Creature c, Terrain.Height ground) {
        return stop(c, SurfaceQuery.fromHeight(ground));
    }

    public byte[] stop(Creature c, SurfaceQuery surfaces) {
        SurfaceQuery sq = surfaces == null ? SurfaceQuery.fromHeight(Terrain.NONE) : surfaces;
        if (c != null && splineActive) {
            syncSplinePosition(c, sq);
        }
        clearSpline();
        moveIdle();
        if (c == null) {
            return null;
        }
        return monsterMoveStop(c, nextSplineId++);
    }

    /** MonsterMoveStop at the unit's current position (MoveSplineInit::Stop). */
    public static byte[] monsterMoveStop(Creature c, int splineId) {
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(c.guid);
        b.putFloat(c.x);
        b.putFloat(c.y);
        b.putFloat(c.z);
        b.putU32(splineId);
        b.putU8(TaxiHandler.MONSTER_MOVE_STOP);
        return b.array();
    }

    public byte[] update(Creature c, int diffMs) {
        return update(c, diffMs, SurfaceQuery.fromHeight(Terrain.NONE));
    }

    public byte[] update(Creature c, int diffMs, Terrain.Height ground) {
        return update(c, diffMs, SurfaceQuery.fromHeight(ground));
    }

    public byte[] update(Creature c, int diffMs, SurfaceQuery surfaces) {
        if (c == null || diffMs <= 0) {
            return null;
        }
        SurfaceQuery sq = surfaces == null ? SurfaceQuery.fromHeight(Terrain.NONE) : surfaces;
        if (type == RANDOM) {
            return updateRandom(c, diffMs, sq);
        }
        if (type == HOME) {
            return updateHome(c, diffMs, sq);
        }
        if (type != CHASE || target == null) {
            return null;
        }
        return updateChase(c, diffMs, sq);
    }

    private byte[] updateChase(Creature c, int diffMs, SurfaceQuery sq) {
        sincePacketMs += diffMs;
        double dist = c.distance2d(target);
        float stop = chaseDistance >= 0f ? chaseDistance : Combat.meleeRange(c, target);
        if (dist <= stop) {
            // StopMoving when the run spline finalizes (CMaNGOS HandleFinalizedMovement).
            // Never leave FACING_TARGET bound — 8606 keeps turning the corpse toward the looter.
            boolean needStop = splineActive || facingTargetBound;
            hasDest = false;
            splineSent = false;
            clearSpline();
            if (needStop) {
                face(c, target);
                facingTargetBound = false;
                faceSent = false;
                lastFaceO = c.o;
                return emitStopPacket(c);
            }
            return faceAngleOnWire(c, target);
        }
        double nx = target.x - c.x;
        double ny = target.y - c.y;
        double len = Math.hypot(nx, ny);
        if (len < 1e-6) {
            return null;
        }
        float mx = target.x - (float) (nx / len * stop);
        float my = target.y - (float) (ny / len * stop);
        SurfaceResult ground = sq.query(c.mapId, mx, my, target.z, c.inhabitType);
        if (ground.blocksGroundMove()) {
            c.chaseUnreachable = true;
            return stop(c, sq);
        }
        float mz = SurfaceQuery.resolveOrHint(ground, target.z);
        boolean targetMoved = hasDest && Math.hypot(target.x - lastTargetX, target.y - lastTargetY) > TARGET_MOVE_YARDS;
        if (!hasDest || targetMoved) {
            if (!applyNavPath(c, mx, my, mz, false, false)) {
                c.chaseUnreachable = true;
                return stop(c, sq);
            }
            lastTargetX = target.x;
            lastTargetY = target.y;
            hasDest = true;
            splineSent = false;
        } else if (arrived(c) && nextPathPoint()) {
            splineSent = false;
        }
        byte[] spline = null;
        if (!splineSent && readyToSend()) {
            beginSpline(c, destX, destY, destZ, UpdateBuilder.RUN);
            // NORMAL run (not FACING_TARGET): 8606 FACING_TARGET tracks the guid until
            // MonsterMoveStop; a missed death-stop left corpses spinning toward the looter.
            // Path already aims at the melee point; in-melee uses MonsterMoveFacingAngle.
            spline = emit(c, destX, destY, destZ, UpdateBuilder.RUN, 0);
            splineSent = true;
            faceSent = true;
            facingTargetBound = false;
            lastFaceO = angleTo(c, target);
        }
        if (splineActive) {
            splineElapsedMs += diffMs;
        }
        byte[] blocked = advance(c, destX, destY, destZ, UpdateBuilder.RUN, diffMs, sq, target);
        return blocked != null ? blocked : spline;
    }

    private byte[] updateHome(Creature c, int diffMs, SurfaceQuery sq) {
        sincePacketMs += diffMs;
        if (!hasDest) {
            if (!applyNavPath(c, c.spawnX, c.spawnY, c.spawnZ, true, false)) {
                return stop(c, sq);
            }
            hasDest = true;
        } else if (arrived(c) && nextPathPoint()) {
            splineSent = false;
        }
        byte[] spline = null;
        if (!splineSent && readyToSend()) {
            beginSpline(c, destX, destY, destZ, UpdateBuilder.RUN);
            spline = emit(c, destX, destY, destZ, UpdateBuilder.RUN, 0);
            splineSent = true;
        }
        if (splineActive) {
            splineElapsedMs += diffMs;
        }
        byte[] blocked = advance(c, destX, destY, destZ, UpdateBuilder.RUN, diffMs, sq, null);
        if (blocked != null) {
            return blocked;
        }
        if (arrived(c) && pathRest.isEmpty()) {
            c.relocate(c.spawnX, c.spawnY, c.spawnZ, c.spawnO);
            clearSpline();
        }
        return spline;
    }

    public boolean homeArrived(Creature c) {
        return type == HOME && c != null && arrived(c);
    }

    private byte[] updateRandom(Creature c, int diffMs, SurfaceQuery sq) {
        if (wanderRadius <= 0) {
            return null;
        }
        byte[] spline = null;
        if (!hasDest || arrived(c)) {
            if (arrived(c) && nextPathPoint()) {
                beginSpline(c, destX, destY, destZ, UpdateBuilder.WALK);
                spline = monsterMove(c, destX, destY, destZ, UpdateBuilder.WALK);
                splineSent = true;
            } else if (!pickDest(c, sq)) {
                return null;
            } else {
                beginSpline(c, destX, destY, destZ, UpdateBuilder.WALK);
                spline = monsterMove(c, destX, destY, destZ, UpdateBuilder.WALK);
                splineSent = true;
            }
        }
        if (splineActive) {
            splineElapsedMs += diffMs;
        }
        byte[] blocked = advance(c, destX, destY, destZ, UpdateBuilder.WALK, diffMs, sq, null);
        return blocked != null ? blocked : spline;
    }

    private void beginSpline(Creature c, float toX, float toY, float toZ, float speed) {
        float dx = toX - c.x;
        float dy = toY - c.y;
        float dz = toZ - c.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        splineFromX = c.x;
        splineFromY = c.y;
        splineFromZ = c.z;
        destX = toX;
        destY = toY;
        destZ = toZ;
        splineDurationMs = Math.max(1, (int) (dist / Math.max(1e-3f, speed) * 1000f));
        splineElapsedMs = 0;
        splineActive = true;
    }

    /** CMaNGOS MoveSpline::ComputePosition for the linear monster-move we launched. */
    private void syncSplinePosition(Creature c, SurfaceQuery sq) {
        float t = Math.min(1f, splineElapsedMs / (float) splineDurationMs);
        float x = splineFromX + (destX - splineFromX) * t;
        float y = splineFromY + (destY - splineFromY) * t;
        float z = splineFromZ + (destZ - splineFromZ) * t;
        float o = c.o;
        if (Math.hypot(destX - splineFromX, destY - splineFromY) > 1e-3) {
            o = (float) Math.atan2(destY - splineFromY, destX - splineFromX);
            if (o < 0) {
                o += (float) (Math.PI * 2);
            }
        }
        if (stepCrossesWall(c, x, y, z)) {
            return;
        }
        SurfaceResult ground = sq.query(c.mapId, x, y, z, c.inhabitType);
        c.relocate(x, y, SurfaceQuery.resolveOrHint(ground, z), o);
    }

    private void clearSpline() {
        splineActive = false;
        splineElapsedMs = 0;
        splineDurationMs = 1;
        pathRest.clear();
    }

    /** @return MonsterMoveStop when the ground or a wall blocks the step; otherwise null */
    private byte[] advance(Creature c, float toX, float toY, float toZ, float speed, int diffMs,
            SurfaceQuery sq, Unit faceToward) {
        double dx = toX - c.x;
        double dy = toY - c.y;
        double len = Math.hypot(dx, dy);
        if (len < 1e-3) {
            if (faceToward != null) {
                face(c, faceToward);
            }
            return null;
        }
        float step = speed * (diffMs / 1000f);
        if (step > len) {
            step = (float) len;
        }
        float nx = c.x + (float) (dx / len * step);
        float ny = c.y + (float) (dy / len * step);
        float hintZ = c.z + (toZ - c.z) * (step / (float) len);
        SurfaceResult ground = sq.query(c.mapId, nx, ny, hintZ, c.inhabitType);
        if (ground.blocksGroundMove()) {
            if (type == CHASE) {
                c.chaseUnreachable = true;
            }
            return stop(c, sq);
        }
        if (stepCrossesWall(c, nx, ny, hintZ)) {
            if (type == CHASE) {
                c.chaseUnreachable = true;
            }
            clearSpline();
            return stop(c, sq);
        }
        float o = faceToward == null ? c.o : angleTo(c, faceToward);
        c.relocate(nx, ny, SurfaceQuery.resolveOrHint(ground, hintZ), o);
        return null;
    }

    /**
     * In-melee turn: MonsterMoveFacingAngle (not FACING_TARGET). A one-shot angle does not keep
     * tracking the player after death the way FACING_TARGET does on 8606.
     */
    private byte[] faceAngleOnWire(Creature c, Unit t) {
        float o = angleTo(c, t);
        c.relocate(c.x, c.y, c.z, o);
        if (faceSent && (!readyToSend() || angleDelta(lastFaceO, o) < FACE_RESEND_RAD)) {
            return null;
        }
        lastFaceO = o;
        faceSent = true;
        sincePacketMs = 0;
        sentPacket = true;
        return monsterMoveFacingAngle(c, o, nextSplineId++);
    }

    private byte[] emitStopPacket(Creature c) {
        sincePacketMs = 0;
        sentPacket = true;
        return monsterMoveStop(c, nextSplineId++);
    }

    private boolean readyToSend() {
        return !sentPacket || sincePacketMs >= CHASE_REACTION_MS;
    }

    private byte[] emit(Creature c, float x, float y, float z, float speed, long faceGuid) {
        sincePacketMs = 0;
        sentPacket = true;
        return monsterMove(c, x, y, z, speed, faceGuid, nextSplineId++);
    }

    private static float angleDelta(float a, float b) {
        float d = Math.abs(a - b);
        if (d > Math.PI) {
            d = (float) (Math.PI * 2 - d);
        }
        return d;
    }

    private static void face(Creature c, Unit t) {
        c.relocate(c.x, c.y, c.z, angleTo(c, t));
    }

    private static float angleTo(Creature c, Unit t) {
        float ang = (float) Math.atan2(t.y - c.y, t.x - c.x);
        return ang >= 0 ? ang : (float) (Math.PI * 2 + ang);
    }

    private boolean arrived(Creature c) {
        return Math.hypot(destX - c.x, destY - c.y) < 0.2;
    }

    /** A ground step must not pass a WMO or doodad. Missing vmaps stay open. */
    private boolean stepCrossesWall(Creature c, float nx, float ny, float nz) {
        return lineOfSight != null && !lineOfSight.clearMove(c.mapId, c.x, c.y, c.z, nx, ny, nz);
    }

    private boolean applyNavPath(Creature c, float tx, float ty, float tz, boolean forceDest,
            boolean straightLine) {
        pathRest.clear();
        if (CreatureGrounding.canFly(c.inhabitType)) {
            destX = tx;
            destY = ty;
            destZ = tz;
            return true;
        }
        PathFinder.Result r = pathFinder.calculate(c.mapId, c.x, c.y, c.z, tx, ty, tz, forceDest, straightLine);
        if (r.nopath() || !r.usable() || r.points().isEmpty()) {
            return false;
        }
        Waypoint first = r.points().get(0);
        if ((r.type() & PathType.SHORTCUT) != 0 && lineOfSight != null
                && !lineOfSight.canEngage(c.mapId, c.x, c.y, c.z, first.x(), first.y(), first.z())) {
            return false;
        }
        destX = first.x();
        destY = first.y();
        destZ = first.z();
        for (int i = 1; i < r.points().size(); i++) {
            pathRest.add(r.points().get(i));
        }
        return true;
    }

    private boolean nextPathPoint() {
        if (pathRest.isEmpty()) {
            return false;
        }
        Waypoint w = pathRest.remove(0);
        destX = w.x();
        destY = w.y();
        destZ = w.z();
        return true;
    }

    /** @return false when no safe wander point (hole) */
    private boolean pickDest(Creature c, SurfaceQuery sq) {
        if (!CreatureGrounding.canFly(c.inhabitType)) {
            PathFinder.Result r = pathFinder.randomPoint(c.mapId, c.spawnX, c.spawnY, c.spawnZ, wanderRadius, rng);
            if (r.nopath()) {
                hasDest = false;
                return false;
            }
            if (r.usable() && !r.points().isEmpty()) {
                Waypoint first = r.points().get(0);
                SurfaceResult ground = sq.query(c.mapId, first.x(), first.y(), first.z(), c.inhabitType);
                if (ground.blocksGroundMove()) {
                    hasDest = false;
                    return false;
                }
                destX = first.x();
                destY = first.y();
                destZ = SurfaceQuery.resolveOrHint(ground, first.z());
                pathRest.clear();
                for (int i = 1; i < r.points().size(); i++) {
                    pathRest.add(r.points().get(i));
                }
                hasDest = true;
                return true;
            }
        }
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = rng.getAsDouble() * Math.PI * 2;
            double radius = rng.getAsDouble() * wanderRadius;
            float x = c.spawnX + (float) (Math.cos(angle) * radius);
            float y = c.spawnY + (float) (Math.sin(angle) * radius);
            SurfaceResult ground = sq.query(c.mapId, x, y, c.spawnZ, c.inhabitType);
            if (ground.blocksGroundMove()) {
                continue;
            }
            destX = x;
            destY = y;
            destZ = SurfaceQuery.resolveOrHint(ground, c.spawnZ);
            hasDest = true;
            return true;
        }
        hasDest = false;
        return false;
    }

    public static byte[] monsterMove(Creature c, float destX, float destY, float destZ) {
        return monsterMove(c, destX, destY, destZ, UpdateBuilder.RUN, 0, 1);
    }

    public static byte[] monsterMove(Creature c, float destX, float destY, float destZ, float speed) {
        return monsterMove(c, destX, destY, destZ, speed, 0, 1);
    }

    /** One client spline. The id increases so a later packet is not the same spline restarted. */
    public byte[] launchMove(Creature c, float destX, float destY, float destZ, float speed) {
        return monsterMove(c, destX, destY, destZ, speed, 0, nextSplineId++);
    }

    static byte[] monsterMove(Creature c, float destX, float destY, float destZ, float speed, long faceGuid) {
        return monsterMove(c, destX, destY, destZ, speed, faceGuid, 1);
    }

    static byte[] monsterMove(Creature c, float destX, float destY, float destZ, float speed, long faceGuid,
            int splineId) {
        float dx = destX - c.x;
        float dy = destY - c.y;
        float dz = destZ - c.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        int duration = Math.max(1, (int) (dist / speed * 1000f));
        WowBuffer b = new WowBuffer(64);
        b.putPackedGuid(c.guid);
        b.putFloat(c.x);
        b.putFloat(c.y);
        b.putFloat(c.z);
        b.putU32(splineId);
        if (faceGuid != 0) {
            b.putU8(TaxiHandler.MONSTER_MOVE_FACING_TARGET);
            b.putU64(faceGuid);
        } else {
            b.putU8(TaxiHandler.MONSTER_MOVE_NORMAL);
        }
        b.putU32(TaxiHandler.SPLINE_FLAG_RUNMODE);
        b.putU32(duration);
        b.putU32(1);
        b.putFloat(destX);
        b.putFloat(destY);
        b.putFloat(destZ);
        return b.array();
    }

    /** In-place orientation — CMaNGOS MoveSplineInit::SetFacing(angle) + Launch. */
    public static byte[] monsterMoveFacingAngle(Creature c, float angle, int splineId) {
        WowBuffer b = new WowBuffer(48);
        b.putPackedGuid(c.guid);
        b.putFloat(c.x);
        b.putFloat(c.y);
        b.putFloat(c.z);
        b.putU32(splineId);
        b.putU8(TaxiHandler.MONSTER_MOVE_FACING_ANGLE);
        b.putFloat(angle);
        b.putU32(TaxiHandler.SPLINE_FLAG_RUNMODE);
        b.putU32(0);
        b.putU32(1);
        b.putFloat(c.x);
        b.putFloat(c.y);
        b.putFloat(c.z);
        return b.array();
    }
}
