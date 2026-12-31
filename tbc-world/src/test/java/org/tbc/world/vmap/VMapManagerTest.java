package org.tbc.world.vmap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.world.ai.NavQuery;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.Terrain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** VMAP_7.0 height reader against VMapManager2::getHeight / MapTree / BIH control flow. */
class VMapManagerTest {
    private static final float X = -100f;
    private static final float Y = 200f;
    private static final float[] LO = {-1e5f, -1e5f, -1e5f};
    private static final float[] HI = {1e5f, 1e5f, 1e5f};

    @TempDir
    Path dataDir;

    private Path vmaps() throws IOException {
        return Files.createDirectories(dataDir.resolve("vmaps"));
    }

    /** Horizontal triangle around the internal-rep image of (X, Y), at z = 10. */
    private static float[] floorTriangleAtQuery(float z) {
        float[] c = VMapManager.convertPosition(X, Y, z);
        return new float[]{c[0] - 5, c[1] - 5, z, c[0] + 5, c[1] - 5, z, c[0], c[1] + 5, z};
    }

    private void writeNonTiledFloor(int mapId, float[] verts) throws IOException {
        writeNonTiledModel(mapId, verts, VMapFixture.HAS_BOUND, "floor.wmo");
    }

    private void writeNonTiledModel(int mapId, float[] verts, int flags, String name) throws IOException {
        Path dir = vmaps();
        Files.write(dir.resolve(name + ".vmo"), VMapFixture.model(verts, new int[]{0, 1, 2}));
        VMapFixture.tree(false, 1)
                .spawn(flags, 1, new float[3], 1f, LO, HI, name).u32(0)
                .write(dir.resolve(String.format("%03d.vmtree", mapId)));
    }

    private static NavQuery farPoint() {
        return new NavQuery() {
            @Override
            public boolean available(int mapId) {
                return true;
            }

            @Override
            public List<Waypoint> findPath(int mapId, float sx, float sy, float sz,
                    float dx, float dy, float dz, boolean straightLine) {
                return List.of(new Waypoint(dx, dy, dz));
            }

            @Override
            public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius,
                    double angle01, double dist01) {
                return List.of();
            }
        };
    }

    @Test
    void convertPositionWhenOriginShouldMirrorAroundMapCenter() {
        float mid = 0.5f * 64f * 533.33333333f;
        assertArrayEquals(new float[]{mid, mid, 5f}, VMapManager.convertPosition(0f, 0f, 5f), 1e-3f);
        assertArrayEquals(new float[]{mid - 100f, mid + 50f, -3f}, VMapManager.convertPosition(100f, -50f, -3f), 1e-3f);
    }

    @Test
    void getHeightWhenNoDataDirShouldReturnInvalid() {
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(null).getHeight(0, X, Y, 12f, 10f));
    }

    @Test
    void getHeightWhenVmapsDirectoryMissingShouldReturnInvalid() {
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 12f, 10f));
    }

    @Test
    void getHeightWhenVmtreeMissingShouldReturnInvalid() throws IOException {
        vmaps();
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 12f, 10f));
    }

    @Test
    void getHeightWhenVmtreeMagicWrongShouldReturnInvalid() throws IOException {
        Files.write(vmaps().resolve("000.vmtree"), "VMAP_9.9\0NODE".getBytes());
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 12f, 10f));
    }

    @Test
    void getHeightWhenVmtreeTruncatedShouldReturnInvalid() throws IOException {
        Files.write(vmaps().resolve("000.vmtree"), "VMAP_7.0\0NODE".getBytes());
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 12f, 10f));
    }

    @Test
    void getHeightWhenFloorBelowPositionShouldReturnFloorZ() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertEquals(10f, vmap.getHeight(0, X, Y, 14f, 10f), 1e-2f);
    }

    @Test
    void getHeightWhenFloorBeyondSearchDistanceShouldReturnInvalid() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertEquals(Terrain.INVALID, vmap.getHeight(0, X, Y, 14f, 2f));
    }

    @Test
    void getHeightWhenSearchNegativeShouldLookUpward() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertEquals(10f, vmap.getHeight(0, X, Y, 4f, -10f), 1e-2f);
        assertEquals(Terrain.INVALID, vmap.getHeight(0, X, Y, 4f, 10f));
    }

    @Test
    void getHeightWhenOutsideTriangleShouldReturnInvalid() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertEquals(Terrain.INVALID, vmap.getHeight(0, X + 50f, Y, 14f, 10f));
    }

    @Test
    void getHeightWhenOtherMapShouldReturnInvalid() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(dataDir).getHeight(1, X, Y, 14f, 10f));
    }

    @Test
    void getHeightWhenModelFileMissingShouldReturnInvalid() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        Files.delete(vmaps().resolve("floor.wmo.vmo"));
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 14f, 10f));
    }

    @Test
    void getHeightWhenSpawnScaledAndMovedShouldApplyInstanceTransform() throws IOException {
        float[] c = VMapManager.convertPosition(X, Y, 0f);
        float[] local = {-2.5f, -2.5f, 5f, 2.5f, -2.5f, 5f, 0f, 2.5f, 5f};
        Path dir = vmaps();
        Files.write(dir.resolve("small.m2.vmo"), VMapFixture.model(local, new int[]{0, 1, 2}));
        VMapFixture.tree(false, 1)
                .spawn(1, new float[]{c[0], c[1], 3f}, 2f, LO, HI, "small.m2").u32(0)
                .write(dir.resolve("000.vmtree"));
        assertEquals(13f, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 20f, 10f), 1e-2f);
    }

    @Test
    void getHeightWhenTiledShouldLoadTileFileWithYBeforeX() throws IOException {
        Path dir = vmaps();
        Files.write(dir.resolve("floor.wmo.vmo"),
                VMapFixture.model(floorTriangleAtQuery(10f), new int[]{0, 1, 2}));
        VMapFixture.tree(true, 1).write(dir.resolve("000.vmtree"));
        int tileX = (int) (32 - X / Terrain.SIZE_OF_GRIDS);
        int tileY = (int) (32 - Y / Terrain.SIZE_OF_GRIDS);
        assertTrue(tileX != tileY);
        VMapFixture.create().raw("VMAP_7.0").u32(1)
                .spawn(1, new float[3], 1f, LO, HI, "floor.wmo").u32(0)
                .write(dir.resolve(String.format("000_%02d_%02d.vmtile", tileY, tileX)));
        assertEquals(10f, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 14f, 10f), 1e-2f);
    }

    @Test
    void getHeightWhenTileFileNamedXBeforeYShouldReturnInvalid() throws IOException {
        Path dir = vmaps();
        Files.write(dir.resolve("floor.wmo.vmo"),
                VMapFixture.model(floorTriangleAtQuery(10f), new int[]{0, 1, 2}));
        VMapFixture.tree(true, 1).write(dir.resolve("000.vmtree"));
        int tileX = (int) (32 - X / Terrain.SIZE_OF_GRIDS);
        int tileY = (int) (32 - Y / Terrain.SIZE_OF_GRIDS);
        VMapFixture.create().raw("VMAP_7.0").u32(1)
                .spawn(1, new float[3], 1f, LO, HI, "floor.wmo").u32(0)
                .write(dir.resolve(String.format("000_%02d_%02d.vmtile", tileX, tileY)));
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 14f, 10f));
    }

    @Test
    void tileFileNameWhenTileCoordsShouldSwapXAndY() {
        assertEquals("000_31_32.vmtile", StaticMapTree.tileFileName(0, 32, 31));
        assertEquals("530_05_40.vmtile", StaticMapTree.tileFileName(530, 40, 5));
    }

    @Test
    void getHeightWhenTileOutsideWorldShouldReturnInvalid() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        assertEquals(Terrain.INVALID, VMapManager.fromDataDir(dataDir).getHeight(0, 40000f, Y, 14f, 10f));
    }

    @Test
    void eulerZyxWhenYawQuarterTurnShouldRotateXTowardY() {
        float[] m = ModelInstance.eulerZyx((float) (Math.PI / 2), 0f, 0f);
        assertArrayEquals(new float[]{0f, -1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f}, m, 1e-6f);
    }

    @Test
    void intersectTriangleWhenRayFacesTriangleShouldReportDistance() {
        GroupModel g = new GroupModel(new float[3], new float[3], 0, new float[]{0, 0, 0, 10, 0, 0, 0, 10, 0}, new int[]{0, 1, 2}, Bih.empty());
        float[] dist = {100f};
        assertTrue(g.intersectTriangle(0, Ray.of(2f, 2f, 4f, 0f, 0f, -1f), dist));
        assertEquals(4f, dist[0], 1e-5f);
        assertFalse(g.intersectTriangle(0, Ray.of(2f, 2f, 4f, 0f, 0f, 1f), new float[]{100f}));
        assertFalse(g.intersectTriangle(0, Ray.of(2f, 2f, 4f, 1f, 0f, 0f), new float[]{100f}));
        assertFalse(g.intersectTriangle(0, Ray.of(9f, 9f, 4f, 0f, 0f, -1f), new float[]{100f}));
        assertFalse(g.intersectTriangle(0, Ray.of(2f, 2f, 4f, 0f, 0f, -1f), new float[]{3f}));
    }

    @Test
    void intersectRayWhenSplitNodeShouldVisitOnlyChildUnderRay() {
        int[] tree = {3, Float.floatToRawIntBits(1f), Float.floatToRawIntBits(2f),
                3 << 30, 1, 0, (3 << 30) | 1, 1, 0};
        Bih bih = new Bih(new float[]{0, 0, -1}, new float[]{3, 1, 1}, tree, new int[]{0, 1});
        assertEquals(List.of(1), visited(bih, 2.5f));
        assertEquals(List.of(0), visited(bih, 0.5f));
        assertEquals(List.of(), visited(bih, 1.5f));
    }

    /** Stormwind, Undercity, the Deadmines: 77 buildings with a canal, a moat or a pool had no floors and walls. */
    @Test
    void buildingWithWaterShouldHaveItsFloorAndBlockSight() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        Files.write(vmaps().resolve("floor.wmo.vmo"),
                VMapFixture.model(floorTriangleAtQuery(10f), new int[]{0, 1, 2}, 3, 2));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertEquals("", warned(() -> assertEquals(10f, vmap.getHeight(0, X, Y, 12f, 10f), 1e-3f)));
        assertFalse(vmap.isInLineOfSight(0, X, Y, 0f, X, Y, 20f, true));
    }

    @Test
    void unreadableBuildingShouldBeNamedInTheLogOnce() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        Path file = vmaps().resolve("floor.wmo.vmo");
        byte[] whole = Files.readAllBytes(file);
        Files.write(file, java.util.Arrays.copyOf(whole, whole.length - 20));
        assertNamedOnce();
        Files.write(file, new byte[64]);
        assertNamedOnce();
        Files.delete(file);
        assertNamedOnce();
    }

    private void assertNamedOnce() {
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        String log = warned(() -> {
            vmap.getHeight(0, X, Y, 12f, 10f);
            vmap.getHeight(0, X, Y, 12f, 10f);
        });
        assertEquals(1, log.lines().count(), log);
        assertTrue(log.contains("floor.wmo.vmo not loaded"), log);
    }

    /** The extractor writes no file for a doodad without collision, such as a book. */
    @Test
    void missingDoodadShouldStayOutOfTheLog() throws IOException {
        writeNonTiledModel(0, floorTriangleAtQuery(10f), VMapFixture.HAS_BOUND | 1, "book.m2");
        Files.delete(vmaps().resolve("book.m2.vmo"));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertEquals("", warned(() -> assertEquals(Terrain.INVALID, vmap.getHeight(0, X, Y, 12f, 10f))));
    }

    /** Half of the objects on the continents: the first name with a closing NUL ended the reading of its map tile. */
    @Test
    void nameWithAClosingNulShouldNotHideTheBuildingsAfterIt() throws IOException {
        VMapManager vmap = tileWithCrateAndFloor("crate.m2\0");
        assertEquals("", warned(() -> assertEquals(10f, vmap.getHeight(0, X, Y, 12f, 10f), 1e-3f)));
        assertFalse(vmap.isInLineOfSight(0, X, Y, 0f, X, Y, 20f, true));
        Files.write(vmaps().resolve("crate.m2.vmo"), VMapFixture.model(floorTriangleAtQuery(11f), new int[]{0, 1, 2}));
        assertEquals(11f, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 12f, 10f), 1e-3f);
    }

    @Test
    void mapTileThatStopsHalfwayShouldBeNamedInTheLog() throws IOException {
        VMapManager vmap = tileWithCrateAndFloor("crate.m2");
        Path tile = tileFile();
        Files.write(tile, java.util.Arrays.copyOf(Files.readAllBytes(tile), (int) Files.size(tile) - 2));
        String log = warned(() -> vmap.getHeight(0, X, Y, 12f, 10f));
        assertTrue(log.contains(tile.getFileName() + " read in part"), log);
    }

    @Test
    void isInLineOfSightWhenNoNumberShouldBeClear() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        assertTrue(VMapManager.fromDataDir(dataDir).isInLineOfSight(0, X, Y, 0f, X, Y, Float.NaN, true));
    }

    private Path tileFile() throws IOException {
        int tileX = (int) (32 - X / Terrain.SIZE_OF_GRIDS);
        int tileY = (int) (32 - Y / Terrain.SIZE_OF_GRIDS);
        return vmaps().resolve(String.format("000_%02d_%02d.vmtile", tileY, tileX));
    }

    private VMapManager tileWithCrateAndFloor(String crate) throws IOException {
        Files.write(vmaps().resolve("floor.wmo.vmo"),
                VMapFixture.model(floorTriangleAtQuery(10f), new int[]{0, 1, 2}));
        VMapFixture.tree(true, 2).write(vmaps().resolve("000.vmtree"));
        VMapFixture.create().raw("VMAP_7.0").u32(2)
                .spawn(VMapFixture.HAS_BOUND | 1, 1, new float[3], 1f, LO, HI, crate).u32(0)
                .spawn(2, new float[3], 1f, LO, HI, "floor.wmo").u32(1)
                .write(tileFile());
        return VMapManager.fromDataDir(dataDir);
    }

    private static String warned(Runnable body) {
        var logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("org.tbc.world.vmap");
        var lines = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
        lines.start();
        logger.addAppender(lines);
        try {
            body.run();
        } finally {
            logger.detachAppender(lines);
        }
        return lines.list.stream().map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    /** StaticMapTree::getHeight looks on after a hit: whoever stands upstairs does not sink to the floor below. */
    @Test
    void getHeightWhenALowerFloorComesFirstShouldStillFindTheNearest() throws IOException {
        float[] lower = floorTriangleAtQuery(5f);
        float[] upper = floorTriangleAtQuery(10f);
        float[] both = java.util.Arrays.copyOf(lower, 18);
        System.arraycopy(upper, 0, both, 9, 9);
        Path dir = vmaps();
        Files.write(dir.resolve("house.wmo.vmo"), VMapFixture.model(both, new int[]{0, 1, 2, 3, 4, 5}));
        VMapFixture.tree(false, 1).spawn(1, new float[3], 1f, LO, HI, "house.wmo").u32(0)
                .write(dir.resolve("000.vmtree"));
        assertEquals(10f, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 12f, 20f), 1e-3f);
        assertEquals(5f, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 8f, 20f), 1e-3f);
    }

    @Test
    void getHeightWhenTheLowerBuildingComesFirstShouldStillFindTheNearest() throws IOException {
        Path dir = vmaps();
        Files.write(dir.resolve("cellar.wmo.vmo"), VMapFixture.model(floorTriangleAtQuery(5f), new int[]{0, 1, 2}));
        Files.write(dir.resolve("hall.wmo.vmo"), VMapFixture.model(floorTriangleAtQuery(10f), new int[]{0, 1, 2}));
        VMapFixture.tree(false, 2)
                .spawn(1, new float[3], 1f, LO, HI, "cellar.wmo").u32(0)
                .spawn(2, new float[3], 1f, LO, HI, "hall.wmo").u32(1)
                .write(dir.resolve("000.vmtree"));
        assertEquals(10f, VMapManager.fromDataDir(dataDir).getHeight(0, X, Y, 12f, 20f), 1e-3f);
    }

    @Test
    void isInLineOfSightWhenNoDataDirShouldBeClear() {
        assertTrue(VMapManager.fromDataDir(null).isInLineOfSight(0, X, Y, 0f, X, Y, 20f, true));
    }

    @Test
    void isInLineOfSightWhenWmoSlabBetweenPointsShouldBlock() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertFalse(vmap.isInLineOfSight(0, X, Y, 0f, X, Y, 20f, true));
    }

    @Test
    void isInLineOfSightWhenSameHeightOpenAirShouldBeClear() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertTrue(vmap.isInLineOfSight(0, X, Y, 15f, X + 2f, Y, 15f, true));
    }

    @Test
    void isInLineOfSightWhenM2AndIgnoreM2ShouldStayClear() throws IOException {
        Path dir = vmaps();
        Files.write(dir.resolve("doodad.m2.vmo"), VMapFixture.model(floorTriangleAtQuery(10f), new int[]{0, 1, 2}));
        VMapFixture.tree(false, 1)
                .spawn(VMapFixture.HAS_BOUND | 1, 1, new float[3], 1f, LO, HI, "doodad.m2").u32(0)
                .write(dir.resolve("000.vmtree"));
        VMapManager vmap = VMapManager.fromDataDir(dataDir);
        assertTrue(vmap.isInLineOfSight(0, X, Y, 0f, X, Y, 20f, true));
        assertFalse(vmap.isInLineOfSight(0, X, Y, 0f, X, Y, 20f, false));
    }

    @Test
    void isInLineOfSightWhenTiledSlabShouldBlock() throws IOException {
        Path dir = vmaps();
        Files.write(dir.resolve("floor.wmo.vmo"),
                VMapFixture.model(floorTriangleAtQuery(10f), new int[]{0, 1, 2}));
        VMapFixture.tree(true, 1).write(dir.resolve("000.vmtree"));
        int tileX = (int) (32 - X / Terrain.SIZE_OF_GRIDS);
        int tileY = (int) (32 - Y / Terrain.SIZE_OF_GRIDS);
        VMapFixture.create().raw("VMAP_7.0").u32(1)
                .spawn(1, new float[3], 1f, LO, HI, "floor.wmo").u32(0)
                .write(dir.resolve(String.format("000_%02d_%02d.vmtile", tileY, tileX)));
        assertFalse(VMapManager.fromDataDir(dataDir).isInLineOfSight(0, X, Y, 0f, X, Y, 20f, true));
    }

    @Test
    void clearWhenFeetShareAFloorShouldStayClearAndCeilingShouldBlock() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(20f));
        LineOfSight los = new LineOfSight(VMapManager.fromDataDir(dataDir));
        Creature below = creatureAt(X, Y, 0f);
        Creature beside = creatureAt(X + 1f, Y, 0f);
        assertTrue(los.clear(below, beside));
        assertFalse(los.clear(below, creatureAt(X, Y, 40f)));
        Creature otherMap = creatureAt(X, Y, 40f);
        otherMap.mapId = 1;
        assertFalse(los.clear(below, otherMap));
    }

    @Test
    void isInLineOfSightWhenSamePointShouldBeClear() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        assertTrue(VMapManager.fromDataDir(dataDir).isInLineOfSight(0, X, Y, 10f, X, Y, 10f, true));
    }

    @Test
    void isInLineOfSightWhenRayMissesSlabShouldBeClear() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        assertTrue(VMapManager.fromDataDir(dataDir).isInLineOfSight(0, X + 50f, Y, 0f, X + 50f, Y, 20f, true));
    }

    @Test
    void isInLineOfSightWhenSlabOnMiddleTileShouldBlock() throws IOException {
        float midY = Y + Terrain.SIZE_OF_GRIDS;
        float[] center = VMapManager.convertPosition(X, midY, 10f);
        float[] verts = {center[0] - 5, center[1] - 5, 10f, center[0] + 5, center[1] - 5, 10f,
                center[0], center[1] + 5, 10f};
        Path dir = vmaps();
        Files.write(dir.resolve("floor.wmo.vmo"), VMapFixture.model(verts, new int[]{0, 1, 2}));
        VMapFixture.tree(true, 1).write(dir.resolve("000.vmtree"));
        int tileX = (int) (32 - X / Terrain.SIZE_OF_GRIDS);
        int tileY = (int) (32 - midY / Terrain.SIZE_OF_GRIDS);
        VMapFixture.create().raw("VMAP_7.0").u32(1)
                .spawn(1, new float[3], 1f, LO, HI, "floor.wmo").u32(0)
                .write(dir.resolve(String.format("000_%02d_%02d.vmtile", tileY, tileX)));
        float endY = Y + 2f * Terrain.SIZE_OF_GRIDS;
        assertFalse(VMapManager.fromDataDir(dataDir).isInLineOfSight(0, X, Y, 0f, X, endY, 20f, true));
    }

    @Test
    void chaseWhenShortcutCrossesSlabShouldNotClimb() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        LineOfSight los = new LineOfSight(VMapManager.fromDataDir(dataDir));
        Creature kobold = creatureAt(X, Y, 0f);
        kobold.guid = 2;
        Player party = new Player();
        party.guid = 1;
        party.mapId = 0;
        party.relocate(X + 8f, Y, 30f, 0f);
        kobold.motion.lineOfSight(los);
        kobold.motion.moveChase(party);
        kobold.motion.update(kobold, 1000);
        assertEquals(0f, kobold.z, 0.05f);
        assertEquals(X, kobold.x, 0.05f);
        assertTrue(kobold.chaseUnreachable);
    }

    @Test
    void chaseWhenSameFloorWithLosShouldStillClose() throws IOException {
        writeNonTiledFloor(0, floorTriangleAtQuery(10f));
        LineOfSight los = new LineOfSight(VMapManager.fromDataDir(dataDir));
        Creature kobold = creatureAt(X, Y, 0f);
        kobold.guid = 2;
        Player party = new Player();
        party.guid = 1;
        party.mapId = 0;
        party.relocate(X + 15f, Y, 0f, 0f);
        kobold.motion.lineOfSight(los);
        kobold.motion.moveChase(party);
        kobold.motion.update(kobold, 1000);
        assertTrue(kobold.x > X + 1f, "same-floor chase must still close");
        assertEquals(0f, kobold.z, 0.5f);
        assertFalse(kobold.chaseUnreachable);
    }

    @Test
    void chaseWhenNavStepCrossesWallShouldStayThisSide() throws IOException {
        writeNonTiledFloor(0, wallBetween(X + 0.5f));
        LineOfSight los = new LineOfSight(VMapManager.fromDataDir(dataDir));
        assertFalse(los.clear(0, X, Y, 0f, X + 2f, Y, 0f), "wall fixture must block the step ray");
        Creature kobold = creatureAt(X, Y, 0f);
        kobold.guid = 2;
        Player party = new Player();
        party.guid = 1;
        party.mapId = 0;
        party.relocate(X + 8f, Y, 0f, 0f);
        kobold.motion.pathFinder(PathFinder.requiring(farPoint()));
        kobold.motion.lineOfSight(los);
        kobold.motion.moveChase(party);
        kobold.motion.update(kobold, 200);
        assertEquals(X, kobold.x, 0.05f);
        assertEquals(Y, kobold.y, 0.05f);
        assertTrue(kobold.chaseUnreachable);
    }

    @Test
    void chaseWithoutMeshCrossingADoodadShouldStayThisSide() throws IOException {
        writeNonTiledModel(0, wallBetween(X + 0.5f), VMapFixture.HAS_BOUND | 1, "doodad.m2");
        LineOfSight los = new LineOfSight(VMapManager.fromDataDir(dataDir));
        assertTrue(los.clear(0, X, Y, 0f, X + 2f, Y, 0f), "aggro LOS ignores doodads");
        Creature kobold = creatureAt(X, Y, 0f);
        kobold.guid = 2;
        Player party = new Player();
        party.guid = 1;
        party.mapId = 0;
        party.relocate(X + 8f, Y, 0f, 0f);
        kobold.motion.pathFinder(PathFinder.straightLine());
        kobold.motion.lineOfSight(los);
        kobold.motion.moveChase(party);
        kobold.motion.update(kobold, 200);
        assertEquals(X, kobold.x, 0.05f);
        assertEquals(Y, kobold.y, 0.05f);
        assertTrue(kobold.chaseUnreachable);
    }

    /** Vertical WMO in the plane world-x = wallX, covering the chest-height ray along +X. */
    private static float[] wallBetween(float wallX) {
        float[] a = VMapManager.convertPosition(wallX, Y - 4f, -2f);
        float[] b = VMapManager.convertPosition(wallX, Y + 4f, -2f);
        float[] c = VMapManager.convertPosition(wallX, Y, 6f);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]};
    }

    private static Creature creatureAt(float x, float y, float z) {
        Creature c = new Creature();
        c.mapId = 0;
        c.relocate(x, y, z, 0f);
        return c;
    }

    private static List<Integer> visited(Bih bih, float x) {
        List<Integer> seen = new ArrayList<>();
        bih.intersectRay(Ray.of(x, 0.5f, 5f, 0f, 0f, -1f), (r, entry, d) -> {
            seen.add(entry);
            return false;
        }, new float[]{100f});
        return seen;
    }
}
