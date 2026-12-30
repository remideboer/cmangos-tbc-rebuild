package org.tbc.world.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * spawn_group / spawn_group_spawn / spawn_group_entry (cMaNGOS SpawnGroupEntry): at most {@code maxCount}
 * members of a group are up at the same time. Not modelled: WorldState conditions, squads,
 * linked groups, member Chance.
 *
 * <p>Changes when: the tables say something new about groups. Who comes up when is in {@link SpawnGroupRotation}.
 * <p>Works with: {@link ObjectMgr} (holds it), {@link SpawnLoader} (fills it), {@link SpawnGroupRotation},
 * {@code Allies} and {@code Formation} (use the groups), {@link CreatureLinks} (ties between single creatures).
 */
public final class SpawnGroups {
    public static final int TYPE_CREATURE = 0;
    public static final int TYPE_GAMEOBJECT = 1;

    /** spawn_group_entry row. maxCount 0 = no limit; chance 0 = equally chanced. */
    public record RandomEntry(int entry, int minCount, int maxCount, int chance) {
    }

    /** spawn_group_formation: SpawnGroupFormationType, yards, waypoint_path of the leader (0 = its own), MovementType. */
    public record Shape(int type, float spread, int pathId, int movementType) {
    }

    /** One spawn_group with its members (db guids) and random entries. */
    public static final class Group {
        public final int id;
        public final int type;
        int maxCount;
        /** spawn_group.WorldState: a condition id, 0 = always. */
        public int condition;
        /** SpawnGroupFlags. */
        public int flags;
        /** Null when the members do not walk together. */
        public Shape formation;
        /** SlotId of each member; the lowest one alive leads. */
        final Map<Integer, Integer> slots = new HashMap<>();
        public final List<Integer> guids = new ArrayList<>();
        public final List<RandomEntry> entries = new ArrayList<>();
        /** Member guid → entry of its own row (creature.id / gameobject.id); absent or 0 = random. */
        final Map<Integer, Integer> ownEntry = new HashMap<>();
        /** Member guid → its {creature,gameobject}_spawn_entry list. */
        final Map<Integer, List<Integer>> spawnEntries = new HashMap<>();

        public Group(int id, int type, int maxCount) {
            this.id = id;
            this.type = type;
            this.maxCount = maxCount;
        }

        public int maxCount() {
            return maxCount;
        }

        /** ObjectMgr::LoadSpawnGroups: MaxCount 0 → member count, or the sum of entry MaxCounts. */
        void finish() {
            guids.sort(java.util.Comparator.comparingInt(g -> slots.getOrDefault(g, 0)));
            if (maxCount > 0) {
                return;
            }
            int maxRandom = 0;
            boolean equal = false;
            for (RandomEntry e : entries) {
                maxRandom += e.maxCount();
                equal |= e.chance() == 0;
            }
            maxCount = equal ? guids.size() : Math.min(maxRandom, guids.size());
            if (maxCount == 0 && entries.isEmpty()) {
                maxCount = guids.size();
            }
        }

        /** True when the group never holds members back. */
        public boolean unlimited() {
            return maxCount >= guids.size();
        }

        /**
         * Entry for member {@code guid} on (re)spawn: its own entry, else a random one from its spawn_entry list,
         * else {@link #eligibleEntry}. 0 = keep the current entry.
         */
        public int memberEntry(int guid, Map<Integer, Integer> upEntries, IntUnaryOperator rnd) {
            int own = ownEntry.getOrDefault(guid, 0);
            if (own != 0) {
                return own;
            }
            List<Integer> list = spawnEntries.get(guid);
            if (list != null && !list.isEmpty()) {
                return list.get(rnd.applyAsInt(list.size()));
            }
            return eligibleEntry(upEntries, rnd);
        }

        /**
         * SpawnGroup::GetEligibleEntry: entries below MinCount first, then the explicit Chance roll (1-100),
         * then an equally chanced entry; each only while below its MaxCount. {@code upEntries} = entry → count
         * of members up now.
         */
        public int eligibleEntry(Map<Integer, Integer> upEntries, IntUnaryOperator rnd) {
            if (entries.isEmpty()) {
                return 0;
            }
            List<Integer> belowMin = new ArrayList<>();
            for (RandomEntry e : entries) {
                if (e.minCount() > upEntries.getOrDefault(e.entry(), 0)) {
                    belowMin.add(e.entry());
                }
            }
            if (!belowMin.isEmpty()) {
                return belowMin.get(rnd.applyAsInt(belowMin.size()));
            }
            int roll = 1 + rnd.applyAsInt(100);
            for (RandomEntry e : entries) {
                if (e.chance() > 0 && room(e, upEntries)) {
                    if (roll <= e.chance()) {
                        return e.entry();
                    }
                    roll -= e.chance();
                }
            }
            List<Integer> equal = new ArrayList<>();
            for (RandomEntry e : entries) {
                if (e.chance() == 0 && room(e, upEntries)) {
                    equal.add(e.entry());
                }
            }
            return equal.isEmpty() ? 0 : equal.get(rnd.applyAsInt(equal.size()));
        }

        private static boolean room(RandomEntry e, Map<Integer, Integer> upEntries) {
            return e.maxCount() == 0 || upEntries.getOrDefault(e.entry(), 0) < e.maxCount();
        }
    }

    /** Creatures that follow another one into a fight, home or out of the world. */
    public final CreatureLinks links = new CreatureLinks();
    private final Map<Integer, Group> groups = new HashMap<>();
    /** creature rows with id = 0 (resolved row) and their creature_spawn_entry list, for the respawn re-roll. */
    private final Map<Integer, Spawn> randomCreatureRows = new HashMap<>();
    private final Map<Integer, List<Integer>> randomCreatureEntries = new HashMap<>();
    private final Map<Integer, Group> creatureByGuid = new HashMap<>();
    private final Map<Integer, Group> gameObjectByGuid = new HashMap<>();

    public Group creatureGroup(int dbGuid) {
        return creatureByGuid.get(dbGuid);
    }

    public Group gameObjectGroup(int dbGuid) {
        return gameObjectByGuid.get(dbGuid);
    }

    public java.util.Collection<Group> all() {
        return Collections.unmodifiableCollection(groups.values());
    }

    public Group add(int id, int type, int maxCount) {
        return groups.computeIfAbsent(id, k -> new Group(id, type, maxCount));
    }

    public Group group(int id) {
        return groups.get(id);
    }

    /** Adds member {@code guid} with its own row entry (0 = random) and spawn_entry list. */
    public void addMember(Group g, int guid, int ownEntry, List<Integer> spawnEntries) {
        g.guids.add(guid);
        if (ownEntry != 0) {
            g.ownEntry.put(guid, ownEntry);
        }
        if (spawnEntries != null && !spawnEntries.isEmpty()) {
            g.spawnEntries.put(guid, List.copyOf(spawnEntries));
        }
        (g.type == TYPE_CREATURE ? creatureByGuid : gameObjectByGuid).put(guid, g);
    }

    /** Creature row that had id = 0: its entry is rolled again on every respawn (Creature::ResetEntry). */
    public void addRandomCreature(Spawn resolved, List<Integer> spawnEntries) {
        randomCreatureRows.put(resolved.guid(), resolved);
        if (spawnEntries != null && !spawnEntries.isEmpty()) {
            randomCreatureEntries.put(resolved.guid(), List.copyOf(spawnEntries));
        }
    }

    public Spawn randomCreatureRow(int dbGuid) {
        return randomCreatureRows.get(dbGuid);
    }

    /**
     * New entry for a respawning id-0 creature: the spawn group's member entry when it is in a group, else a
     * random one from its creature_spawn_entry list. 0 = keep the current entry.
     */
    public int rollCreatureEntry(int dbGuid, Map<Integer, Integer> upEntries, IntUnaryOperator rnd) {
        Group g = creatureByGuid.get(dbGuid);
        if (g != null) {
            return g.memberEntry(dbGuid, upEntries, rnd);
        }
        List<Integer> list = randomCreatureEntries.get(dbGuid);
        return list == null || list.isEmpty() ? 0 : list.get(rnd.applyAsInt(list.size()));
    }

    /** Effective MaxCount for every group of {@code type}; call after all members and entries are in. */
    public void finish(int type) {
        for (Group g : groups.values()) {
            if (g.type == type) {
                g.finish();
            }
        }
    }
}
