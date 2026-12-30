package org.tbc.world.content;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;

/**
 * Spawn group MaxCount on a map instance (cMaNGOS SpawnGroup::Spawn, simplified). All members are placed;
 * members over MaxCount are dormant: a creature dead with its corpse gone and no respawn timer, a gameobject
 * not spawned without a respawn timer. When a member's respawn is due, a random member among the dormant ones
 * and itself comes up instead, so the count stays at MaxCount and the position rotates. Gameobjects roll their
 * entry again on every spawn (spawn_group_entry MinCount / MaxCount / Chance).
 *
 * <p>Changes when: it changes which member of a group comes up next.
 * <p>Works with: {@link SpawnGroups} (the groups), {@code CreatureLifecycle} and {@code Gathering} (ask who comes
 * back), {@code Allies} and {@code HabitatService} (keep members away), {@link GameObjectSpawner} (an object that
 * comes back as another).
 */
public final class SpawnGroupRotation {
    static IntUnaryOperator rnd = CreatureDisplayPicker.RANDOM;

    private SpawnGroupRotation() {
    }

    /** After the map's rows are placed: hold back members over MaxCount, roll gameobject entries. */
    public static void place(GameMap map, SpawnGroups groups, IntFunction<GameObjectTemplate> templates) {
        if (map == null || groups == null) {
            return;
        }
        for (SpawnGroups.Group g : groups.all()) {
            if (g.type == SpawnGroups.TYPE_CREATURE) {
                List<Creature> members = creatures(map, g);
                int up = map.closedSpawnGroups.contains(g.id) ? 0 : g.maxCount();
                if (members.isEmpty() || up >= members.size()) {
                    continue;
                }
                shuffle(members);
                for (int i = up; i < members.size(); i++) {
                    makeDormant(members.get(i));
                }
            } else {
                List<GameObject> members = gameObjects(map, g);
                if (members.isEmpty()) {
                    continue;
                }
                shuffle(members);
                for (GameObject go : members) {
                    go.spawned = false;
                    go.respawnAtMs = 0;
                }
                int up = map.closedSpawnGroups.contains(g.id) ? 0 : Math.min(g.maxCount(), members.size());
                for (int i = 0; i < up; i++) {
                    bringUp(map, g, members.get(i), templates);
                }
            }
        }
    }

    /**
     * Creature respawn is due. @return true to respawn {@code c} in place; false when another member was
     * picked (its timer is set to now) and {@code c} stays dormant.
     */
    public static boolean respawnHere(GameMap map, Creature c, SpawnGroups groups, long nowMs) {
        SpawnGroups.Group g = groups == null || c == null ? null : groups.creatureGroup(c.spawnId);
        if (g != null && map.closedSpawnGroups.contains(g.id)) {
            c.respawnAtMs = 0;
            return false;
        }
        if (g == null || g.unlimited() || !c.corpseRemoved) {
            return true;
        }
        List<Creature> pool = new ArrayList<>();
        pool.add(c);
        for (Creature o : creatures(map, g)) {
            if (o != c && dormant(o)) {
                pool.add(o);
            }
        }
        Creature pick = pool.get(rnd.applyAsInt(pool.size()));
        if (pick == c) {
            return true;
        }
        c.respawnAtMs = 0;
        pick.respawnAtMs = nowMs;
        return false;
    }

    /**
     * Gameobject respawn is due. @return the member that comes up (spawned, entry rolled) — {@code go} itself
     * or a dormant member; {@code go} stays down when another one is returned.
     */
    public static GameObject respawn(GameMap map, GameObject go, SpawnGroups groups,
                                     IntFunction<GameObjectTemplate> templates) {
        SpawnGroups.Group g = groups == null || go == null ? null : groups.gameObjectGroup(dbGuid(go));
        if (g == null) {
            go.spawned = true;
            go.respawnAtMs = 0;
            return go;
        }
        if (map.closedSpawnGroups.contains(g.id)) {
            go.respawnAtMs = 0;
            return go;
        }
        List<GameObject> pool = new ArrayList<>();
        pool.add(go);
        if (!g.unlimited()) {
            for (GameObject o : gameObjects(map, g)) {
                if (o != go && !o.spawned && o.respawnAtMs <= 0) {
                    pool.add(o);
                }
            }
        }
        GameObject pick = pool.get(rnd.applyAsInt(pool.size()));
        go.respawnAtMs = 0;
        bringUp(map, g, pick, templates);
        return pick;
    }

    /** Dead without a body, whether or not its respawn is on the way. */
    public static boolean away(Creature c) {
        return !c.alive() && c.corpseRemoved;
    }

    static boolean dormant(Creature c) {
        return !c.alive() && c.corpseRemoved && c.respawnAtMs <= 0;
    }

    /** Dead with the corpse gone and no timer: hidden until somebody sets {@code respawnAtMs}. */
    public static void makeDormant(Creature c) {
        c.setHealth(0);
        c.corpseRemoved = true;
        c.corpseExpireAtMs = 0;
        c.respawnAtMs = 0;
        c.lootable = false;
    }

    public static void bringUp(GameMap map, SpawnGroups.Group g, GameObject go,
                                IntFunction<GameObjectTemplate> templates) {
        Map<Integer, Integer> up = new HashMap<>();
        for (GameObject o : gameObjects(map, g)) {
            if (o != go && (o.spawned || o.respawnAtMs > 0)) {
                up.merge(o.entry, 1, Integer::sum);
            }
        }
        int entry = g.memberEntry(dbGuid(go), up, rnd);
        if (entry != 0 && entry != go.entry && templates != null) {
            GameObjectSpawner.applyTemplate(go, templates.apply(entry));
        }
        go.spawned = true;
        go.respawnAtMs = 0;
        go.lootItems.clear();
    }

    private static int dbGuid(GameObject go) {
        return (int) (go.guid & 0xFFFFFFFFL);
    }

    public static List<Creature> creatures(GameMap map, SpawnGroups.Group g) {
        List<Creature> out = new ArrayList<>();
        for (int guid : g.guids) {
            Creature c = map.creatures.get(Guid.HIGH_CREATURE | (guid & 0xFFFFFFFFL));
            if (c != null) {
                out.add(c);
            }
        }
        return out;
    }

    public static List<GameObject> gameObjects(GameMap map, SpawnGroups.Group g) {
        List<GameObject> out = new ArrayList<>();
        for (int guid : g.guids) {
            GameObject go = map.gameObjects.get(Guid.HIGH_GAMEOBJECT | (guid & 0xFFFFFFFFL));
            if (go != null) {
                out.add(go);
            }
        }
        return out;
    }

    private static <T> void shuffle(List<T> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            Collections.swap(list, i, rnd.applyAsInt(i + 1));
        }
    }

    /** Test hook: deterministic rolls. */
    static void seed(long seed) {
        Random r = new Random(seed);
        rnd = r::nextInt;
    }
}
