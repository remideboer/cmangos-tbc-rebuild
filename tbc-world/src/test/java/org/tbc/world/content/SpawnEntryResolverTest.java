package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** creature rows with id = 0: entry from creature_spawn_entry, then spawn_group_entry. */
class SpawnEntryResolverTest {
    private static final Map<Integer, List<Integer>> SPAWN = Map.of(10, List.of(97, 478), 11, List.of(99999));
    private static final Map<Integer, Integer> GROUP_OF = Map.of(20, 5, 21, 6);
    private static final Map<Integer, List<Integer>> GROUP = Map.of(5, List.of(116));
    private static final Set<Integer> TEMPLATES = Set.of(97, 478, 116, 6);

    private static int resolve(int guid, int entry, Random r) {
        return SpawnEntryResolver.resolve(guid, entry, SPAWN, GROUP_OF, GROUP, TEMPLATES::contains, r::nextInt);
    }

    @Test
    void resolveWhenEntrySetShouldKeepIt() {
        assertEquals(6, resolve(10, 6, new Random(1)));
    }

    @Test
    void resolveWhenIdZeroShouldPickFromSpawnEntry() {
        Random r = new Random(3);
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            seen.add(resolve(10, 0, r));
        }
        assertEquals(Set.of(97, 478), seen);
    }

    @Test
    void resolveWhenOnlySpawnGroupShouldPickFromGroupEntry() {
        assertEquals(116, resolve(20, 0, new Random(1)));
    }

    @Test
    void resolveWhenNoSourceOrNoTemplateShouldReturnZero() {
        assertEquals(0, resolve(11, 0, new Random(1)));
        assertEquals(0, resolve(21, 0, new Random(1)));
        assertEquals(0, resolve(30, 0, new Random(1)));
    }
}
