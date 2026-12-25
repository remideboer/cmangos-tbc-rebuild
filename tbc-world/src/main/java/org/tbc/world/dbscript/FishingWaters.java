package org.tbc.world.dbscript;

import org.tbc.world.entity.Player;
import org.tbc.world.spell.Fishing;
import org.tbc.world.world.World;

/** Where a bobber can lie, from the maps. */
record FishingWaters(World world) implements Fishing.Waters {
    @Override
    public float surface(int mapId, float x, float y) {
        return world.terrain.water(mapId, x, y);
    }

    @Override
    public boolean clear(Player from, float x, float y, float z) {
        return world.surfaces().lineOfSight().clear(from.mapId, from.x, from.y, from.z, x, y, z);
    }

    /** Without the area of the map, the zone that the client named. */
    @Override
    public int[] areas(Player p, float x, float y) {
        int flag = world.terrain.area(p.mapId, x, y);
        int area = flag == 0 ? p.zoneClient : world.areas.areaId(flag);
        int zone = world.areas.zoneId(flag == 0 ? p.zoneClient : flag);
        return new int[] {area, zone == 0 ? p.zoneId : zone};
    }
}
