package org.tbc.world.vmap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.tbc.world.map.Terrain;

/**
 * What the server knows of buildings, trees and rocks: whether they block the sight, the height of a floor in them, and
 * the room at a point. The files in {@code vmaps} are read when they are first needed; one that is missing or damaged gives
 * {@link Terrain#INVALID}. CMaNGOS VMapManager2.
 */
public final class VMapManager {
    static final String MAGIC = "VMAP_7.0";
    private static final float MID = 0.5f * 64.0f * 533.33333333f;

    private final Path dir;
    private final ConcurrentHashMap<Integer, Optional<StaticMapTree>> trees = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Optional<WorldModel>> models = new ConcurrentHashMap<>();

    public static VMapManager fromDataDir(Path dataDir) {
        return new VMapManager(dataDir == null ? null : dataDir.resolve("vmaps"));
    }

    private VMapManager(Path dir) {
        this.dir = dir != null && Files.isDirectory(dir) ? dir : null;
    }

    /** VMapManager2::convertPositionToInternalRep. */
    static float[] convertPosition(float x, float y, float z) {
        return new float[]{MID - x, MID - y, z};
    }

    /**
     * VMapManager2::isInLineOfSight. No tree (LOS calc disabled / missing vmaps) is clear.
     * {@code ignoreM2} skips doodads; WMO shells still block.
     */
    public boolean isInLineOfSight(int mapId, float x1, float y1, float z1, float x2, float y2, float z2,
            boolean ignoreM2) {
        StaticMapTree tree = mapTree(mapId);
        if (tree == null) {
            return true;
        }
        ensureSegmentTiles(tree, x1, y1, x2, y2);
        float[] a = convertPosition(x1, y1, z1);
        float[] b = convertPosition(x2, y2, z2);
        return tree.isInLineOfSight(a[0], a[1], a[2], b[0], b[1], b[2], ignoreM2);
    }

    /** Ground height below (maxSearchDist >= 0) or above (< 0) z; {@link Terrain#INVALID} on miss. */
    public float getHeight(int mapId, float x, float y, float z, float maxSearchDist) {
        int tileX = tileCoord(x);
        int tileY = tileCoord(y);
        if (tileX < 0 || tileX > 63 || tileY < 0 || tileY > 63) {
            return Terrain.INVALID;
        }
        StaticMapTree tree = mapTree(mapId);
        if (tree == null) {
            return Terrain.INVALID;
        }
        tree.ensureTile(tileX, tileY);
        float[] pos = convertPosition(x, y, z);
        float height = tree.getHeight(pos[0], pos[1], pos[2], maxSearchDist);
        return height < Float.POSITIVE_INFINITY ? height : Terrain.INVALID;
    }

    /**
     * VMapManager2::getAreaInfo: the room of a building at a point, or null in the open. It never waits for the disk: a
     * tile that nobody read yet has no rooms.
     */
    public Room roomAt(int mapId, float x, float y, float z) {
        Optional<StaticMapTree> tree = trees.get(mapId);
        if (tree == null || tree.isEmpty()) {
            return null;
        }
        float[] pos = convertPosition(x, y, z);
        return tree.get().roomAt(pos[0], pos[1], pos[2]);
    }

    private StaticMapTree mapTree(int mapId) {
        if (dir == null) {
            return null;
        }
        // Not computeIfAbsent: reading in there holds up who asks for another map.
        Optional<StaticMapTree> tree = trees.get(mapId);
        if (tree == null) {
            Optional<StaticMapTree> read = Optional.ofNullable(StaticMapTree.open(mapId, dir, this::model));
            Optional<StaticMapTree> earlier = trees.putIfAbsent(mapId, read);
            tree = earlier == null ? read : earlier;
        }
        return tree.orElse(null);
    }

    /** Reads the buildings of a tile. Questions about tiles that are there already do not wait for it. */
    public void read(int mapId, int tileX, int tileY) {
        StaticMapTree tree = mapTree(mapId);
        if (tree != null) {
            tree.ensureTile(tileX, tileY);
        }
    }

    private static int tileCoord(float world) {
        return (int) (32 - world / Terrain.SIZE_OF_GRIDS);
    }

    /** Load every map tile the world-space segment crosses so a doorway ray sees both sides. */
    private static void ensureSegmentTiles(StaticMapTree tree, float x1, float y1, float x2, float y2) {
        int x = tileCoord(x1);
        int y = tileCoord(y1);
        int xEnd = tileCoord(x2);
        int yEnd = tileCoord(y2);
        int dx = Math.abs(xEnd - x);
        int dy = Math.abs(yEnd - y);
        int sx = x < xEnd ? 1 : -1;
        int sy = y < yEnd ? 1 : -1;
        int err = dx - dy;
        while (true) {
            if (x >= 0 && x <= 63 && y >= 0 && y <= 63) {
                tree.ensureTile(x, y);
            }
            if (x == xEnd && y == yEnd) {
                return;
            }
            int e2 = err * 2;
            if (e2 > -dy) {
                err -= dy;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                y += sy;
            }
        }
    }

    private WorldModel model(String name) {
        Optional<WorldModel> model = models.get(name);
        if (model == null) {
            Optional<WorldModel> read = Optional.ofNullable(WorldModel.read(dir.resolve(name + ".vmo")));
            Optional<WorldModel> earlier = models.putIfAbsent(name, read);
            model = earlier == null ? read : earlier;
        }
        return model.orElse(null);
    }
}
