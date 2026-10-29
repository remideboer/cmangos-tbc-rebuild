package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;

/** Characterization: null unit / null map are no-ops. */
class VisibilityServiceTest {
    @Test
    void updateObjectWhenNullUnitOrMapShouldNoOp() {
        VisibilityService.updateObject(null, null, 0, new ObjectMgr());
        VisibilityService.updateObject(new Player(), null, 0, new ObjectMgr());
    }
}
