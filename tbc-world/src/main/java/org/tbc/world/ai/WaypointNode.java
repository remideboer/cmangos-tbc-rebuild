package org.tbc.world.ai;

/**
 * One creature_movement / creature_movement_template row (CMaNGOS WaypointNode).
 *
 * @param o        Orientation; NaN when the row holds 100 (no facing)
 * @param waitMs   WaitTime in ms after arriving
 * @param scriptId dbscripts_on_creature_movement id, 0 = none
 */
public record WaypointNode(float x, float y, float z, float o, int waitMs, int scriptId) {
    /** creature_movement.Orientation 100 = keep the heading of the walk. */
    public static final float NO_ORIENTATION_DB = 100f;

    public boolean hasOrientation() {
        return !Float.isNaN(o);
    }
}
