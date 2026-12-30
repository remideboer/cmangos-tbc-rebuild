package org.tbc.world.ai;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.CreatureGrounding;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.SurfaceResult;
import org.tbc.world.map.Terrain;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.TaxiHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Where one creature goes: after its victim, home, along a route, at random, in fear, or to a point that a script
 * names. It moves the creature on the server, and tells the clients which way it walks and how fast.
 *
 * <p>Changes when: a creature has to move in a new way, or a way of moving changes.
 * <p>Works with: {@link PathFinder} (a way around obstacles), {@code SurfaceQuery} (the height of the floor),
 * {@code LineOfSight} (can it reach its victim from here), {@link WaypointNode} (the points of a route),
 * {@code CreatureTickService} (moves it every tick).
 */
public final class MotionMaster {
    private static final float CHASE_MARGIN = 0.005f;
    /** CHASE_MOVE_CLOSER_FACTOR, CHASE_DEFAULT_RANGE_FACTOR and CHASE_RECHASE_RANGE_FACTOR. */
    private static final float CHASE_MOVE_CLOSER = 0.875f;
    private static final float CHASE_DEFAULT_RANGE = 0.5f;
    private static final float CHASE_RECHASE_RANGE = 0.75f;
    /** The least part of its distance that a chaser on a slope keeps over the ground. */
    private static final float STEEPEST = 0.5f;
    public static final int IDLE = 0;
    /** DB `creature.MovementType` random. */
    public static final int RANDOM = 1;
    /** DB `creature.MovementType` waypoint (CMaNGOS WAYPOINT_MOTION_TYPE). */
    public static final int WAYPOINT = 2;
    /** Combat chase — not a DB spawn type. */
    public static final int CHASE = 3;
    /** CMaNGOS HOME_MOTION_TYPE / MoveTargetedHome. */
    public static final int HOME = 4;
    /** One scripted walk to a point (CMaNGOS POINT_MOTION_TYPE); idle again on arrival. */
    public static final int POINT = 5;
    /** CMaNGOS FLEEING_MOTION_TYPE: runs to random points away from where the fright began. */
    public static final int FLEE = 6;
    /** CMaNGOS CONFUSED_MOTION_TYPE: strolls around the place where the confusion began. */
    public static final int CONFUSED = 7;
    private static final float CONFUSED_RADIUS = 2.5f;
    /** MIN_QUIET_DISTANCE and MAX_QUIET_DISTANCE. */
    private static final float QUIET_NEAR = 28f;
    private static final float QUIET_FAR = 43f;
    /** Pause at each point: 500 to 1500 ms; also the wait after a dead end. */
    private static final int FLEE_PAUSE_MS = 500;
    /** Creature chase/face poll. CMaNGOS i_recheckDistance 250ms; animals ~150ms. */
    public static final int CHASE_REACTION_MS = 150;
    /** ChaseMovementGenerator i_recheckDistance: how soon a chase that found no way looks again. */
    private static final int CHASE_RECHECK_MS = 250;
    /** Any player move counts; CMaNGOS currentTargetPos != i_lastTargetPos. */
    private static final float TARGET_MOVE_YARDS = 1.0f;
    /** CMaNGOS HasInArc(0.01) on finalize. */
    private static final float FACE_RESEND_RAD = 0.01f;
    /** CMaNGOS WaypointMovementGenerator::LoadPath: one point without delay waits 5 s. */
    static final int SINGLE_POINT_WAIT_MS = 5_000;

    private int type = IDLE;
    /** Charge spline ids. The client drops a spline whose id it already ran. */
    private static final java.util.concurrent.atomic.AtomicInteger CHARGE_SPLINES =
            new java.util.concurrent.atomic.AtomicInteger();
    private Unit target;
    /** Negative means normal melee reach; otherwise hold this range from chase target. */
    private float chaseDistance = -1f;
    /** UnitAI m_attackDistance: a caster shoots from here instead of closing in. Stays between fights. */
    private float shootDistance;
    /** ChaseMovementGenerator::DistanceYourself: how far from the victim it runs back to; 0 = not. */
    private float backOff;
    private float wanderRadius;
    /** May this creature wander to that point? Null: everywhere, as in CMaNGOS. */
    @FunctionalInterface
    public interface RoamRule {
        boolean allows(Creature c, float x, float y);
    }

    private static final int ROAM_TRIES = 8;
    /** No allowed point found: stand still this long, so a crowded spot does not cost a path search every tick. */
    static final int ROAM_RETRY_MS = 3_000;
    private RoamRule roamRule;
    private int roamWaitMs;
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
    /** The chase is held up; this long until it looks for a way again. */
    private int recheckMs;
    /** The client saw this chase running before the current update. */
    private boolean ranBefore;
    private float runSpeed = UpdateBuilder.RUN;
    private float chaseSpeed = UpdateBuilder.RUN;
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
    private float splineSpeed;
    private PathFinder pathFinder = PathFinder.straightLine();
    /** Null in tests that have no vmaps: shortcut stays allowed (LOS calc disabled). */
    private LineOfSight lineOfSight;
    /** The route comes from the navmesh, which already leads around or over every doodad. */
    private boolean meshRoute;
    private final List<Waypoint> pathRest = new ArrayList<>();
    /** Polyline from the position at launch through each waypoint. Empty when idle. */
    private final List<Waypoint> route = new ArrayList<>();
    private float routeTravelled;
    /** Waypoint path state. Kept through chase and home, so the walk resumes at the same node. */
    private List<WaypointNode> wpPath = List.of();
    private int wpIndex;
    private int wpWaitMs;
    private boolean wpHasReset;
    private float wpResetX;
    private float wpResetY;
    private float wpResetZ;
    private float wpResetO;
    private int wpArrivedScript;
    /** Last node reached, counted from 1; 0 before the first (CMaNGOS getLastReachedWaypoint). */
    private int wpLastReached;
    private boolean wpPaused;
    /** Speed of the spline under way: a later SetRun counts from the next node. */
    private float wpSpeed = UpdateBuilder.WALK;
    private boolean wpOnce;
    private boolean strolling;
    /** SetRun: waypoint and point movement run instead of walk. */
    private boolean running;
    private int fleeWaitMs;
    private float roamSpeed = UpdateBuilder.WALK;
    private boolean wanderAroundPoint;
    private float wanderX;
    private float wanderY;
    private float wanderZ;
    private Waypoint pointDest;
    private float pointO = Float.NaN;
    private float pointSpeed;
    private boolean pointArrived;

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
        if (victim instanceof Creature corpse && isCorpse(corpse)) {
            return;
        }
        type = CHASE;
        target = victim;
        backOff = 0f;
        recheckMs = 0;
        chaseDistance = distance;
        hasDest = false;
        splineSent = false;
        faceSent = false;
        facingTargetBound = false;
        sentPacket = false;
        sincePacketMs = CHASE_REACTION_MS;
        clearSpline();
    }

    /** 0 = up to the victim. Counts from the next {@link #moveChase(Unit)}. */
    public void keepDistance(float yards) {
        shootDistance = yards;
    }

    /** Runs straight away from the victim it chases, until it is {@code yards} from it. */
    public void stepBack(float yards) {
        if (type == CHASE) {
            backOff = yards;
        }
    }

    public boolean steppingBack() {
        return type == CHASE && backOff > 0f;
    }

    /** It stands within its shooting distance and sees the victim. */
    public boolean shootsFrom(Creature c, Unit victim) {
        return shootDistance > 0f && c.distance2d(victim) <= shootDistance + reaches(c, victim) && sees(c, victim);
    }

    private boolean sees(Creature c, Unit victim) {
        return lineOfSight == null || lineOfSight.canEngage(c, victim);
    }

    /** A blow can go from {@code c} to {@code victim}: not too far up or down, and no floor in between. */
    public boolean onLevelWith(Creature c, Unit victim) {
        return onLevelWith(c, c.x, c.y, c.z, victim);
    }

    private boolean onLevelWith(Creature c, float x, float y, float z, Unit victim) {
        return MeleeReach.withinHeight(c, z, victim) && (lineOfSight == null
                || Math.abs(z - victim.z) <= MeleeReach.CREATURE_Z_ATTACK_RANGE_MELEE
                || lineOfSight.clearMove(c.mapId, x, y, z, victim.x, victim.y, victim.z));
    }

    private static float reaches(Creature c, Unit victim) {
        return c.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH) + victim.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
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
        wanderAroundPoint = false;
        hasDest = false;
        splineSent = false;
        faceSent = false;
        facingTargetBound = false;
        sentPacket = false;
        sincePacketMs = CHASE_REACTION_MS;
        clearSpline();
    }

    /** Limits where {@link #moveRandom} goes; stays through combat and respawn. */
    public void roamRule(RoamRule rule) {
        roamRule = rule;
    }

    /** Where this creature wanders to, or null when it is not on its way. */
    public Waypoint roamDestination() {
        return type == RANDOM && hasDest ? new Waypoint(destX, destY, destZ) : null;
    }

    /** CMaNGOS MoveRandomAroundPoint. */
    public void moveRandom(float radius, float x, float y, float z) {
        moveRandom(radius);
        wanderAroundPoint = true;
        wanderX = x;
        wanderY = y;
        wanderZ = z;
    }

    /** CMaNGOS MoveFleeing with the creature's own place as the thing to get away from. */
    public void moveFlee(Creature c) {
        moveRandom(QUIET_NEAR, c.x, c.y, c.z);
        type = FLEE;
        fleeWaitMs = 0;
        c.chaseUnreachable = false;
    }

    /** CMaNGOS MoveConfused. */
    public void moveConfused(Creature c) {
        moveRandom(CONFUSED_RADIUS, c.x, c.y, c.z);
        type = CONFUSED;
        fleeWaitMs = 0;
        c.chaseUnreachable = false;
    }

    /** How fast it runs after its target from the next path on. */
    public void chaseSpeed(float yardsPerSecond) {
        chaseSpeed = yardsPerSecond;
    }

    /** How fast this one runs in fear at full health. */
    public void runSpeed(float yardsPerSecond) {
        runSpeed = yardsPerSecond;
    }

    /** For a unit that also gets splines from elsewhere. */
    public void numberSplinesFrom(int first) {
        nextSplineId = first;
    }

    /** It goes to random points, and stands still only for a stun or a root. */
    public boolean frightened() {
        return type == FLEE || type == CONFUSED;
    }

    /** CMaNGOS MovePoint. {@code o} NaN keeps the heading of the walk. */
    public void movePoint(float x, float y, float z, float o, float speed) {
        moveIdle();
        type = POINT;
        pointDest = new Waypoint(x, y, z);
        pointO = o;
        pointSpeed = speed;
        pointArrived = false;
        strolling = false;
    }

    /** {@link #movePoint} beside someone who walks: faster than a walk when needed, and still walking to look at. */
    public void strollPoint(float x, float y, float z, float o, float speed) {
        movePoint(x, y, z, o, speed);
        strolling = true;
    }

    /** The waypoint path a formation gives its leader, from {@code index} on; {@link #moveWaypoint} starts it. */
    public void continuePath(List<WaypointNode> path, int index) {
        restartPath();
        wpPath = path;
        wpIndex = index < path.size() ? index : 0;
    }

    /** Speed of the walk it is on now, 0 when it stands still. */
    public float walkingSpeed() {
        if (route.size() < 2 || !hasDest || type != WAYPOINT && type != RANDOM) {
            return 0f;
        }
        return type == WAYPOINT ? wpSpeed : roamSpeed;
    }

    /** Place (x, y, z) and heading {@code seconds} from now on the walk it is on, past a point where it does not wait. */
    public float[] ahead(float seconds) {
        float length = horizontalLength(route);
        float travel = routeTravelled + walkingSpeed() * seconds;
        float[] at = pointAlongHorizontal(route, Math.min(length, travel));
        float o = heading(route, Math.max(0f, Math.min(length - 0.1f, travel)));
        if (travel > length && type == WAYPOINT && !wpOnce && wpPath.get(wpIndex).waitMs() == 0) {
            WaypointNode next = wpPath.get((wpIndex + 1) % wpPath.size());
            double left = Math.hypot(next.x() - at[0], next.y() - at[1]);
            if (left > travel - length) {
                float share = (float) ((travel - length) / left);
                o = (float) Math.atan2(next.y() - at[1], next.x() - at[0]);
                at = new float[] {at[0] + (next.x() - at[0]) * share, at[1] + (next.y() - at[1]) * share,
                        at[2] + (next.z() - at[2]) * share};
            }
        }
        return new float[] {at[0], at[1], at[2], o};
    }

    /** True once after the walk of {@link #movePoint} ended. */
    public boolean takePointArrived() {
        boolean done = pointArrived;
        pointArrived = false;
        return done;
    }

    /** CMaNGOS SetWalk(!run) for the waypoint and point walks that start from now on. */
    public void running(boolean run) {
        running = run;
    }

    public float scriptSpeed() {
        return running ? UpdateBuilder.RUN : UpdateBuilder.WALK;
    }

    /** CMaNGOS PauseWaypoints / UnpauseWaypoints. @return the stop packet when the creature was walking */
    public byte[] pauseWaypoints(Creature c, boolean pause) {
        boolean walking = pause && !wpPaused && type == WAYPOINT && splineActive;
        wpPaused = pause;
        if (!walking) {
            return null;
        }
        clearSpline();
        hasDest = false;
        return monsterMoveStop(c, nextSplineId++);
    }

    /** The path it walks or will go on with. */
    public List<WaypointNode> path() {
        return wpPath;
    }

    /** CMaNGOS AddToWaypointPauseTime. */
    public void addWaypointWait(int ms) {
        wpWaitMs = Math.max(0, wpWaitMs + ms);
    }

    public int lastReachedWaypoint() {
        return wpLastReached;
    }

    /** The point of the path it is under way to, counted from 1; 0 while it stands. */
    public int walkingTo() {
        return type == WAYPOINT && hasDest ? wpIndex + 1 : 0;
    }

    /** CMaNGOS MovePath: walk the path one time and stand still at the end. */
    public void moveWaypointOnce(List<WaypointNode> path) {
        restartPath();
        moveWaypoint(path);
        wpOnce = true;
    }

    /**
     * Walk {@code path} in a loop (CMaNGOS WaypointMovementGenerator). The same path object again
     * (after evade) resumes at the node it was walking to; a new path starts at the first node.
     */
    public void moveWaypoint(List<WaypointNode> path) {
        if (path == null || path != wpPath) {
            restartPath();
            wpPath = path == null ? List.of() : path;
        }
        type = wpPath.isEmpty() ? IDLE : WAYPOINT;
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

    /** Respawn: the next {@link #moveWaypoint} starts at the first node again. */
    public void resetWaypointProgress() {
        restartPath();
        running = false;
    }

    private void restartPath() {
        wpPath = List.of();
        wpIndex = 0;
        wpWaitMs = 0;
        wpHasReset = false;
        wpArrivedScript = 0;
        wpLastReached = 0;
        wpPaused = false;
        wpOnce = false;
    }

    /** Index of the node the creature walks to (or waits before). */
    public int waypointIndex() {
        return wpIndex;
    }

    public int waypointWaitMs() {
        return wpWaitMs;
    }

    /** CMaNGOS GetResetPosition: last reached node or the point where the walk was interrupted. */
    public boolean hasWaypointReset() {
        return wpHasReset;
    }

    public float waypointResetX() {
        return wpResetX;
    }

    public float waypointResetY() {
        return wpResetY;
    }

    public float waypointResetZ() {
        return wpResetZ;
    }

    public float waypointResetO() {
        return wpResetO;
    }

    /** script_id of the node reached since the last call (dbscripts_on_creature_movement), else 0. */
    public int takeArrivedScript() {
        int id = wpArrivedScript;
        wpArrivedScript = 0;
        return id;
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

    /**
     * Unit::StopMoving for a root or a stun: stands still from here, but keeps its movement to go on with later.
     *
     * @return MonsterMoveStop, or null when it stood still already
     */
    public byte[] hold(Creature c, SurfaceQuery surfaces) {
        boolean moving = splineActive || facingTargetBound;
        if (splineActive) {
            syncSplinePosition(c, surfaces);
        }
        clearSpline();
        backOff = 0f;
        hasDest = false;
        splineSent = false;
        faceSent = false;
        facingTargetBound = false;
        return moving ? emitStopPacket(c) : null;
    }

    /** Real corpse (death set the decay timer). Health 0 alone is a motion-test dummy. */
    private static boolean isCorpse(Creature c) {
        return c != null && !c.alive() && (c.corpseExpireAtMs > 0 || c.corpseRemoved);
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
        // A corpse left in CHASE must not face or step. 8606 would keep turning it toward the looter.
        if (isCorpse(c)) {
            if (type != IDLE) {
                moveIdle();
            }
            return null;
        }
        SurfaceQuery sq = surfaces == null ? SurfaceQuery.fromHeight(Terrain.NONE) : surfaces;
        if (frightened()) {
            return updateFlee(c, diffMs, sq);
        }
        if (type == RANDOM) {
            return updateRandom(c, diffMs, sq);
        }
        if (type == HOME) {
            return updateHome(c, diffMs, sq);
        }
        if (type == WAYPOINT) {
            return updateWaypoint(c, diffMs, sq);
        }
        if (type == POINT) {
            return updatePoint(c, diffMs, sq);
        }
        if (type != CHASE || target == null) {
            return null;
        }
        return updateChase(c, diffMs, sq);
    }

    private byte[] updateChase(Creature c, int diffMs, SurfaceQuery sq) {
        sincePacketMs += diffMs;
        ranBefore = splineActive;
        if (backOff > 0f) {
            return updateStepBack(c, diffMs, sq);
        }
        float reach = MeleeReach.meleeRange(c, target);
        boolean melee = chaseDistance < 0f && shootDistance <= 0f;
        double flat = c.distance2d(target);
        // GetDynamicTargetDistance: it runs to half its reach, and stays there until the victim is well away.
        float near = chaseDistance >= 0f ? chaseDistance : melee ? reach * CHASE_DEFAULT_RANGE : shootingStop(c, flat);
        float stop = melee && !splineActive ? reach * CHASE_RECHASE_RANGE : near;
        // Whoever fights hand to hand counts height, so that both can hit on a slope. A jump of its master moves no pet.
        boolean slope = melee || chaseDistance >= 0f && target instanceof Creature;
        double dist = slope && flat > near * STEEPEST ? c.distance3d(target) : flat;
        if (dist <= stop && (!slope || onLevelWith(c, target))) {
            // HandleTargetedMovement: who needs no new position can reach the victim, whatever held it up before.
            c.chaseUnreachable = false;
            recheckMs = 0;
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
        recheckMs = Math.max(0, recheckMs - diffMs);
        if (recheckMs > 0) {
            return null;
        }
        double nx = target.x - c.x;
        double ny = target.y - c.y;
        double len = Math.hypot(nx, ny);
        if (len < 1e-6) {
            // Right above or below it, on another floor.
            return dist <= stop ? heldUp(c) : null;
        }
        // Aim just inside the range: a point exactly on it can round to just outside, where nobody can hit.
        float inside = Math.max(0f, near - CHASE_MARGIN);
        if (slope && inside > 0f) {
            inside *= overTheGround(c, inside, nx / len, ny / len, sq);
        }
        float mx = target.x - (float) (nx / len * inside);
        float my = target.y - (float) (ny / len * inside);
        SurfaceResult ground = sq.query(c.mapId, mx, my, target.z, c.inhabitType);
        if (ground.blocksGroundMove()) {
            return heldUp(c);
        }
        float mz = SurfaceQuery.resolveOrHint(ground, target.z);
        boolean targetMoved = hasDest && Math.hypot(target.x - lastTargetX, target.y - lastTargetY) > TARGET_MOVE_YARDS;
        if (!hasDest || targetMoved) {
            if (!routeToReach(c, mx, my, mz, melee ? reach : stop, slope, sq)) {
                return heldUp(c);
            }
            lastTargetX = target.x;
            lastTargetY = target.y;
            hasDest = true;
            // Already at the end of what it can walk: nothing to send.
            splineSent = pathRest.isEmpty() && arrived(c);
        } else if (arrived(c)) {
            if (nextPathPoint()) {
                splineSent = false;
            } else if (readyToSend()) {
                hasDest = false;
            }
        }
        if (melee && splineSent && !splineActive && flat <= reach) {
            // The way ends here, and this is near enough to hit.
            return faceAngleOnWire(c, target);
        }
        byte[] spline = null;
        if (!splineSent && readyToSend()) {
            List<Waypoint> points = launchedPoints();
            beginRoute(c, points, chaseSpeed);
            // NORMAL run (not FACING_TARGET): 8606 FACING_TARGET tracks the guid until
            // MonsterMoveStop; a missed death-stop left corpses spinning toward the looter.
            // Path already aims at the melee point; in-melee uses MonsterMoveFacingAngle.
            spline = emitPoints(c, points, chaseSpeed, 0);
            splineSent = true;
            faceSent = true;
            facingTargetBound = false;
            lastFaceO = angleTo(c, target);
            pathRest.clear();
        }
        if (splineActive) {
            splineElapsedMs += diffMs;
        }
        byte[] blocked = advance(c, destX, destY, destZ, splineActive ? splineSpeed : chaseSpeed, diffMs, sq, target);
        return blocked != null || recheckMs > 0 ? blocked : spline;
    }

    /** Which part of {@code yards} is left over the ground when the slope at the victim takes the rest. */
    private float overTheGround(Creature c, float yards, double nx, double ny, SurfaceQuery sq) {
        SurfaceResult ground = sq.query(c.mapId, target.x - (float) nx * yards, target.y - (float) ny * yards, target.z,
                c.inhabitType);
        double rise = target.z - SurfaceQuery.resolveOrHint(ground, target.z);
        return Math.max(STEEPEST, (float) (yards / Math.hypot(yards, rise)));
    }

    /**
     * No way to the victim from here: it stands still and keeps the chase, so it goes on once the victim or the way
     * has changed.
     *
     * @return MonsterMoveStop, or null when the client never saw it run
     */
    private byte[] heldUp(Creature c) {
        c.chaseUnreachable = true;
        recheckMs = CHASE_RECHECK_MS;
        clearSpline();
        hasDest = false;
        splineSent = false;
        return ranBefore ? emitStopPacket(c) : null;
    }

    /**
     * The point at arm's length can lie inside a tree or a rock, and the mesh then ends on the near side of it, too far
     * away to hit. ChaseMovementGenerator::_setLocation goes for the victim itself, so that is the second try. A route
     * that still ends out of reach is walked, but the victim counts as unreachable. For {@code blows} the floor above or
     * below the victim is out of reach too.
     */
    private boolean routeToReach(Creature c, float mx, float my, float mz, float stop, boolean blows, SurfaceQuery sq) {
        boolean found = applyNavPath(c, mx, my, mz, false, false, sq);
        if (found && endsWithin(c, stop, blows)) {
            c.chaseUnreachable = false;
            return true;
        }
        if (applyNavPath(c, target.x, target.y, target.z, false, false, sq)) {
            c.chaseUnreachable = !endsWithin(c, stop, blows);
            return true;
        }
        c.chaseUnreachable = true;
        return found && applyNavPath(c, mx, my, mz, false, false, sq);
    }

    private boolean endsWithin(Creature c, float reach, boolean blows) {
        Waypoint end = pathRest.isEmpty() ? new Waypoint(destX, destY, destZ) : pathRest.get(pathRest.size() - 1);
        return Math.hypot(target.x - end.x(), target.y - end.y()) <= reach
                && (!blows || onLevelWith(c, end.x(), end.y(), end.z(), target));
    }

    /**
     * ChaseMovementGenerator::RequiresNewPosition and CutPath: it stays where it can shoot from, and once it has to
     * move it comes somewhat closer than needed. Without sight it walks on towards the victim.
     */
    private float shootingStop(Creature c, double dist) {
        if (!sees(c, target)) {
            if (hasDest && arrived(c)) {
                hasDest = false;
            }
            return MeleeReach.meleeRange(c, target);
        }
        float closer = Math.max(shootDistance * CHASE_MOVE_CLOSER + reaches(c, target) * CHASE_DEFAULT_RANGE,
                MeleeReach.meleeRange(c, target));
        boolean stands = !splineActive && dist <= shootDistance + reaches(c, target);
        return stands ? (float) dist + CHASE_MARGIN : closer;
    }

    private byte[] updateStepBack(Creature c, int diffMs, SurfaceQuery sq) {
        byte[] spline = null;
        if (!hasDest) {
            double away = Math.atan2(c.y - target.y, c.x - target.x);
            float x = target.x + (float) Math.cos(away) * backOff;
            float y = target.y + (float) Math.sin(away) * backOff;
            float z = SurfaceQuery.resolveOrHint(sq.query(c.mapId, x, y, c.z, c.inhabitType), c.z);
            if (!applyNavPath(c, x, y, z, false, false, sq)) {
                moveChase(target);
                return null;
            }
            hasDest = true;
            List<Waypoint> points = launchedPoints();
            beginRoute(c, points, UpdateBuilder.RUN);
            spline = emitPoints(c, points, UpdateBuilder.RUN, 0);
            pathRest.clear();
        }
        splineElapsedMs += diffMs;
        Unit victim = target;
        byte[] blocked = advance(c, destX, destY, destZ, UpdateBuilder.RUN, diffMs, sq, null);
        if (blocked != null || recheckMs > 0) {
            c.chaseUnreachable = false;
            moveChase(victim);
            return blocked;
        }
        if (arrived(c)) {
            moveChase(victim);
        }
        return spline;
    }

    private byte[] updateHome(Creature c, int diffMs, SurfaceQuery sq) {
        sincePacketMs += diffMs;
        if (!hasDest) {
            if (!applyNavPath(c, c.homeX(), c.homeY(), c.homeZ(), true, false, sq)) {
                return stop(c, sq);
            }
            hasDest = true;
        } else if (arrived(c) && nextPathPoint()) {
            splineSent = false;
        }
        byte[] spline = null;
        if (!splineSent && readyToSend()) {
            List<Waypoint> points = launchedPoints();
            beginRoute(c, points, UpdateBuilder.RUN);
            spline = emitPoints(c, points, UpdateBuilder.RUN, 0);
            splineSent = true;
            pathRest.clear();
        }
        if (splineActive) {
            splineElapsedMs += diffMs;
        }
        byte[] blocked = advance(c, destX, destY, destZ, UpdateBuilder.RUN, diffMs, sq, null);
        if (blocked != null) {
            return blocked;
        }
        if (arrived(c) && pathRest.isEmpty()) {
            c.relocate(c.homeX(), c.homeY(), c.homeZ(), c.homeO());
            clearSpline();
        }
        return spline;
    }

    /**
     * One walk spline per node (CMaNGOS SendNextWayPointPath without merging zero-delay nodes).
     * DB routes are authored on the ground: no wall/hole stop, z follows the surface.
     */
    private byte[] updateWaypoint(Creature c, int diffMs, SurfaceQuery sq) {
        if (wpPath.isEmpty() || wpPaused) {
            return null;
        }
        if (wpWaitMs > 0) {
            wpWaitMs -= diffMs;
            if (wpWaitMs > 0) {
                return null;
            }
            wpWaitMs = 0;
        }
        byte[] spline = null;
        WaypointNode node = wpPath.get(wpIndex);
        if (!hasDest) {
            wpSpeed = scriptSpeed();
            beginSpline(c, node.x(), node.y(), node.z(), wpSpeed);
            hasDest = true;
            spline = monsterMove(c, List.of(new Waypoint(node.x(), node.y(), node.z())), wpSpeed, 0,
                    nextSplineId++);
        }
        splineElapsedMs += diffMs;
        float length = horizontalLength(route);
        float travel = Math.min(length, routeTravelled + wpSpeed * (diffMs / 1000f));
        float[] at = pointAlongHorizontal(route, travel);
        SurfaceResult ground = sq.query(c.mapId, at[0], at[1], at[2], c.inhabitType);
        c.relocate(at[0], at[1], SurfaceQuery.resolveOrHint(ground, at[2]), heading(route, travel));
        routeTravelled = travel;
        rememberWaypointReset(c);
        if (travel < length) {
            return spline;
        }
        byte[] face = arriveWaypoint(c, node);
        return spline != null ? spline : face;
    }

    /** CMaNGOS OnArrived: reset point, script, wait, next node (last → first). */
    private byte[] arriveWaypoint(Creature c, WaypointNode node) {
        clearSpline();
        hasDest = false;
        c.relocate(node.x(), node.y(), node.z(), node.hasOrientation() ? node.o() : c.o);
        rememberWaypointReset(c);
        wpArrivedScript = node.scriptId();
        int wait = node.waitMs();
        if (wait == 0 && wpPath.size() == 1) {
            wait = SINGLE_POINT_WAIT_MS;
        }
        wpWaitMs = wait;
        wpLastReached = wpIndex + 1;
        wpIndex = (wpIndex + 1) % wpPath.size();
        if (wpOnce && wpIndex == 0) {
            type = IDLE;
        }
        if (wait > 0 && node.hasOrientation()) {
            return monsterMoveFacingAngle(c, node.o(), nextSplineId++);
        }
        return null;
    }

    /** Position follows the clock of the client spline; a scripted walk ignores walls, as in CMaNGOS. */
    private byte[] updatePoint(Creature c, int diffMs, SurfaceQuery sq) {
        byte[] spline = null;
        if (!hasDest) {
            List<Waypoint> points = new ArrayList<>();
            if (applyNavPath(c, pointDest.x(), pointDest.y(), pointDest.z(), true, false, sq)) {
                points.addAll(launchedPoints());
                points.remove(points.size() - 1);
            }
            points.add(pointDest);
            pathRest.clear();
            beginRoute(c, points, pointSpeed);
            hasDest = true;
            spline = monsterMove(c, points, pointSpeed, 0, nextSplineId++);
        }
        splineElapsedMs += diffMs;
        float share = Math.min(1f, splineElapsedMs / (float) splineDurationMs);
        float travel = horizontalLength(route) * share;
        float[] at = pointAlongHorizontal(route, travel);
        SurfaceResult ground = sq.query(c.mapId, at[0], at[1], at[2], c.inhabitType);
        c.relocate(at[0], at[1], SurfaceQuery.resolveOrHint(ground, at[2]), heading(route, travel));
        if (share < 1f) {
            return spline;
        }
        c.relocate(pointDest.x(), pointDest.y(), pointDest.z(), Float.isNaN(pointO) ? c.o : pointO);
        moveIdle();
        pointArrived = true;
        return spline != null || Float.isNaN(pointO) ? spline : monsterMoveFacingAngle(c, pointO, nextSplineId++);
    }

    private void rememberWaypointReset(Creature c) {
        wpHasReset = true;
        wpResetX = c.x;
        wpResetY = c.y;
        wpResetZ = c.z;
        wpResetO = c.o;
    }

    public boolean homeArrived(Creature c) {
        return type == HOME && c != null && arrived(c);
    }

    private byte[] updateFlee(Creature c, int diffMs, SurfaceQuery sq) {
        int kind = type;
        if (c.control.stunAuraCount() > 0 || c.rooted()) {
            boolean running = splineActive;
            if (!running) {
                return null;
            }
            byte[] halt = stop(c, sq);
            type = kind;
            return halt;
        }
        byte[] packet = updateRandom(c, diffMs, sq);
        if (type != kind) {
            type = kind;
            fleeWaitMs = FLEE_PAUSE_MS;
        }
        return packet;
    }

    /** FleeingMovementGenerator::_setLocation. */
    private boolean pickFleeDest(Creature c, int diffMs, SurfaceQuery sq) {
        fleeWaitMs -= diffMs;
        if (fleeWaitMs > 0) {
            return false;
        }
        if (type == FLEE) {
            fleeRadius(c);
        }
        fleeWaitMs = FLEE_PAUSE_MS;
        if (!pickDest(c, sq)) {
            return false;
        }
        Waypoint end = pathRest.isEmpty() ? new Waypoint(destX, destY, destZ) : pathRest.getLast();
        if (!applyNavPath(c, end.x(), end.y(), end.z(), false, false, sq)) {
            hasDest = false;
            return false;
        }
        fleeWaitMs += (int) (rng.getAsDouble() * 1_000);
        return true;
    }

    private void fleeRadius(Creature c) {
        double gone = Math.hypot(c.x - wanderX, c.y - wanderY);
        double roll = rng.getAsDouble();
        if (gone < QUIET_NEAR) {
            wanderRadius = (float) ((0.4 + 0.9 * roll) * (QUIET_NEAR - gone));
        } else {
            wanderRadius = (float) ((gone > QUIET_FAR ? 0.4 + 0.6 * roll : 0.6 + 0.6 * roll) * (QUIET_FAR - QUIET_NEAR));
        }
    }

    /** A creature below 30% health runs slower: MoveSplineInit::SetCombatSlowed. */
    private float fleeSpeed(Creature c) {
        float health = c.maxHealth() <= 0 ? 100f : c.health() * 100f / c.maxHealth();
        return runSpeed * (1f - (30f - Math.min(health, 30f)) * 1.67f / 100f);
    }

    private byte[] updateRandom(Creature c, int diffMs, SurfaceQuery sq) {
        if (wanderRadius <= 0) {
            return null;
        }
        byte[] spline = null;
        if (!hasDest || arrived(c)) {
            if (arrived(c) && nextPathPoint()) {
                beginSpline(c, destX, destY, destZ, roamSpeed);
                spline = monsterMove(c, destX, destY, destZ, roamSpeed);
                splineSent = true;
            } else if (!(frightened() ? pickFleeDest(c, diffMs, sq) : pickAllowedDest(c, diffMs, sq))) {
                return null;
            } else {
                roamSpeed = type == FLEE ? fleeSpeed(c) : UpdateBuilder.WALK;
                List<Waypoint> points = launchedPoints();
                beginRoute(c, points, roamSpeed);
                spline = monsterMove(c, points, roamSpeed, 0, nextSplineId++);
                splineSent = true;
                pathRest.clear();
            }
        }
        if (splineActive) {
            splineElapsedMs += diffMs;
        }
        byte[] blocked = advance(c, destX, destY, destZ, roamSpeed, diffMs, sq, null);
        return blocked != null ? blocked : spline;
    }

    private void beginSpline(Creature c, float toX, float toY, float toZ, float speed) {
        beginRoute(c, List.of(new Waypoint(toX, toY, toZ)), speed);
    }

    /** Walk every waypoint. Position follows the polyline and does not jump to the end. */
    private void beginRoute(Creature c, List<Waypoint> points, float speed) {
        route.clear();
        route.add(new Waypoint(c.x, c.y, c.z));
        route.addAll(points);
        routeTravelled = 0f;
        Waypoint end = route.get(route.size() - 1);
        splineFromX = c.x;
        splineFromY = c.y;
        splineFromZ = c.z;
        destX = end.x();
        destY = end.y();
        destZ = end.z();
        float dist = pathLength(route);
        splineDurationMs = Math.max(1, (int) (dist / Math.max(1e-3f, speed) * 1000f));
        splineElapsedMs = 0;
        splineSpeed = speed;
        splineActive = true;
    }

    /** CMaNGOS MoveSpline::ComputePosition along the launched polyline. */
    private void syncSplinePosition(Creature c, SurfaceQuery sq) {
        if (route.size() < 2) {
            float t = Math.min(1f, splineElapsedMs / (float) splineDurationMs);
            float x = splineFromX + (destX - splineFromX) * t;
            float y = splineFromY + (destY - splineFromY) * t;
            float z = splineFromZ + (destZ - splineFromZ) * t;
            if (stepCrossesWall(c, x, y, z, sq)) {
                return;
            }
            SurfaceResult ground = sq.query(c.mapId, x, y, z, c.inhabitType);
            c.relocate(x, y, SurfaceQuery.resolveOrHint(ground, z), c.o);
            return;
        }
        float travel = horizontalLength(route) * Math.min(1f, splineElapsedMs / (float) splineDurationMs);
        float[] at = pointAlongHorizontal(route, travel);
        if (stepCrossesWall(c, at[0], at[1], at[2], sq)) {
            return;
        }
        SurfaceResult ground = sq.query(c.mapId, at[0], at[1], at[2], c.inhabitType);
        c.relocate(at[0], at[1], SurfaceQuery.resolveOrHint(ground, at[2]), c.o);
    }

    private void clearSpline() {
        splineActive = false;
        splineElapsedMs = 0;
        splineDurationMs = 1;
        pathRest.clear();
        route.clear();
        routeTravelled = 0f;
    }

    /** @return MonsterMoveStop when the ground or a wall blocks the step; otherwise null */
    private byte[] advance(Creature c, float toX, float toY, float toZ, float speed, int diffMs,
            SurfaceQuery sq, Unit faceToward) {
        if (route.size() >= 2) {
            float step = speed * (diffMs / 1000f);
            float length = horizontalLength(route);
            float travel = Math.min(length, routeTravelled + step);
            float[] at = pointAlongHorizontal(route, travel);
            SurfaceResult ground = sq.query(c.mapId, at[0], at[1], at[2], c.inhabitType);
            if (ground.blocksGroundMove() || stepCrossesWall(c, at[0], at[1], at[2], sq)) {
                clearSpline();
                return type == CHASE ? heldUp(c) : stop(c, sq);
            }
            float o = faceToward == null ? heading(route, travel) : angleTo(c, faceToward);
            c.relocate(at[0], at[1], SurfaceQuery.resolveOrHint(ground, at[2]), o);
            routeTravelled = travel;
            return null;
        }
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
            return type == CHASE ? heldUp(c) : stop(c, sq);
        }
        if (stepCrossesWall(c, nx, ny, hintZ, sq)) {
            clearSpline();
            return type == CHASE ? heldUp(c) : stop(c, sq);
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

    private byte[] emitPoints(Creature c, List<Waypoint> points, float speed, long faceGuid) {
        sincePacketMs = 0;
        sentPacket = true;
        return monsterMove(c, points, speed, faceGuid, nextSplineId++);
    }

    /**
     * What is left of the path, for a client that did not see it start.
     *
     * @return null when it stands still
     */
    public byte[] underway(Creature c) {
        if (!splineActive || splineElapsedMs >= splineDurationMs) {
            return null;
        }
        float walked = 0f;
        float done = horizontalLength(route) * splineElapsedMs / splineDurationMs;
        List<Waypoint> left = new ArrayList<>();
        for (int i = 1; i < route.size(); i++) {
            Waypoint a = route.get(i - 1);
            Waypoint b = route.get(i);
            walked += (float) Math.hypot(b.x() - a.x(), b.y() - a.y());
            if (walked > done) {
                left.add(b);
            }
        }
        return left.isEmpty() ? null : monsterMove(c, left, splineSpeed, 0, nextSplineId++);
    }

    private List<Waypoint> launchedPoints() {
        List<Waypoint> points = new ArrayList<>();
        points.add(new Waypoint(destX, destY, destZ));
        points.addAll(pathRest);
        return points;
    }

    /** Turn in place; the id follows the last spline. */
    public byte[] turnPacket(Creature c, float o) {
        return monsterMoveFacingAngle(c, o, nextSplineId++);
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

    /** A ground step must not pass a WMO, nor a doodad unless the mesh leads there. Missing vmaps stay open. */
    private boolean stepCrossesWall(Creature c, float nx, float ny, float nz, SurfaceQuery sq) {
        if (lineOfSight == null) {
            return false;
        }
        float fromZ = standZ(sq, c, c.x, c.y, c.z);
        float toZ = standZ(sq, c, nx, ny, nz);
        return !passes(c, c.x, c.y, fromZ, nx, ny, toZ);
    }

    /**
     * The ray at chest height also strikes a root or a stone that the mesh walks over (D-31), so on a mesh route only
     * a building stops it.
     */
    private boolean passes(Creature c, float x1, float y1, float z1, float x2, float y2, float z2) {
        return meshRoute ? lineOfSight.clear(c.mapId, x1, y1, z1, x2, y2, z2)
                : lineOfSight.clearMove(c.mapId, x1, y1, z1, x2, y2, z2);
    }

    /**
     * Same floor sample follow uses. A chase target on this storey lifts a body that is
     * under the tread. A target on another storey does not, or the ray would clear the floor. A mesh route knows its
     * own height: lifted to a victim that stands higher up, the ray would strike the roof of a cave.
     */
    private float standZ(SurfaceQuery sq, Creature c, float x, float y, float z) {
        if (meshRoute) {
            return z;
        }
        float master = c.z;
        if (target != null && Math.abs(target.z - c.z) <= LineOfSight.FLOOR_STEP_YARDS) {
            master = target.z;
        }
        return SurfaceQuery.allowedPositionZ(sq, c.mapId, x, y, z, master, c.inhabitType);
    }

    private boolean applyNavPath(Creature c, float tx, float ty, float tz, boolean forceDest,
            boolean straightLine, SurfaceQuery sq) {
        pathRest.clear();
        meshRoute = false;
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
        meshRoute = (r.type() & PathType.NORMAL) != 0;
        Waypoint first = r.points().get(0);
        if ((r.type() & PathType.SHORTCUT) != 0 && lineOfSight != null
                && !lineOfSight.canEngage(c.mapId, c.x, c.y, standZ(sq, c, c.x, c.y, c.z),
                        first.x(), first.y(), standZ(sq, c, first.x(), first.y(), first.z()))) {
            return false;
        }
        List<Waypoint> kept = trimBlocked(c, r.points(), sq);
        if (kept.isEmpty()) {
            return false;
        }
        destX = kept.get(0).x();
        destY = kept.get(0).y();
        destZ = kept.get(0).z();
        for (int i = 1; i < kept.size(); i++) {
            pathRest.add(kept.get(i));
        }
        return true;
    }

    /** Drop the point that starts a chord through an obstacle, and everything after it. */
    private List<Waypoint> trimBlocked(Creature c, List<Waypoint> points, SurfaceQuery sq) {
        if (lineOfSight == null) {
            return points;
        }
        List<Waypoint> kept = new ArrayList<>();
        float x = c.x;
        float y = c.y;
        float z = standZ(sq, c, c.x, c.y, c.z);
        for (Waypoint w : points) {
            float wz = standZ(sq, c, w.x(), w.y(), w.z());
            if (!passes(c, x, y, z, w.x(), w.y(), wz)) {
                break;
            }
            kept.add(w);
            x = w.x();
            y = w.y();
            z = wz;
        }
        return kept;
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
    private boolean pickAllowedDest(Creature c, int diffMs, SurfaceQuery sq) {
        if (roamRule == null) {
            return pickDest(c, sq);
        }
        roamWaitMs -= diffMs;
        if (roamWaitMs > 0) {
            return false;
        }
        for (int attempt = 0; attempt < ROAM_TRIES; attempt++) {
            if (!pickDest(c, sq)) {
                break;
            }
            float endX = pathRest.isEmpty() ? destX : pathRest.get(pathRest.size() - 1).x();
            float endY = pathRest.isEmpty() ? destY : pathRest.get(pathRest.size() - 1).y();
            if (roamRule.allows(c, endX, endY)) {
                roamWaitMs = 0;
                return true;
            }
            pathRest.clear();
        }
        hasDest = false;
        roamWaitMs = ROAM_RETRY_MS;
        return false;
    }

    private boolean pickDest(Creature c, SurfaceQuery sq) {
        meshRoute = false;
        float aroundX = wanderAroundPoint ? wanderX : c.spawnX;
        float aroundY = wanderAroundPoint ? wanderY : c.spawnY;
        float aroundZ = wanderAroundPoint ? wanderZ : c.spawnZ;
        if (!CreatureGrounding.canFly(c.inhabitType)) {
            PathFinder.Result r = pathFinder.randomPoint(c.mapId, aroundX, aroundY, aroundZ, wanderRadius, rng);
            if (r.nopath()) {
                hasDest = false;
                return false;
            }
            if (r.usable() && !r.points().isEmpty()) {
                meshRoute = (r.type() & PathType.NORMAL) != 0;
                // The mesh knows the way from the home point; the creature may stand elsewhere by now.
                Waypoint first = meshRoute ? r.points().getLast() : r.points().get(0);
                SurfaceResult ground = sq.query(c.mapId, first.x(), first.y(), first.z(), c.inhabitType);
                if (ground.blocksGroundMove()) {
                    hasDest = false;
                    return false;
                }
                if (meshRoute) {
                    hasDest = applyNavPath(c, first.x(), first.y(), first.z(), false, false, sq);
                    return hasDest;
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
            float x = aroundX + (float) (Math.cos(angle) * radius);
            float y = aroundY + (float) (Math.sin(angle) * radius);
            SurfaceResult ground = sq.query(c.mapId, x, y, aroundZ, c.inhabitType);
            if (ground.blocksGroundMove()) {
                continue;
            }
            destX = x;
            destY = y;
            destZ = SurfaceQuery.resolveOrHint(ground, aroundZ);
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
        return monsterMove(c, List.of(new Waypoint(destX, destY, destZ)), speed, faceGuid, splineId);
    }

    public static byte[] monsterMove(Creature c, List<Waypoint> points, float speed) {
        return monsterMove(c, points, speed, 0, 1);
    }

    /**
     * CMaNGOS WriteLinearPath: {@code last_idx}, absolute destination, then packed offsets
     * for the points between the start and the destination. One point stays count 1 plus XYZ.
     */
    static byte[] monsterMove(Unit c, List<Waypoint> points, float speed, long faceGuid, int splineId) {
        float dist = pathLength(c.x, c.y, c.z, points);
        int duration = Math.max(1, (int) (dist / Math.max(1e-3f, speed) * 1000f));
        WowBuffer b = new WowBuffer(64 + points.size() * 4);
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
        // MoveSplineInit::SetWalk(true): no Runmode flag, the client plays the walk animation.
        boolean strolls = c instanceof Creature walker && walker.motion.type == POINT && walker.motion.strolling;
        b.putU32(speed > c.speeds.walkSpeed() && !strolls ? TaxiHandler.SPLINE_FLAG_RUNMODE : 0);
        b.putU32(duration);
        writeLinearPath(b, c.x, c.y, c.z, points);
        return b.array();
    }

    /** MotionMaster::MoveCharge: a run along {@code points} that ends facing the target. */
    public static byte[] chargeMove(Unit c, List<Waypoint> points, float speed, long faceGuid) {
        return monsterMove(c, points, speed, faceGuid, CHARGE_SPLINES.incrementAndGet());
    }

    static void writeLinearPath(WowBuffer b, float sx, float sy, float sz, List<Waypoint> points) {
        Waypoint dest = points.get(points.size() - 1);
        int lastIdx = points.size();
        b.putU32(lastIdx);
        b.putFloat(dest.x());
        b.putFloat(dest.y());
        b.putFloat(dest.z());
        if (lastIdx <= 1) {
            return;
        }
        float midX = (sx + dest.x()) * 0.5f;
        float midY = (sy + dest.y()) * 0.5f;
        float midZ = (sz + dest.z()) * 0.5f;
        for (int i = 0; i < points.size() - 1; i++) {
            Waypoint p = points.get(i);
            b.putU32(packXyz(midX - p.x(), midY - p.y(), midZ - p.z()));
        }
    }

    /** CMaNGOS ByteBuffer::appendPackXYZ. */
    static int packXyz(float x, float y, float z) {
        int packed = ((int) (x / 0.25f)) & 0x7FF;
        packed |= (((int) (y / 0.25f)) & 0x7FF) << 11;
        packed |= (((int) (z / 0.25f)) & 0x3FF) << 22;
        return packed;
    }

    private static float pathLength(float sx, float sy, float sz, List<Waypoint> points) {
        float dist = 0f;
        float x = sx;
        float y = sy;
        float z = sz;
        for (Waypoint p : points) {
            float dx = p.x() - x;
            float dy = p.y() - y;
            float dz = p.z() - z;
            dist += (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            x = p.x();
            y = p.y();
            z = p.z();
        }
        return dist;
    }

    private static float pathLength(List<Waypoint> route) {
        if (route.size() < 2) {
            return 0f;
        }
        return pathLength(route.get(0).x(), route.get(0).y(), route.get(0).z(), route.subList(1, route.size()));
    }

    private static float horizontalLength(List<Waypoint> route) {
        float dist = 0f;
        for (int i = 1; i < route.size(); i++) {
            Waypoint a = route.get(i - 1);
            Waypoint b = route.get(i);
            dist += (float) Math.hypot(b.x() - a.x(), b.y() - a.y());
        }
        return dist;
    }

    /** Run speed is horizontal. Z is interpolated along the same fraction of each segment. */
    private static float[] pointAlongHorizontal(List<Waypoint> route, float travel) {
        float left = Math.max(0f, travel);
        Waypoint a = route.get(0);
        for (int i = 1; i < route.size(); i++) {
            Waypoint b = route.get(i);
            float dx = b.x() - a.x();
            float dy = b.y() - a.y();
            float seg = (float) Math.hypot(dx, dy);
            if (left <= seg || i == route.size() - 1) {
                float t = seg < 1e-4f ? 1f : Math.min(1f, left / seg);
                return new float[] {a.x() + dx * t, a.y() + dy * t, a.z() + (b.z() - a.z()) * t};
            }
            left -= seg;
            a = b;
        }
        Waypoint end = route.get(route.size() - 1);
        return new float[] {end.x(), end.y(), end.z()};
    }

    private static float heading(List<Waypoint> route, float travel) {
        float[] at = pointAlongHorizontal(route, travel);
        float[] ahead = pointAlongHorizontal(route, travel + 0.05f);
        float ang = (float) Math.atan2(ahead[1] - at[1], ahead[0] - at[0]);
        return ang >= 0 ? ang : (float) (Math.PI * 2 + ang);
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
