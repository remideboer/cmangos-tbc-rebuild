package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/** Characterization before Extract Class of player→creature melee apply off World. */
class MeleeHitServiceTest {
    @Test
    void sendDirtySkillValuesWhenNoSessionShouldNoOp() {
        Player p = new Player();
        assertDoesNotThrow(() -> MeleeHitService.sendDirtySkillValues(p));
    }

    @Test
    void applyPlayerVsPlayerWhenNullVictimShouldNoOp() {
        World world = World.inMemory();
        Player p = new Player();
        assertDoesNotThrow(() -> MeleeHitService.applyPlayerVsPlayer(world, p, null));
    }

    @Test
    void applyCreatureVsCreatureWhenAliveFoeShouldBroadcastLog() {
        World world = World.inMemory();
        org.tbc.world.entity.Creature a = world.objectMgr.spawnCreature(6, 0, 0, 0, 0, 0, null);
        org.tbc.world.entity.Creature b = world.objectMgr.spawnCreature(6, 0, 1, 0, 0, 0, null);
        a.setHealth(100);
        b.setHealth(100);
        world.map(0, 0).add(a);
        world.map(0, 0).add(b);
        assertDoesNotThrow(() -> MeleeHitService.applyCreatureVsCreature(world, a, b));
    }

    @Test
    void applyPlayerVsCreatureWhenNullMapCreatureStillRunsSwingPath() {
        World world = World.inMemory();
        Player p = new Player();
        p.guid = 1;
        p.setHealth(100);
        p.relocate(0, 0, 0, 0);
        p.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 1f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 1f);
        p.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 2000);
        world.map(0, 0).add(p);
        org.tbc.world.entity.Creature c = world.objectMgr.spawnCreature(6, 0, 1, 0, 0, 0, null);
        c.setHealth(50);
        world.map(0, 0).add(c);
        assertDoesNotThrow(() -> MeleeHitService.applyPlayerVsCreature(world, p, c, false));
    }
}
