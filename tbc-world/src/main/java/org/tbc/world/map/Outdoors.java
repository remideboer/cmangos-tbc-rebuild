package org.tbc.world.map;

import org.tbc.world.entity.Entity;
import org.tbc.world.vmap.Room;

/**
 * Whether a place is in the open air. A street, a bridge or a city that one may ride in is outdoors too: the building
 * files say so for each part of a building. What the server does not know is outdoors. CMaNGOS TerrainInfo::IsOutdoors.
 *
 * <p>Changes when: another part of a building counts as outdoors.
 * <p>Works with: {@code VMapManager} (the room at a place), {@link Terrain} (ground between a place and that room),
 * {@code OutdoorSpells} and {@code CompanionRiding} (ask it).
 */
public final class Outdoors {
    /** Without building files. */
    public static final Outdoors EVERYWHERE = new Outdoors(Terrain.NONE, (mapId, x, y, z) -> null);

    private static final int OUTLAND = 530;
    private static final int GROUP_OUTDOOR = 0x8000;
    /** WMO group flag "exterior". It only counts on the map where one flies. */
    private static final int GROUP_EXTERIOR = 0x8;
    private static final float HEAD_ROOM = 2f;

    /** The room at a place, or null. */
    @FunctionalInterface
    public interface Rooms {
        Room at(int mapId, float x, float y, float z);
    }

    private final Terrain.Height ground;
    private final Rooms rooms;

    public Outdoors(Terrain.Height ground, Rooms rooms) {
        this.ground = ground;
        this.rooms = rooms;
    }

    public boolean at(Entity who) {
        return at(who.mapId, who.x, who.y, who.z);
    }

    public boolean at(int mapId, float x, float y, float z) {
        Room room = rooms.at(mapId, x, y, z);
        if (room == null) {
            return true;
        }
        float earth = ground.at(mapId, x, y, Terrain.INVALID);
        if (z + HEAD_ROOM > earth && earth > room.floor()) {
            return true; // on the ground, with a cellar or cave under it
        }
        return (room.flags() & (mapId == OUTLAND ? GROUP_OUTDOOR | GROUP_EXTERIOR : GROUP_OUTDOOR)) != 0;
    }
}
