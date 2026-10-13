package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins dead-branch ordering: expire → destroy → respawn → create/VALUES. */
class CreatureLifecycleTest {
    @Test
    void tickDeadWhenAliveShouldReturnFalseWithoutSideEffects() {
        Creature c = new Creature();
        c.setHealth(100);
        List<String> steps = new ArrayList<>();
        assertFalse(CreatureLifecycle.tickDead(null, c, 0, combat(), new ObjectMgr(),
                record(steps, "destroy"), record(steps, "create"), record(steps, "hp")));
        assertTrue(steps.isEmpty());
    }

    @Test
    void tickDeadWhenCorpseExpiredThenRespawnShouldCreateObject() {
        Creature c = new Creature();
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        c.setHealth(0);
        c.corpseExpireAtMs = 10;
        c.respawnAtMs = 20;
        List<String> steps = new ArrayList<>();
        assertTrue(CreatureLifecycle.tickDead(null, c, 20, combat(), new ObjectMgr(),
                record(steps, "destroy"), record(steps, "create"), record(steps, "broadcastHp")));
        assertEquals(List.of("destroy", "create"), steps);
        assertTrue(c.alive());
    }

    @Test
    void tickDeadWhenCorpseStillVisibleShouldBroadcastHealthNotCreate() {
        Creature c = new Creature();
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        c.setHealth(0);
        c.corpseRemoved = false;
        c.respawnAtMs = 5;
        List<String> steps = new ArrayList<>();
        assertTrue(CreatureLifecycle.tickDead(null, c, 5, combat(), new ObjectMgr(),
                record(steps, "destroy"), record(steps, "create"), record(steps, "broadcastHp")));
        assertEquals(List.of("broadcastHp"), steps);
        assertTrue(c.alive());
    }

    private static Combat combat() {
        return new Combat(MeleeTable.alwaysHit(), () -> 0.0);
    }

    private static BiConsumer<GameMap, Creature> record(List<String> steps, String name) {
        return (m, c) -> steps.add(name);
    }
}
