package org.tbc.world.map;

import org.tbc.world.entity.Entity;
import org.tbc.world.vmap.VMapManager;

/** VMapManager2::isInLineOfSight. Missing vmaps stay clear (C++ LOS calc disabled). */
public final class LineOfSight {
    /** ObjectDefines.h DEFAULT_COLLISION_HEIGHT. Feet-level rays must not strike the floor stood on. */
    public static final float DEFAULT_COLLISION_HEIGHT = 2.03128f;

    private final VMapManager vmaps;

    public LineOfSight(VMapManager vmaps) {
        this.vmaps = vmaps;
    }

    /** WorldObject::IsWithinLOSInMap with ignoreM2 (aggro and OOC LOS). */
    public boolean clear(Entity a, Entity b) {
        if (a.mapId != b.mapId) {
            return false;
        }
        return clear(a.mapId, a.x, a.y, a.z, b.x, b.y, b.z);
    }

    /** Feet positions; both ends are raised by {@link #DEFAULT_COLLISION_HEIGHT}. */
    public boolean clear(int mapId, float x1, float y1, float z1, float x2, float y2, float z2) {
        float h = DEFAULT_COLLISION_HEIGHT;
        return vmaps.isInLineOfSight(mapId, x1, y1, z1 + h, x2, y2, z2 + h, true);
    }

    /**
     * Map::GetHitPosition static vmaps for one ground step. WMO and M2 both block.
     * Ends are raised so the ray does not strike the floor under the creature's feet.
     */
    public boolean clearMove(int mapId, float x1, float y1, float z1, float x2, float y2, float z2) {
        float h = DEFAULT_COLLISION_HEIGHT;
        return vmaps.isInLineOfSight(mapId, x1, y1, z1 + h, x2, y2, z2 + h, false);
    }
}
