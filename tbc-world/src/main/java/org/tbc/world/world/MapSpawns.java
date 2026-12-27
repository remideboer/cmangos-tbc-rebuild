package org.tbc.world.world;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.SpawnGroupRotation;
import org.tbc.world.map.GameMap;

/** Places a map's creature and gameobject rows on an instance, then applies spawn group MaxCount.
 * A row whose spawnMask leaves out the map's difficulty stays away (0 = brought up by an instance script). */
final class MapSpawns {
    private MapSpawns() {
    }

    static void place(World world, GameMap dest, int mapId) {
        ObjectMgr objectMgr = world.objectMgr;
        long metric = TickMetrics.begin();
        for (Spawn s : objectMgr.creatureSpawns()) {
            if (s.map() == mapId && s.inDifficulty(dest.difficulty)) {
                dest.add(objectMgr.spawnCreature(s, world.scripts));
            }
        }
        for (Spawn s : objectMgr.gameObjectSpawns()) {
            if (s.map() == mapId && s.inDifficulty(dest.difficulty)) {
                dest.add(objectMgr.spawnGameObject(s));
            }
        }
        org.tbc.world.dbscript.WorldStates.closeGroups(objectMgr.dbScriptData, objectMgr.spawnGroups, dest);
        SpawnGroupRotation.place(dest, objectMgr.spawnGroups, objectMgr::gameObject);
        world.events.place(world, dest);
        org.tbc.world.dbscript.Formation.assemble(objectMgr, dest);
        Allies.placed(world, dest);
        TickMetrics.end("mapSpawns", metric);
    }
}
