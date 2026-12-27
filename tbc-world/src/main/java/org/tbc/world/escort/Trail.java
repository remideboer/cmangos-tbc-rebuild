package org.tbc.world.escort;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.UpdateBuilder;

/** The way of an NPC that follows a player to somebody or somewhere (CMaNGOS FollowerAI). */
final class Trail {
    /** PET_FOLLOW_DIST and the size of both. */
    private static final double BESIDE = 2;
    private static final double CLOSE_ENOUGH = 1.5;
    private static final int STEP_MS = 500;
    /** SpeedRun of nearly every template. */
    private static final float RUN = 8;

    private final Escort escort;
    private final Creature npc;
    private int stepMs;
    private boolean stopped;
    private boolean arrived;

    Trail(Escort escort) {
        this.escort = escort;
        npc = escort.npc;
    }

    /** Out of a fight. */
    void tick(int diff) {
        if (npc.evading || npc.motion.type() == MotionMaster.HOME) {
            return;
        }
        // After a fight it comes back to where that began, not to its spawn.
        npc.post = new Creature.Post(npc.x, npc.y, npc.z, npc.o);
        if (arrived) {
            return;
        }
        if (escort.plan.goal.reached(escort)) {
            arrived = true;
            stop();
            escort.plan.last.run(escort);
            return;
        }
        stepMs -= diff;
        if (stepMs <= 0 && !stopped) {
            stepMs = STEP_MS;
            step();
        }
    }

    private void step() {
        Player p = escort.guide();
        if (p == null) {
            return;
        }
        float x = (float) (p.x + BESIDE * Math.cos(p.o + Math.PI / 2));
        float y = (float) (p.y + BESIDE * Math.sin(p.o + Math.PI / 2));
        if (Math.hypot(x - npc.x, y - npc.y) <= CLOSE_ENOUGH) {
            return;
        }
        float z = SurfaceQuery.resolveOrHint(
                escort.world.surfaces().query(escort.map.mapId, x, y, p.z, npc.inhabitType), p.z);
        boolean walks = (p.movement.moveFlags & MovementInfo.MOVEFLAG_WALK_MODE) != 0;
        npc.motion.movePoint(x, y, z, Float.NaN, walks ? UpdateBuilder.WALK : RUN);
        npc.nextUpdateMs = 0;
    }

    /** SetFollowPaused, and the end of the way. */
    void stop() {
        stopped = true;
        escort.halt();
    }

    void goOn() {
        stopped = arrived;
        stepMs = 0;
    }

    boolean stopped() {
        return stopped;
    }

    boolean arrived() {
        return arrived;
    }
}
