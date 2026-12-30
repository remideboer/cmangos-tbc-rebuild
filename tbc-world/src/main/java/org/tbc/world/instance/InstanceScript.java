package org.tbc.world.instance;

import org.tbc.world.content.Spawn;
import org.tbc.world.dbscript.Doors;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What one copy of a dungeon remembers and does (CMaNGOS ScriptedInstance). One object per {@link GameMap}.
 *
 * <p>Changes when: every dungeon needs a new event or a new means. What one dungeon does with it is in its own
 * subclass.
 * <p>Works with: {@link GameMap} (reports what happens on it), {@link Instances} (chooses the subclass), {@link Doors}
 * (opens and closes), {@link Spawn} (creatures and objects that the script brings up).
 */
public abstract class InstanceScript {
    protected final World world;
    protected final GameMap map;
    private final Set<Long> dead = new HashSet<>();
    private final List<Later> planned = new ArrayList<>();

    protected InstanceScript(World world, GameMap map) {
        this.world = world;
        this.map = map;
    }

    /** Creature::SetDeathState, whoever or whatever killed it. */
    protected void onCreatureDeath(Creature c) {
    }

    /** OnCreatureRespawn: it is back in the world, also the first time when it was kept away. */
    protected void onCreatureRespawn(Creature c) {
    }

    /** CMSG_AREATRIGGER inside the dungeon. */
    public void onAreaTrigger(Player p, int trigger) {
    }

    /** The player is on the map and the client has loaded it. */
    public void onPlayerEnter(Player p) {
    }

    /** GameObject::Use, before its own scripts. */
    public void onUse(Unit user, GameObject go) {
    }

    /** A player chose an option of a gossip menu that this script gave the creature. */
    public void onGossipSelect(Player p, Creature c, int menu) {
    }

    /** The script of {@code from}, a file in content/bosses, says that something happened. NpcEvents.signal goes back. */
    public void onSignal(Creature from, String name) {
    }

    protected void update(int diffMs) {
    }

    private static final class Later {
        int leftMs;
        final Runnable then;

        Later(int leftMs, Runnable then) {
            this.leftMs = leftMs;
            this.then = then;
        }
    }

    /** One step of a scene. The step itself can plan the next one. */
    protected final void later(int ms, Runnable then) {
        planned.add(new Later(ms, then));
    }

    private void runPlanned(int diffMs) {
        for (Later step : List.copyOf(planned)) {
            step.leftMs -= diffMs;
            if (step.leftMs <= 0) {
                planned.remove(step);
                step.then.run();
            }
        }
    }

    public final void tick(int diffMs) {
        for (Creature c : List.copyOf(map.creatures.values())) {
            if (c.alive()) {
                if (dead.remove(c.guid)) {
                    onCreatureRespawn(c);
                }
            } else if (dead.add(c.guid) && !c.corpseRemoved) {
                onCreatureDeath(c);
            }
        }
        runPlanned(diffMs);
        update(diffMs);
    }

    protected final GameObject object(int entry) {
        for (GameObject go : map.gameObjects.values()) {
            if (go.entry == entry) {
                return go;
            }
        }
        return null;
    }

    protected final Creature creature(int entry) {
        for (Creature c : map.creatures.values()) {
            if (c.entry == entry) {
                return c;
            }
        }
        return null;
    }

    protected final Creature spawned(int dbGuid) {
        return map.creatures.get(Guid.HIGH_CREATURE | dbGuid);
    }

    /** DoUseDoorOrButton: opens what is closed and leaves what is open. */
    protected final void openDoor(int entry, boolean alternative) {
        GameObject go = object(entry);
        if (go != null) {
            Doors.use(world, map, go, alternative);
        }
    }

    protected final void closeDoor(int entry) {
        GameObject go = object(entry);
        if (go != null && go.state != GameObjectUse.STATE_READY) {
            Doors.set(map, go, GameObjectUse.STATE_READY);
        }
    }

    /** pool_creature with a max_limit: the others of these spawns are not in this copy. */
    protected final void keepCreatures(int limit, int... dbGuids) {
        for (int dbGuid : beyond(limit, dbGuids)) {
            Creature c = spawned(dbGuid);
            if (c != null) {
                map.remove(c);
            }
        }
    }

    /** pool_gameobject with a max_limit. */
    protected final void keepObjects(int limit, int... dbGuids) {
        for (int dbGuid : beyond(limit, dbGuids)) {
            GameObject go = map.gameObjects.get(Guid.HIGH_GAMEOBJECT | dbGuid);
            if (go != null) {
                go.spawned = false;
                go.respawnAtMs = 0;
            }
        }
    }

    private static List<Integer> beyond(int limit, int... dbGuids) {
        List<Integer> all = new ArrayList<>(Arrays.stream(dbGuids).boxed().toList());
        Collections.shuffle(all, ThreadLocalRandom.current());
        return all.subList(Math.min(limit, all.size()), all.size());
    }

    /** WorldObject::SpawnCreature by guid: rows that the spawn mask keeps away until a script asks for them. */
    protected final void bringUp(int... dbGuids) {
        for (int dbGuid : dbGuids) {
            for (Spawn row : world.objectMgr.creatureSpawns()) {
                if (row.guid() == dbGuid && row.map() == map.mapId && spawned(dbGuid) == null) {
                    Creature c = world.objectMgr.spawnCreature(row, world.scripts);
                    map.add(c);
                    world.updateObjectVisibility(c);
                }
            }
        }
    }
}
