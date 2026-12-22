package org.tbc.world.content;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.map.GameMap;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MaxCount on a map: dormant members, rotation on respawn, gameobject entry roll. */
class SpawnGroupRotationTest {
    private static final GameObjectTemplate COPPER = new GameObjectTemplate(1731, 3, 310, "Copper Vein", "", "", "",
            new int[24], 1f);
    private static final GameObjectTemplate TIN = new GameObjectTemplate(1732, 3, 315, "Tin Vein", "", "", "",
            new int[24], 1f);
    private static final Map<Integer, GameObjectTemplate> TEMPLATES = Map.of(1731, COPPER, 1732, TIN);

    @AfterEach
    void resetRandom() {
        SpawnGroupRotation.rnd = CreatureDisplayPicker.RANDOM;
    }

    private static Creature creature(GameMap map, int dbGuid) {
        Creature c = new Creature();
        c.guid = Guid.HIGH_CREATURE | dbGuid;
        c.spawnId = dbGuid;
        c.applyTemplate(97, "Riverpaw Runt", 10791, 38, 100, 2);
        map.add(c);
        return c;
    }

    private static GameObject gameObject(GameMap map, int dbGuid) {
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | dbGuid;
        map.add(go);
        return go;
    }

    private static long alive(List<Creature> cs) {
        return cs.stream().filter(Creature::alive).count();
    }

    @Test
    void placeWhenCreatureGroupMaxCountOneShouldHoldBackTheRest() {
        SpawnGroupRotation.seed(1);
        GameMap map = new GameMap(0, 0);
        SpawnGroups gs = new SpawnGroups();
        SpawnGroups.Group g = gs.add(1, SpawnGroups.TYPE_CREATURE, 1);
        List<Creature> cs = List.of(creature(map, 10), creature(map, 11), creature(map, 12));
        for (Creature c : cs) {
            gs.addMember(g, c.spawnId, 97, null);
        }
        SpawnGroupRotation.place(map, gs, TEMPLATES::get);
        assertEquals(1, alive(cs));
        for (Creature c : cs) {
            assertTrue(c.alive() || (c.corpseRemoved && c.respawnAtMs == 0), "dormant = hidden, no timer");
        }
    }

    @Test
    void respawnHereShouldRotateToADormantMemberAndKeepTheCount() {
        SpawnGroupRotation.seed(2);
        GameMap map = new GameMap(0, 0);
        SpawnGroups gs = new SpawnGroups();
        SpawnGroups.Group g = gs.add(1, SpawnGroups.TYPE_CREATURE, 1);
        List<Creature> cs = List.of(creature(map, 10), creature(map, 11), creature(map, 12), creature(map, 13));
        for (Creature c : cs) {
            gs.addMember(g, c.spawnId, 97, null);
        }
        SpawnGroupRotation.place(map, gs, TEMPLATES::get);
        Set<Integer> upSeen = new HashSet<>();
        for (int round = 0; round < 40; round++) {
            Creature up = cs.stream().filter(Creature::alive).findFirst().orElseThrow();
            upSeen.add(up.spawnId);
            up.setHealth(0);
            up.corpseRemoved = true;
            up.respawnAtMs = 1000;
            boolean here = SpawnGroupRotation.respawnHere(map, up, gs, 1000);
            Creature next = here ? up : cs.stream().filter(c -> c.respawnAtMs == 1000 && c != up).findFirst()
                    .orElseThrow();
            if (!here) {
                assertEquals(0, up.respawnAtMs, "the old member stays dormant");
            }
            next.setHealth(next.maxHealth());
            next.corpseRemoved = false;
            next.respawnAtMs = 0;
            assertEquals(1, alive(cs), "MaxCount 1 holds");
        }
        assertTrue(upSeen.size() > 1, "position rotates: " + upSeen);
    }

    @Test
    void respawnHereWhenNotInAGroupShouldRespawnInPlace() {
        GameMap map = new GameMap(0, 0);
        Creature c = creature(map, 10);
        c.corpseRemoved = true;
        assertTrue(SpawnGroupRotation.respawnHere(map, c, new SpawnGroups(), 0));
    }

    @Test
    void placeAndRespawnWhenGameObjectGroupShouldKeepMaxCountAndRollEntries() {
        SpawnGroupRotation.seed(3);
        GameMap map = new GameMap(0, 0);
        SpawnGroups gs = new SpawnGroups();
        SpawnGroups.Group g = gs.add(7, SpawnGroups.TYPE_GAMEOBJECT, 2);
        g.entries.add(new SpawnGroups.RandomEntry(1731, 0, 0, 0));
        g.entries.add(new SpawnGroups.RandomEntry(1732, 0, 1, 0));
        List<GameObject> gos = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            GameObject go = gameObject(map, 40 + i);
            gs.addMember(g, 40 + i, 0, null);
            gos.add(go);
        }
        SpawnGroupRotation.place(map, gs, TEMPLATES::get);
        assertEquals(2, gos.stream().filter(go -> go.spawned).count());
        Map<Integer, Integer> entriesSeen = new HashMap<>();
        for (int round = 0; round < 60; round++) {
            GameObject up = gos.stream().filter(go -> go.spawned).findFirst().orElseThrow();
            up.spawned = false;
            up.respawnAtMs = 1;
            GameObject next = SpawnGroupRotation.respawn(map, up, gs, TEMPLATES::get);
            assertTrue(next.spawned);
            if (next != up) {
                assertFalse(up.spawned);
                assertEquals(0, up.respawnAtMs);
            }
            List<GameObject> live = gos.stream().filter(go -> go.spawned).toList();
            assertEquals(2, live.size(), "MaxCount 2 holds");
            assertTrue(live.stream().filter(go -> go.entry == 1732).count() <= 1, "Tin MaxCount 1");
            for (GameObject go : live) {
                assertEquals(TEMPLATES.get(go.entry).displayId, go.displayId, "template applied");
                entriesSeen.merge(go.entry, 1, Integer::sum);
            }
        }
        assertEquals(Set.of(1731, 1732), entriesSeen.keySet());
    }
}
