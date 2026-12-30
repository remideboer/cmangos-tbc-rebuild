package org.tbc.world.entity;

import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.UpdateBuilder;

/**
 * Custom: how fast somebody goes who follows a player, so that it neither stops and starts nor falls behind.
 * docs/features/calm-pace.md
 */
public final class KeepingStep {
    private static final int MOVES = MovementInfo.MOVEFLAG_FORWARD | MovementInfo.MOVEFLAG_BACKWARD
            | MovementInfo.MOVEFLAG_STRAFE_LEFT | MovementInfo.MOVEFLAG_STRAFE_RIGHT;
    /** The client of a moving player tells its place twice a second. */
    private static final float HEARTBEAT_SECONDS = 0.5f;
    /** Yards that are still to go when the next place comes in, so that a late packet causes no stop. */
    private static final float SPARE = 1f;
    /** How much faster than its player it goes at most when that runs at full speed or more. */
    private static final float CATCHING_UP = 1.2f;
    private static final float SLOWEST_PART = 0.5f;
    private static final float WALKS_ALONG = 6f;

    private KeepingStep() {
    }

    public static boolean moves(Player p) {
        return has(p, MOVES);
    }

    /** In walk mode on the ground, on a mount too. */
    public static boolean walks(Player p) {
        return has(p, MovementInfo.MOVEFLAG_WALK_MODE)
                && !has(p, MovementInfo.MOVEFLAG_SWIMMING | MovementInfo.MOVEFLAG_FLYING2);
    }

    /** Yards a second that this player makes on foot, on a mount or in the water. */
    public static float pace(Player p) {
        if (has(p, MovementInfo.MOVEFLAG_SWIMMING)) {
            return has(p, MovementInfo.MOVEFLAG_BACKWARD) ? Math.min(UpdateBuilder.SWIM_BACK, p.speeds.swimSpeed()) : p.speeds.swimSpeed();
        }
        if (walks(p)) {
            return p.speeds.walkSpeed();
        }
        return has(p, MovementInfo.MOVEFLAG_BACKWARD) ? Math.min(UpdateBuilder.RUN_BACK, p.runSpeed()) : p.runSpeed();
    }

    /** The speed for {@code yards} to go behind a player that makes {@code pace}: who is near a walker walks along. */
    public static float speed(Player p, float pace, float yards) {
        return walks(p) && yards <= WALKS_ALONG ? pace : speed(pace, yards);
    }

    /**
     * The speed for {@code yards} to go. At the usual distance it is {@code pace}; farther away it is more, up to a run,
     * and closer less.
     */
    static float speed(float pace, float yards) {
        float usual = pace * HEARTBEAT_SECONDS + SPARE;
        float part = Math.max(SLOWEST_PART, yards / usual);
        return Math.min(pace * part, Math.max(UpdateBuilder.RUN, pace * CATCHING_UP));
    }

    /** How far the player gets before it is time for a new way; less than one step of its client. */
    public static float newWayAfter(float pace) {
        return pace * HEARTBEAT_SECONDS * 0.75f;
    }

    private static boolean has(Player p, int flags) {
        return p.movement != null && (p.movement.moveFlags & flags) != 0;
    }
}
