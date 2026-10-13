package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization: in-memory boot still seeds map 0 and wires catalogs. */
class WorldBootstrapTest {
    @Test
    void inMemoryWhenBootedShouldSeedStarterMobAndWireFactions() {
        World world = World.inMemory();
        assertNotNull(world.factions);
        assertNotNull(world.objectMgr);
        assertNotNull(world.spells);
        assertNotNull(world.gm);
        assertNotNull(world.config);
        GameMap map0 = world.map(0, 0);
        boolean hasKobold = false;
        for (Creature c : map0.creatures.values()) {
            if (c.entry == 6) {
                hasKobold = true;
                break;
            }
        }
        assertTrue(hasKobold, "empty catalog still places starter kobold 6 on map 0");
        assertFalse(world.objectMgr.creatures.isEmpty());
    }

    @Test
    void placesSpawnOnBootWhenMapNonNegativeShouldAlwaysPlace() {
        assertTrue(World.placesSpawnOnBoot(false, 0));
        assertTrue(World.placesSpawnOnBoot(true, 530));
    }
}
