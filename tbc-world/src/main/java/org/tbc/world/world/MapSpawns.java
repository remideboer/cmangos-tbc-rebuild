package org.tbc.world.world;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.SpawnGroupRotation;
import org.tbc.world.map.GameMap;
import org.tbc.world.script.ScriptRegistry;

/** Places a map's creature and gameobject rows on an instance, then applies spawn group MaxCount. */
final class MapSpawns {
    private MapSpawns() {
    }

    static void place(ObjectMgr objectMgr, ScriptRegistry scripts, GameMap dest, int mapId) {
        long metric = TickMetrics.begin();
        for (Spawn s : objectMgr.creatureSpawns()) {
            if (s.map() == mapId) {
                dest.add(objectMgr.spawnCreature(s, scripts));
            }
        }
        for (Spawn s : objectMgr.gameObjectSpawns()) {
            if (s.map() == mapId) {
                dest.add(objectMgr.spawnGameObject(s));
            }
        }
        SpawnGroupRotation.place(dest, objectMgr.spawnGroups, objectMgr::gameObject);
        TickMetrics.end("mapSpawns", metric);
    }
}
