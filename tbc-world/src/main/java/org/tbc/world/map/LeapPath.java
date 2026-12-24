package org.tbc.world.map;

/**
 * Where a jump such as Blink ends (Spell::SetTargetMap, TARGET_LOCATION_CASTER_FRONT_LEAP). It walks the way in short
 * steps and stops before a wall, a steep slope and an edge.
 */
public final class LeapPath {
    private static final float STEP = 2f;
    private static final float FLOOR_AT_FEET = 3f;
    private static final float FLOOR_AHEAD = 4f;
    private static final float FLOOR_BELOW = 10f;
    private static final double STEEPEST = Math.toRadians(50);
    /** A swimmer hangs this far under the surface. */
    private static final float SWIM_DEPTH = 0.8f;
    /** The highest shore from which the way goes on over the water. */
    private static final float SHORE = 2f;

    /** The world around the jump. {@link Float#NaN} means that there is no such height. */
    public interface Ground {
        /** The floor within {@code range} yards of {@code z}. */
        float floor(float x, float y, float z, float range);

        /** The surface of the water. */
        float water(float x, float y);

        /** Nothing stands between two points on the ground. */
        boolean clear(Spot from, Spot to);
    }

    public record Spot(float x, float y, float z) {
    }

    private LeapPath() {
    }

    public static Spot end(Ground ground, Spot from, float angle, float yards) {
        int steps = (int) Math.ceil(yards / STEP);
        float dx = (float) Math.cos(angle) * yards / steps;
        float dy = (float) Math.sin(angle) * yards / steps;
        float floor = ground.floor(from.x, from.y, from.z, FLOOR_AT_FEET);
        boolean swims = from.z < ground.water(from.x, from.y);
        if (Float.isNaN(floor) && !swims) {
            return throughTheAir(ground, from, steps, dx, dy);
        }
        Spot at = swims ? from : new Spot(from.x, from.y, floor);
        float rise = 1f;
        for (int i = 0; i < steps; i++) {
            Spot next = step(ground, at, at.x + dx, at.y + dy, rise, swims);
            if (next == null || !ground.clear(at, next)) {
                break;
            }
            rise = (next.z - at.z) / 2;
            swims = next.z < ground.water(next.x, next.y);
            at = next;
        }
        return at;
    }

    /** The next place to stand or swim, or null when the way ends here. */
    private static Spot step(Ground ground, Spot at, float x, float y, float rise, boolean swims) {
        float floor = ground.floor(x, y, at.z + rise, FLOOR_AHEAD);
        float surface = ground.water(x, y) - SWIM_DEPTH;
        boolean onFloor = !Float.isNaN(floor) && !(floor < surface);
        if (onFloor) {
            boolean steep = Math.atan(Math.abs(floor - at.z) / STEP) > STEEPEST;
            return steep ? null : new Spot(x, y, floor);
        }
        if (Float.isNaN(surface) || !swims && at.z - surface > SHORE + SWIM_DEPTH) {
            return null;
        }
        return new Spot(x, y, Math.max(Math.min(at.z, surface), Float.isNaN(floor) ? -Float.MAX_VALUE : floor));
    }

    /** In a fall, or where the maps know no floor: straight on, and down on a floor that is near. */
    private static Spot throughTheAir(Ground ground, Spot from, int steps, float dx, float dy) {
        Spot at = from;
        for (int i = 0; i < steps; i++) {
            Spot next = new Spot(at.x + dx, at.y + dy, at.z);
            if (!ground.clear(at, next)) {
                break;
            }
            at = next;
        }
        float floor = ground.floor(at.x, at.y, at.z, FLOOR_BELOW);
        return Float.isNaN(floor) ? at : new Spot(at.x, at.y, floor);
    }
}
