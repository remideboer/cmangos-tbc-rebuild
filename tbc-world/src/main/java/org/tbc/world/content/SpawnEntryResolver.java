package org.tbc.world.content;

import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/**
 * Entry for a creature / gameobject row with id = 0 (cMaNGOS ObjectMgr::LoadCreatures / LoadGameObjects +
 * GetRandomCreatureEntry / GetRandomGameObjectEntry): a random entry from {creature,gameobject}_spawn_entry
 * for that guid, else from spawn_group_entry of the guid's spawn group. 0 = no entry; the row is not spawned.
 */
final class SpawnEntryResolver {
    private SpawnEntryResolver() {
    }

    static int resolve(int guid, int entry, Map<Integer, List<Integer>> spawnEntries,
                       Map<Integer, Integer> groupOfGuid, Map<Integer, List<Integer>> groupEntries,
                       IntPredicate hasTemplate, IntUnaryOperator rnd) {
        if (entry != 0) {
            return entry;
        }
        int pick = pick(spawnEntries.get(guid), hasTemplate, rnd);
        if (pick != 0) {
            return pick;
        }
        Integer group = groupOfGuid.get(guid);
        return group == null ? 0 : pick(groupEntries.get(group), hasTemplate, rnd);
    }

    private static int pick(List<Integer> entries, IntPredicate hasTemplate, IntUnaryOperator rnd) {
        if (entries == null) {
            return 0;
        }
        List<Integer> valid = entries.stream().filter(e -> e != null && e != 0 && hasTemplate.test(e)).toList();
        return valid.isEmpty() ? 0 : valid.get(rnd.applyAsInt(valid.size()));
    }
}
