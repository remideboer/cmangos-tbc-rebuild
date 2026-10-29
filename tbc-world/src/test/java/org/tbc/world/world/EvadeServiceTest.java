package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/** Characterization before Extract Class of EnterEvadeMode off World. */
class EvadeServiceTest {
    @Test
    void enterEvadeModeWhenCreaturePresentShouldNotThrow() {
        World world = World.inMemory();
        GameMap m = world.map(0, 0);
        Creature c = world.objectMgr.spawnCreature(6, 0, 0, 0, 0, 0, null);
        c.setHealth(40);
        m.add(c);
        assertDoesNotThrow(() -> EvadeService.enterEvadeMode(world, m, c, (cr, t, spell) -> {
        }));
    }

    @Test
    void retargetOrEvadeWhenCreatureNullShouldNoOp() {
        World world = World.inMemory();
        assertDoesNotThrow(() -> EvadeService.retargetOrEvadeAfterLostUnit(
                world, world.map(0, 0), null, null, (cr, t, spell) -> {
                }));
    }
}
