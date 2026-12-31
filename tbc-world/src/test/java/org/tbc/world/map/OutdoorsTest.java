package org.tbc.world.map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.world.vmap.Room;
import org.tbc.world.vmap.VMapFixture;
import org.tbc.world.vmap.VMapManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1314 and 1315: which places are indoors. CMaNGOS TerrainInfo::IsOutdoors and VMapManager2::getAreaInfo. */
class OutdoorsTest {
    private static final float X = -100f;
    private static final float Y = 200f;
    private static final float FLOOR = 10f;
    private static final int INN = 0x2805;
    private static final int STREET = 0x8009;
    private static final int PORCH = 0x9;
    private static final float[] LO = {-1e5f, -1e5f, -1e5f};
    private static final float[] HI = {1e5f, 1e5f, 1e5f};

    @TempDir
    Path dataDir;

    /** TP-SL34-1314: a street and a bridge are outdoors, a porch only where one flies, and so is a place nobody knows. */
    @Test
    void thePartOfABuildingDecides() {
        assertFalse(under(INN, Terrain.INVALID).at(0, X, Y, FLOOR));
        assertTrue(under(STREET, Terrain.INVALID).at(0, X, Y, FLOOR));
        assertFalse(under(PORCH, Terrain.INVALID).at(0, X, Y, FLOOR));
        assertTrue(under(PORCH, Terrain.INVALID).at(530, X, Y, FLOOR));
        assertFalse(under(INN, Terrain.INVALID).at(530, X, Y, FLOOR));
        assertTrue(Outdoors.EVERYWHERE.at(0, X, Y, FLOOR));
    }

    /** TP-SL34-1314: who stands on the ground above a cave is not in it, and who stands in it is. */
    @Test
    void theGroundOverACaveIsOutdoors() {
        Outdoors cave = under(INN, FLOOR + 30);
        assertTrue(cave.at(0, X, Y, FLOOR + 30));
        assertFalse(cave.at(0, X, Y, FLOOR));
        assertFalse(under(INN, FLOOR - 1).at(0, X, Y, FLOOR), "a house with its floor above the ground");
    }

    /** TP-SL34-1315: the room comes from the building files, for a building of any size, and ends at its walls. */
    @Test
    void theRoomIsReadFromTheFiles() throws IOException {
        VMapManager vmaps = house("inn.wmo", VMapFixture.HAS_BOUND, 2f);
        vmaps.read(0, 32, 31);
        assertEquals(new Room(INN, FLOOR), vmaps.roomAt(0, X, Y, FLOOR));
        assertEquals(FLOOR, vmaps.roomAt(0, X, Y, FLOOR + 6).floor(), 0.001f);
        assertNull(vmaps.roomAt(0, X, Y, FLOOR + 11), "over the roof");
        assertNull(vmaps.roomAt(0, X, Y, FLOOR - 1), "under the floor");
        assertNull(vmaps.roomAt(0, X + 25, Y, FLOOR), "beside the house");
    }

    /** TP-SL34-1315: a tree has no rooms, and the answer never waits for the disk. */
    @Test
    void whatIsNoRoomIsOutdoors() throws IOException {
        VMapManager tree = house("tree.m2", VMapFixture.HAS_BOUND | 1, 2f);
        tree.read(0, 32, 31);
        assertNull(tree.roomAt(0, X, Y, FLOOR));
        VMapManager unread = house("inn.wmo", VMapFixture.HAS_BOUND, 2f);
        assertNull(unread.roomAt(0, X, Y, FLOOR), "nobody read this map yet");
        assertNull(VMapManager.fromDataDir(null).roomAt(0, X, Y, FLOOR));
    }

    private static Outdoors under(int flags, float ground) {
        return new Outdoors((mapId, x, y, hint) -> ground, (mapId, x, y, z) -> new Room(flags, FLOOR));
    }

    /** A room of 40 by 40 yards and 10 high, drawn at 1 / {@code scale} of that. */
    private VMapManager house(String name, int flags, float scale) throws IOException {
        Path dir = Files.createDirectories(dataDir.resolve("vmaps"));
        float half = 20 / scale;
        float[] floor = {-3 * half, -3 * half, 0, 3 * half, -3 * half, 0, 0, 3 * half, 0};
        Files.write(dir.resolve(name + ".vmo"), VMapFixture.model(INN, new float[]{-half, -half, -0.01f},
                new float[]{half, half, 10 / scale}, floor, new int[]{0, 1, 2}, 0, 0));
        VMapFixture.tree(false, 1).spawn(flags, 1, VMapFixture.internal(X, Y, FLOOR), scale, LO, HI, name).u32(0)
                .write(dir.resolve("000.vmtree"));
        return VMapManager.fromDataDir(dataDir);
    }
}
