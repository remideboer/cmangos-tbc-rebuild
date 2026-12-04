package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.Terrain;
import org.tbc.world.vmap.VMapManager;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-COMP floor — a prey under a cave ceiling is not a chase target. */
class CompanionFloorChaseTest {
    @Test
    void mayChaseWhenPreyUnderFloorShouldBeFalse() {
        LineOfSight los = LineOfSight.probe(
                (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> true,
                (map, x, y, z, dist) -> 90f);
        Creature body = at(10, 100f);
        Creature prey = at(11, 80f);
        assertFalse(CompanionBehavior.mayChase(los, body, prey));
    }

    @Test
    void mayChaseWhenSameFloorShouldBeTrue() {
        LineOfSight los = LineOfSight.probe(
                (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> true,
                (map, x, y, z, dist) -> Terrain.INVALID);
        assertTrue(CompanionBehavior.mayChase(los, at(10, 10f), at(11, 10f)));
    }

    @Test
    void mayChaseWhenClearMoveHitsWallOnTheSameFloorShouldBeFalse() {
        LineOfSight los = LineOfSight.probe(
                (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> false,
                (map, x, y, z, dist) -> Terrain.INVALID);
        Creature body = at(10, 10f);
        Creature prey = at(11, 10f);
        prey.relocate(6f, 0f, 10f, 0f);
        assertFalse(CompanionBehavior.mayChase(los, body, prey));
    }

    /** A missing vmaps tile has no tree. That is open ground, not a wall. */
    @Test
    void mayChaseWhenVmapFileMissingShouldStayOpen() {
        LineOfSight los = new LineOfSight(VMapManager.fromDataDir(null));
        Creature body = at(10, 10f);
        Creature prey = at(11, 10f);
        prey.relocate(6f, 0f, 10f, 0f);
        assertTrue(CompanionBehavior.mayChase(los, body, prey));
    }

    private static Creature at(long guid, float z) {
        Creature c = new Creature();
        c.guid = guid;
        c.mapId = 0;
        c.relocate(1f, 0f, z, 0f);
        return c;
    }
}
