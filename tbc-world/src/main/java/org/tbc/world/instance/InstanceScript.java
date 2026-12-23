package org.tbc.world.instance;

import org.tbc.world.content.Spawn;
import org.tbc.world.dbscript.Doors;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.HashSet;
import java.util.Set;

/** What one copy of a dungeon remembers and does (CMaNGOS ScriptedInstance). One object per {@link GameMap}. */
public abstract class InstanceScript {
    protected final World world;
    protected final GameMap map;
    private final Set<Long> dead = new HashSet<>();

    protected InstanceScript(World world, GameMap map) {
        this.world = world;
        this.map = map;
    }

    /** Creature::SetDeathState, whoever or whatever killed it. */
    protected void onCreatureDeath(Creature c) {
    }

    /** The player is on the map and the client has loaded it. */
    public void onPlayerEnter(Player p) {
    }

    /** GameObject::Use, before its own scripts. */
    public void onUse(Unit user, GameObject go) {
    }

    protected void update(int diffMs) {
    }

    public final void tick(int diffMs) {
        for (Creature c : map.creatures.values()) {
            if (c.alive()) {
                dead.remove(c.guid);
            } else if (!c.corpseRemoved && dead.add(c.guid)) {
                onCreatureDeath(c);
            }
        }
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
