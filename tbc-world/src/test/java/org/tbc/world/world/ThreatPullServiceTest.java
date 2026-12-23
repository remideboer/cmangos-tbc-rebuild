package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Characterization before Extract Class of companion assist / pullOrRetarget off World. */
class ThreatPullServiceTest {
    @Test
    void pullOrRetargetWhenNullShouldNoOp() {
        World world = World.inMemory();
        assertDoesNotThrow(() -> ThreatPullService.pullOrRetarget(world, null, new Creature(), null));
    }

    @Test
    void pullOrRetargetWhenFreshShouldTagAndEngage() {
        World world = World.inMemory();
        Player p = new Player();
        p.guid = 11;
        p.setHealth(100);
        p.relocate(0, 0, 0, 0);
        world.map(0, 0).add(p);
        Creature prey = world.objectMgr.spawnCreature(6, 0, 1, 0, 0, 0, null);
        prey.setHealth(80);
        world.map(0, 0).add(prey);
        ThreatPullService.pullOrRetarget(world, p, prey, p);
        assertEquals(p.guid, prey.taggedBy);
    }

    @Test
    void companionAssistWhenNullShouldNoOp() {
        World world = World.inMemory();
        assertDoesNotThrow(() -> ThreatPullService.companionAssistMelee(world, null, null, null));
    }

    @Test
    void onCreatureAttackedBySpellWhenDamageZeroShouldNoOp() {
        World world = World.inMemory();
        Player p = new Player();
        Creature c = new Creature();
        c.setHealth(10);
        ThreatPullService.onCreatureAttackedBySpell(world, p, c, 0, 0);
        assertEquals(0, c.taggedBy);
    }
}
