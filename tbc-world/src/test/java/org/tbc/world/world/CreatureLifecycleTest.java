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
        assertFalse(CreatureLifecycle.tickDead(new org.tbc.world.map.GameMap(0, 0), c, 0, combat(), new ObjectMgr(),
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
        assertTrue(CreatureLifecycle.tickDead(new org.tbc.world.map.GameMap(0, 0), c, 20, combat(), new ObjectMgr(),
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
        assertTrue(CreatureLifecycle.tickDead(new org.tbc.world.map.GameMap(0, 0), c, 5, combat(), new ObjectMgr(),
                record(steps, "destroy"), record(steps, "create"), record(steps, "broadcastHp")));
        assertEquals(List.of("broadcastHp"), steps);
        assertTrue(c.alive());
    }

    @Test
    void tickDeadWhenIdZeroRowShouldRespawnWithARerolledEntryUnderTheSameGuid() {
        ObjectMgr m = new ObjectMgr();
        m.creatures.put(97, new org.tbc.world.content.CreatureTemplate(97, "Riverpaw Runt", 10791, 38, 100, 2, 0,
                "", "", 0));
        m.creatures.put(478, new org.tbc.world.content.CreatureTemplate(478, "Riverpaw Outrunner", 512, 38, 120, 3,
                0, "", "", 0));
        org.tbc.world.content.Spawn row = new org.tbc.world.content.Spawn(31, 97, 0, -9000, -300, 70, 0);
        m.spawnGroups.addRandomCreature(row, List.of(97, 478));
        GameMap map = new GameMap(0, 0);
        Creature c = m.spawnCreature(row, null);
        map.add(c);
        java.util.Set<Integer> entries = new java.util.HashSet<>();
        long now = 0;
        for (int i = 0; i < 40; i++) {
            Creature live = map.creatures.get(c.guid);
            live.setHealth(0);
            live.corpseRemoved = true;
            live.respawnAtMs = ++now;
            List<String> steps = new ArrayList<>();
            assertTrue(CreatureLifecycle.tickDead(map, live, now, combat(), m, null,
                    record(steps, "destroy"), record(steps, "create"), record(steps, "hp")));
            Creature after = map.creatures.get(c.guid);
            assertTrue(after.alive());
            assertEquals(List.of("create"), steps);
            assertEquals(1, map.creatures.size(), "replaced, not added");
            entries.add(after.entry);
            assertEquals(after.entry == 97 ? "Riverpaw Runt" : "Riverpaw Outrunner", after.name);
        }
        assertEquals(java.util.Set.of(97, 478), entries);
    }

    private static Combat combat() {
        return new Combat(MeleeTable.alwaysHit(), () -> 0.0);
    }

    private static BiConsumer<GameMap, Creature> record(List<String> steps, String name) {
        return (m, c) -> steps.add(name);
    }
}
