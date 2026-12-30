package org.tbc.world.dbscript;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Steps that walk, turn or stop a creature.
 *
 * <p>Changes when: a script has to move a creature in a new way.
 * <p>Works with: {@link DbScripts} and {@link EventAiCommands} (call it for a step), {@link MotionMaster} (moves),
 * {@link ScriptTargets} (who), {@code Escort} and {@code NpcTalks} (pause an NPC with it).
 */
public final class MoveCommands {
    /** ForcedMovement. */
    private static final int FORCED_WALK = 1;
    private static final int FORCED_NONE = 0;
    /** SCRIPT_COMMAND_MOVEMENT types beside those of {@link MotionMaster}. */
    private static final int PATH_ONCE = 3;
    private static final int LINEAR = 4;
    private static final int PASS_TARGET = 0x1;
    private static final int SHARED_PATH = 0x2;
    private static final int CYCLIC = 0x8;
    private static final double SAME_PLACE = 0.5;

    private MoveCommands() {}

    static boolean run(World world, GameMap map, Step step, Entity source, Entity target) {
        switch (step.command()) {
            case ScriptCommand.MOVE_TO, ScriptCommand.MOVEMENT, ScriptCommand.SET_RUN, ScriptCommand.PAUSE_WAYPOINTS,
                    ScriptCommand.SET_FACING, ScriptCommand.MOVE_DYNAMIC -> {
                if (source instanceof Creature c && c.alive()) {
                    creature(world, map, step, c, target);
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private static void creature(World world, GameMap map, Step step, Creature c, Entity target) {
        switch (step.command()) {
            case ScriptCommand.MOVE_TO -> moveTo(world, map, step, c, target);
            case ScriptCommand.MOVEMENT -> movement(world, map, step, c, target);
            case ScriptCommand.SET_RUN -> c.motion.running(step.datalong() != 0);
            case ScriptCommand.PAUSE_WAYPOINTS -> pause(map, c, step.datalong() != 0);
            case ScriptCommand.SET_FACING -> {
                if (target != null) {
                    face(map, c, step.datalong() != 0 ? c.homeO() : angle(c, target));
                }
            }
            default -> moveDynamic(world, map, step, c, target);
        }
    }

    private static void moveTo(World world, GameMap map, Step step, Creature c, Entity target) {
        float speed = speed(c, step.datalong3(), step.speed());
        if (step.dataint() != 0) {
            walk(map, c, c.spawnX, c.spawnY, c.spawnZ, c.spawnO, speed, step.datalong(), target);
            return;
        }
        boolean nowhere = step.x() == 0 && step.y() == 0 && step.z() == 0;
        double left = Math.sqrt(Math.pow(step.x() - c.x, 2) + Math.pow(step.y() - c.y, 2)
                + Math.pow(step.z() - c.z, 2));
        if (nowhere || left < SAME_PLACE) {
            face(map, c, step.o());
        } else if (step.x() == 0 && step.y() == 0) {
            walk(map, c, c.x, c.y, c.z + step.z(), Float.NaN, speed, step.datalong(), target);
        } else if (ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            teleport(world, map, c, step.x(), step.y(), step.z(), step.o() != 0 ? step.o() : c.o);
        } else {
            walk(map, c, step.x(), step.y(), step.z(), step.o() == 0 ? Float.NaN : step.o(), speed, step.datalong(),
                    target);
        }
    }

    static float speed(Creature c, int forced, float speed) {
        if (speed > 0) {
            return speed;
        }
        return switch (forced) {
            case FORCED_NONE -> c.motion.scriptSpeed();
            case FORCED_WALK -> UpdateBuilder.WALK;
            default -> UpdateBuilder.RUN;
        };
    }

    private static void walk(GameMap map, Creature c, float x, float y, float z, float o, float speed, int relay,
                             Entity target) {
        c.motion.movePoint(x, y, z, o, speed);
        c.nextUpdateMs = 0;
        map.scriptStage.onArrival(c, relay, target);
    }

    static void arrived(World world, GameMap map, Creature c) {
        ScriptStage.Arrival arrival = map.scriptStage.takeArrival(c);
        goOn(world, map, c);
        if (arrival != null) {
            DbScripts.start(world, map, DbScriptStore.RELAY, arrival.relay(), c, arrival.target());
        }
    }

    private static void goOn(World world, GameMap map, Creature c) {
        Unit victim = c.inCombat ? world.maps.unitByGuid(map, c.victim) : null;
        if (victim == null) {
            c.startOocMotion();
        } else if (c.chases()) {
            c.motion.moveChase(victim);
        }
    }

    private static void movement(World world, GameMap map, Step step, Creature c, Entity target) {
        if (c.inCombat) {
            return;
        }
        boolean needsTarget = step.datalong() > MotionMaster.RANDOM && (step.datalong3() & PASS_TARGET) != 0;
        if (needsTarget && target == null) {
            return;
        }
        byte[] stop = c.motion.type() == MotionMaster.IDLE ? null : c.motion.stop(c, world.surfaces());
        sendMove(map, c, stop);
        if (step.dataint() != FORCED_NONE) {
            c.motion.running(step.dataint() != FORCED_WALK);
        }
        switch (step.datalong()) {
            case MotionMaster.IDLE -> c.scriptedMotion(MotionMaster.IDLE, 0, List.of());
            case MotionMaster.RANDOM -> wander(step, c);
            case MotionMaster.WAYPOINT, PATH_ONCE, LINEAR -> {
                List<WaypointNode> path = path(world, step, c);
                boolean loop = step.datalong() != PATH_ONCE || (step.datalong3() & CYCLIC) != 0;
                if (loop) {
                    c.scriptedMotion(MotionMaster.WAYPOINT, 0, step.datalong() == LINEAR ? thereAndBack(path) : path);
                    c.motion.moveWaypoint(null);
                    c.startOocMotion();
                } else {
                    c.scriptedMotion(MotionMaster.IDLE, 0, List.of());
                    c.motion.moveWaypointOnce(path);
                }
            }
            default -> { }
        }
        c.nextUpdateMs = 0;
    }

    private static void wander(Step step, Creature c) {
        float radius = step.datalong2() != 0 ? step.datalong2() : c.spawnDist;
        c.scriptedMotion(MotionMaster.RANDOM, radius, List.of());
        if (ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            c.motion.moveRandom(radius, c.x, c.y, c.z);
        } else {
            c.startOocMotion();
        }
    }

    private static List<WaypointNode> path(World world, Step step, Creature c) {
        if ((step.datalong3() & SHARED_PATH) != 0) {
            return world.objectMgr.waypoints.sharedPath(step.datalong2());
        }
        return step.datalong2() == 0 ? world.objectMgr.waypoints.pathFor(c.spawnId, c.entry)
                : world.objectMgr.waypoints.scriptedPath(c.entry, step.datalong2());
    }

    private static List<WaypointNode> thereAndBack(List<WaypointNode> path) {
        List<WaypointNode> out = new ArrayList<>(path);
        for (int i = path.size() - 2; i > 0; i--) {
            out.add(path.get(i));
        }
        return out;
    }

    private static void moveDynamic(World world, GameMap map, Step step, Creature c, Entity target) {
        if (target == null || c.inCombat) {
            return;
        }
        boolean additional = ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL);
        int max = step.datalong();
        float distance;
        double angle;
        if (max == 0) {
            if (target == c) {
                return;
            }
            distance = step.datalong3() + (additional || !(target instanceof Unit u) ? 0 : MeleeReach.meleeRange(c, u) / 2);
            angle = Math.atan2(c.y - target.y, c.x - target.x);
        } else {
            java.util.function.IntUnaryOperator random = world.objectMgr.dbScriptData.random;
            float share = random.applyAsInt(1001) / 1000f;
            distance = step.datalong2() + (max - step.datalong2()) * share;
            float direction = additional ? c.o + step.o() : step.o();
            angle = direction != 0 ? direction : random.applyAsInt(6284) / 1000.0;
        }
        float x = target.x + (float) Math.cos(angle) * distance;
        float y = target.y + (float) Math.sin(angle) * distance;
        var ground = world.surfaces().query(c.mapId, x, y, target.z, c.inhabitType);
        float z = org.tbc.world.map.SurfaceQuery.resolveOrHint(ground, target.z);
        walk(map, c, x, y, z, Float.NaN, speed(c, step.dataint(), 0), step.dataint2(), target);
    }

    private static double angleOf(double a) {
        return a < 0 ? a + 2 * Math.PI : a;
    }

    private static float angle(Entity from, Entity to) {
        return (float) angleOf(Math.atan2(to.y - from.y, to.x - from.x));
    }

    /** Unit::SetFacingTo. */
    public static void face(GameMap map, Creature c, float o) {
        c.relocate(c.x, c.y, c.z, o);
        sendMove(map, c, c.motion.turnPacket(c, o));
    }

    /** Unit::NearTeleportTo. In a fight it goes on chasing its victim from the new place. */
    public static void teleport(World world, GameMap map, Creature c, float x, float y, float z, float o) {
        float ox = c.x;
        float oy = c.y;
        c.motion.moveIdle();
        c.relocate(x, y, z, o);
        map.reindex(c, ox, oy);
        WowBuffer b = new WowBuffer(64);
        MovementInfo at = new MovementInfo();
        at.x = x;
        at.y = y;
        at.z = z;
        at.o = o;
        at.write(b, true, c.guid, (int) world.nowMs());
        ScriptSpace.send(map, c, GameMap.VISIBILITY, Opcodes.MSG_MOVE_TELEPORT, b.array());
        goOn(world, map, c);
    }

    /** PauseWaypoints and UnpauseWaypoints; the client sees it stop. */
    public static void pause(GameMap map, Creature c, boolean pause) {
        sendMove(map, c, c.motion.pauseWaypoints(c, pause));
    }

    /** It stands still where it is now, and goes on later with what it was doing. */
    public static void hold(World world, GameMap map, Creature c) {
        sendMove(map, c, c.motion.hold(c, world.surfaces()));
    }

    /** It stands still where it is now. */
    public static void halt(World world, GameMap map, Creature c) {
        sendMove(map, c, c.motion.stop(c, world.surfaces()));
    }

    private static void sendMove(GameMap map, Creature c, byte[] packet) {
        if (packet != null) {
            ScriptSpace.send(map, c, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, packet);
        }
    }
}
