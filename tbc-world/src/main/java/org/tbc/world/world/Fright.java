package org.tbc.world.world;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * A feared player, pet or companion runs about, a confused one staggers around, and the server does the steering:
 * CMaNGOS Unit::SetFleeing, Unit::SetConfused and AbstractRandomMovementGenerator.
 *
 * <p>Changes when: the server has to steer a unit in fear or confusion in another way. Creatures that flee are in
 * {@link Fleeing}.
 * <p>Works with: {@link CrowdControl} (who is in fear), {@link MotionMaster} (picks the way), {@code MovementHandler}
 * (ignores the steps of the client meanwhile), {@link Broadcaster} (shows the way).
 */
public final class Fright {
    /** A client passes over a spline whose number it has seen; this is far from those of charges and flights. */
    private static final int FIRST_SPLINE = 1_000_000;
    private static final int REVEAL_MS = 500;
    /** Whoever swims or flies has no ground to run on. */
    private static final int AFLOAT = MovementInfo.MOVEFLAG_SWIMMING | MovementInfo.MOVEFLAG_FLYING2;

    private Fright() {
    }

    static void tick(World world, GameMap map, int diff) {
        for (Player p : map.players()) {
            if (!p.teleportPending) {
                step(world, map, p, diff);
            }
        }
    }

    /** The server steers this player, so what its client says about the way does not count. */
    public static boolean steers(Player p) {
        return p.runner != null && p.runner.motion.frightened();
    }

    private static void step(World world, GameMap map, Player p, int diff) {
        int motion = p.taxiRide == null
                ? motionOf(p, (p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING) != 0)
                : MotionMaster.IDLE;
        if (motion == MotionMaster.IDLE) {
            if (steers(p)) {
                byte[] stop = p.runner.motion.stop(p.runner, world.surfaces());
                follow(world, map, p, stop);
                p.charms.updateClientControl(p, true);
            }
            return;
        }
        if (p.runner == null) {
            p.runner = new Creature();
            p.runner.guid = p.guid;
            p.runner.motion.numberSplinesFrom(FIRST_SPLINE);
        }
        Creature runner = p.runner;
        boolean moved = runner.mapId != p.mapId || runner.x != p.x || runner.y != p.y || runner.z != p.z;
        if (moved || runner.motion.type() != motion) {
            runner.mapId = p.mapId;
            runner.relocate(p.x, p.y, p.z, p.o);
            runner.motion.bindNavigation(world.pathFinder(), world.surfaces().lineOfSight());
            begin(runner, motion);
            p.charms.updateClientControl(p, false);
        }
        runner.setRooted(p.rooted() || p.control.stunAuraCount() > 0 || (p.movement.moveFlags & AFLOAT) != 0);
        p.movement.moveFlags &= ~MovementInfo.MOVEFLAG_MASK_MOVING_OR_TURN;
        runner.motion.runSpeed(p.runSpeed());
        follow(world, map, p, runner.motion.update(runner, diff, world.surfaces()));
        p.revealInMs -= diff;
        if (p.revealInMs <= 0 && p.session != null) {
            p.revealInMs = REVEAL_MS;
            p.session.revealNearby(world);
        }
    }

    /** The packet starts from where the player stood, so it goes out with the step it belongs to. */
    private static void follow(World world, GameMap map, Player p, byte[] packet) {
        float x = p.x;
        float y = p.y;
        p.relocate(p.runner.x, p.runner.y, p.runner.z, p.runner.o);
        map.reindex(p, x, y);
        if (packet != null) {
            Broadcaster.nearbyAndSelf(map, p, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, packet);
        }
    }

    /**
     * One step of a frightened pet or companion.
     *
     * @return false when it does not run: nothing scares it, or a stun alone keeps it here
     */
    static boolean runs(World world, GameMap map, Creature body, int diff) {
        int motion = motionOf(body, body.control.fearAuraCount() > 0);
        if (motion == MotionMaster.IDLE) {
            if (body.motion.frightened()) {
                show(map, body, body.motion.stop(body, world.surfaces()));
            }
            return false;
        }
        if (body.motion.type() != motion) {
            body.motion.bindNavigation(world.pathFinder(), world.surfaces().lineOfSight());
            CrowdControl.stand(world, map, body);
            begin(body, motion);
        }
        float x = body.x;
        float y = body.y;
        byte[] packet = body.motion.update(body, diff, world.surfaces());
        map.reindex(body, x, y);
        show(map, body, packet);
        return true;
    }

    private static void show(GameMap map, Creature body, byte[] packet) {
        if (packet != null) {
            Broadcaster.nearby(map, body, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, packet);
        }
    }

    private static void begin(Creature who, int motion) {
        if (motion == MotionMaster.CONFUSED) {
            who.motion.moveConfused(who);
        } else {
            who.motion.moveFlee(who);
        }
    }

    /** Confusion goes before fear. */
    private static int motionOf(Unit u, boolean afraid) {
        if (!u.alive()) {
            return MotionMaster.IDLE;
        }
        if ((u.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_CONFUSED) != 0) {
            return MotionMaster.CONFUSED;
        }
        return afraid ? MotionMaster.FLEE : MotionMaster.IDLE;
    }
}
