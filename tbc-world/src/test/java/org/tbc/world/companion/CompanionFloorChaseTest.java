package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.Terrain;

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

    private static Creature at(long guid, float z) {
        Creature c = new Creature();
        c.guid = guid;
        c.mapId = 0;
        c.relocate(1f, 0f, z, 0f);
        return c;
    }
}
