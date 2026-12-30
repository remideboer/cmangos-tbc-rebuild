package org.tbc.world.map;

import org.tbc.world.entity.Entity;
import org.tbc.world.vmap.VMapManager;

/**
 * Whether a unit can see another, or walk straight up to it, or whether something is in between. CMaNGOS
 * VMapManager2::isInLineOfSight. Without vmaps nothing is ever in between. For starting a fight it looks along the
 * ground too, and for a floor between two heights.
 */
public final class LineOfSight {
    /** ObjectDefines.h DEFAULT_COLLISION_HEIGHT. Feet-level rays must not strike the floor stood on. */
    public static final float DEFAULT_COLLISION_HEIGHT = 2.03128f;
    /** Vertical gap above which a vmap hit between the two feet is another storey. */
    public static final float FLOOR_STEP_YARDS = 5f;
    private static final float FLOOR_MARGIN = 0.5f;

    /** True when the segment does not hit static geometry. {@code ignoreM2} skips doodads. */
    @FunctionalInterface
    public interface Ray {
        boolean clear(int mapId, float x1, float y1, float z1, float x2, float y2, float z2, boolean ignoreM2);
    }

    /** First surface at or below {@code z}, or {@link Terrain#INVALID}. */
    @FunctionalInterface
    public interface Height {
        float below(int mapId, float x, float y, float z, float maxSearchDist);
    }

    private final Ray ray;
    private final Height height;

    public LineOfSight(VMapManager vmaps) {
        VMapManager maps = vmaps == null ? VMapManager.fromDataDir(null) : vmaps;
        this.ray = maps::isInLineOfSight;
        this.height = maps::getHeight;
    }

    /** Stub ray and downward height for tests and callers without a vmap tree. */
    public static LineOfSight probe(Ray ray, Height height) {
        return new LineOfSight(
                ray == null ? (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> true : ray,
                height == null ? (map, x, y, z, dist) -> Terrain.INVALID : height);
    }

    private LineOfSight(Ray ray, Height height) {
        this.ray = ray;
        this.height = height;
    }

    /** WorldObject::IsWithinLOSInMap with ignoreM2 (spell-style air ray). */
    public boolean clear(Entity a, Entity b) {
        if (a == null || b == null || a.mapId != b.mapId) {
            return false;
        }
        return clear(a.mapId, a.x, a.y, a.z, b.x, b.y, b.z);
    }

    /** Feet positions; both ends are raised by {@link #DEFAULT_COLLISION_HEIGHT}. */
    public boolean clear(int mapId, float x1, float y1, float z1, float x2, float y2, float z2) {
        float h = DEFAULT_COLLISION_HEIGHT;
        return ray.clear(mapId, x1, y1, z1 + h, x2, y2, z2 + h, true);
    }

    /**
     * Map::GetHitPosition static vmaps for one ground step. WMO and M2 both block.
     * Ends are raised so the ray does not strike the floor under the creature's feet.
     */
    public boolean clearMove(int mapId, float x1, float y1, float z1, float x2, float y2, float z2) {
        float h = DEFAULT_COLLISION_HEIGHT;
        return ray.clear(mapId, x1, y1, z1 + h, x2, y2, z2 + h, false);
    }

    /**
     * Aggro, chase shortcut, and companion prey. The step ray must be clear, and a floor
     * must not sit between the two heights. Missing vmap height does not invent a floor.
     */
    public boolean canEngage(Entity a, Entity b) {
        if (a == null || b == null || a.mapId != b.mapId) {
            return false;
        }
        return canEngage(a.mapId, a.x, a.y, a.z, b.x, b.y, b.z);
    }

    public boolean canEngage(int mapId, float x1, float y1, float z1, float x2, float y2, float z2) {
        if (!clearMove(mapId, x1, y1, z1, x2, y2, z2)) {
            return false;
        }
        return !floorBetween(mapId, x1, y1, z1, x2, y2, z2);
    }

    /** No storey between the two feet. A missing vmap height is the same floor. */
    public boolean sameFloor(Entity a, Entity b) {
        if (a == null || b == null || a.mapId != b.mapId) {
            return false;
        }
        return !floorBetween(a.mapId, a.x, a.y, a.z, b.x, b.y, b.z);
    }

    private boolean floorBetween(int mapId, float x1, float y1, float z1, float x2, float y2, float z2) {
        float high = Math.max(z1, z2);
        float low = Math.min(z1, z2);
        if (high - low <= FLOOR_STEP_YARDS) {
            return false;
        }
        float x = z1 <= z2 ? x1 : x2;
        float y = z1 <= z2 ? y1 : y2;
        float probed = height.below(mapId, x, y, high, high - low);
        if (!Float.isFinite(probed) || probed <= Terrain.INVALID + 1f) {
            return false;
        }
        return probed > low + FLOOR_MARGIN && probed < high - FLOOR_MARGIN;
    }
}
