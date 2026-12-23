package org.tbc.world.dbscript;

import org.tbc.world.content.SpawnGroupRotation;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.List;

/**
 * The variables of a map (WorldStateVariableManager) and the spawn groups that wait for one: a quest sets a
 * variable and its enemies or objects appear. Only groups whose condition is a single world state are held back.
 */
public final class WorldStates {
    /** SPAWN_GROUP_DESPAWN_ON_COND_FAIL. */
    private static final int DESPAWN_ON_FAIL = 0x08;

    private WorldStates() {}

    /** Before the first spawns of the map come up. */
    public static void closeGroups(DbScriptData data, SpawnGroups groups, GameMap map) {
        for (SpawnGroups.Group g : groups.all()) {
            if (waits(data, g) && !Conditions.met(data, g.condition, null, map, null, e -> false)) {
                map.closedSpawnGroups.add(g.id);
            }
        }
    }

    static void set(World world, GameMap map, int id, int value) {
        Integer before = map.worldVariables.put(id, value);
        if ((before == null ? 0 : before) == value) {
            return;
        }
        DbScriptData data = world.objectMgr.dbScriptData;
        for (SpawnGroups.Group g : List.copyOf(world.objectMgr.spawnGroups.all())) {
            if (!waits(data, g) || data.condition(g.condition).value1() != id) {
                continue;
            }
            if (!Conditions.met(data, g.condition, null, map, null, e -> false)) {
                map.closedSpawnGroups.add(g.id);
                if ((g.flags & DESPAWN_ON_FAIL) != 0) {
                    despawn(world, map, g);
                }
            } else if (map.closedSpawnGroups.remove(g.id)) {
                bringUp(world, map, g);
            }
        }
    }

    private static boolean waits(DbScriptData data, SpawnGroups.Group g) {
        Condition c = g.condition == 0 ? null : data.condition(g.condition);
        return c != null && c.type() == Condition.WORLDSTATE;
    }

    /** SpawnGroup::Spawn: members that are away come up, as many as the group may hold. */
    static void bringUp(World world, GameMap map, SpawnGroups.Group g) {
        if (g.type == SpawnGroups.TYPE_CREATURE) {
            List<Creature> members = SpawnGroupRotation.creatures(map, g);
            long up = members.stream().filter(c -> !SpawnGroupRotation.away(c)).count();
            members.stream().filter(SpawnGroupRotation::away).limit(Math.max(0, g.maxCount() - up))
                    .forEach(c -> c.respawnAtMs = world.nowMs());
            return;
        }
        List<GameObject> members = SpawnGroupRotation.gameObjects(map, g);
        long up = members.stream().filter(go -> go.spawned).count();
        members.stream().filter(go -> !go.spawned).limit(Math.max(0, g.maxCount() - up)).forEach(go -> {
            SpawnGroupRotation.bringUp(map, g, go, world.objectMgr::gameObject);
            for (Player p : ScriptSpace.audience(map, go, GameMap.VISIBILITY)) {
                if (p.session != null) {
                    p.session.revealNearby(world);
                }
            }
        });
    }

    /** SpawnGroup::Despawn: gone at once and without a respawn time. */
    static void despawn(World world, GameMap map, SpawnGroups.Group g) {
        if (g.type == SpawnGroups.TYPE_CREATURE) {
            for (Creature c : SpawnGroupRotation.creatures(map, g)) {
                SpawnCommands.despawn(world, map, c);
                c.respawnAtMs = 0;
            }
            return;
        }
        for (GameObject go : SpawnGroupRotation.gameObjects(map, g)) {
            if (go.spawned) {
                go.spawned = false;
                ScriptSpace.destroy(map, go);
            }
            go.respawnAtMs = 0;
        }
    }
}
