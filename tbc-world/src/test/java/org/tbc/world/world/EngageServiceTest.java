package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Characterization before Extract Class of AttackStart engage off World. */
class EngageServiceTest {
    @Test
    void creatureVsPlayerWhenNullShouldNoOp() {
        World world = World.inMemory();
        assertDoesNotThrow(() -> EngageService.creatureVsPlayer(world, null, new Player()));
        assertDoesNotThrow(() -> EngageService.creatureVsPlayer(world, new Creature(), null));
    }

    @Test
    void creatureVsCreatureWhenSameGuidShouldNoOp() {
        World world = World.inMemory();
        Creature c = world.objectMgr.spawnCreature(6, 0, 0, 0, 0, 0, null);
        c.setHealth(50);
        world.map(0, 0).add(c);
        EngageService.creatureVsCreature(world, c, c);
        assertFalse(c.inCombat);
    }
}
