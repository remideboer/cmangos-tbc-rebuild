package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** spawn_group MaxCount rules and spawn_group_entry MinCount / MaxCount / Chance. */
class SpawnGroupsTest {
    private static SpawnGroups.Group group(int maxCount, int members, SpawnGroups.RandomEntry... entries) {
        SpawnGroups gs = new SpawnGroups();
        SpawnGroups.Group g = gs.add(1, SpawnGroups.TYPE_GAMEOBJECT, maxCount);
        for (int i = 0; i < members; i++) {
            gs.addMember(g, 100 + i, 0, null);
        }
        g.entries.addAll(List.of(entries));
        gs.finish(SpawnGroups.TYPE_GAMEOBJECT);
        return g;
    }

    @Test
    void finishWhenMaxCountSetShouldKeepIt() {
        assertEquals(1, group(1, 10).maxCount());
    }

    @Test
    void finishWhenMaxCountZeroShouldFollowTheEntries() {
        assertEquals(10, group(0, 10).maxCount(), "no entries: every member");
        assertEquals(10, group(0, 10, new SpawnGroups.RandomEntry(5, 0, 2, 0)).maxCount(), "equal entry: every member");
        assertEquals(3, group(0, 10, new SpawnGroups.RandomEntry(5, 0, 1, 50),
                new SpawnGroups.RandomEntry(6, 0, 2, 50)).maxCount(), "chanced: sum of entry MaxCounts");
    }

    @Test
    void eligibleEntryWhenBelowMinCountShouldPickThatEntryFirst() {
        SpawnGroups.Group g = group(3, 3, new SpawnGroups.RandomEntry(5, 0, 0, 0), new SpawnGroups.RandomEntry(6, 2, 0, 0));
        Random r = new Random(1);
        assertEquals(6, g.eligibleEntry(Map.of(6, 1), r::nextInt));
        Set<Integer> later = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            later.add(g.eligibleEntry(Map.of(6, 2), r::nextInt));
        }
        assertEquals(Set.of(5, 6), later);
    }

    @Test
    void eligibleEntryShouldRespectEntryMaxCount() {
        SpawnGroups.Group g = group(3, 3, new SpawnGroups.RandomEntry(5, 0, 1, 0), new SpawnGroups.RandomEntry(6, 0, 0, 0));
        Random r = new Random(2);
        for (int i = 0; i < 100; i++) {
            assertEquals(6, g.eligibleEntry(Map.of(5, 1), r::nextInt));
        }
    }

    @Test
    void eligibleEntryWhenChancedShouldRollByChance() {
        SpawnGroups.Group g = group(1, 5, new SpawnGroups.RandomEntry(5, 0, 0, 80), new SpawnGroups.RandomEntry(6, 0, 0, 20));
        Random r = new Random(3);
        Map<Integer, Integer> seen = new HashMap<>();
        for (int i = 0; i < 10_000; i++) {
            seen.merge(g.eligibleEntry(Map.of(), r::nextInt), 1, Integer::sum);
        }
        assertEquals(Set.of(5, 6), seen.keySet());
        assertTrue(seen.get(5) > 7_500 && seen.get(5) < 8_500, seen.toString());
    }

    @Test
    void memberEntryShouldPreferOwnEntryThenSpawnEntryList() {
        SpawnGroups gs = new SpawnGroups();
        SpawnGroups.Group g = gs.add(1, SpawnGroups.TYPE_GAMEOBJECT, 1);
        gs.addMember(g, 1, 1731, null);
        gs.addMember(g, 2, 0, List.of(1732));
        gs.addMember(g, 3, 0, null);
        g.entries.add(new SpawnGroups.RandomEntry(1733, 0, 0, 0));
        assertEquals(1731, g.memberEntry(1, Map.of(), n -> 0));
        assertEquals(1732, g.memberEntry(2, Map.of(), n -> 0));
        assertEquals(1733, g.memberEntry(3, Map.of(), n -> 0));
        assertEquals(g, gs.gameObjectGroup(3));
    }
}
