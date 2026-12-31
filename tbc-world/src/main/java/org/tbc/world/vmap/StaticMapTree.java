package org.tbc.world.vmap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.map.SurroundingTiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * All buildings of one map, loaded tile by tile when somebody asks. CMaNGOS StaticMapTree.
 *
 * <p>Changes when: the format of the .vmtree files changes, or the moment of loading.
 * <p>Works with: {@link Bih} (which buildings to try), {@link ModelInstance} (one of them), {@link VMapManager} (has
 * one per map).
 */
final class StaticMapTree {
    private static final Logger log = LoggerFactory.getLogger(StaticMapTree.class);

    private static final long SLOW_MS = 20;

    private final int mapId;
    private final Path basePath;
    private final Function<String, WorldModel> models;
    private final Bih tree;
    private final boolean tiled;
    private final ModelInstance[] values;
    private final Set<Integer> loadedTiles = ConcurrentHashMap.newKeySet();
    private final Object reading = new Object();

    private StaticMapTree(int mapId, Path basePath, Function<String, WorldModel> models, Bih tree, boolean tiled) {
        this.mapId = mapId;
        this.basePath = basePath;
        this.models = models;
        this.tree = tree;
        this.tiled = tiled;
        this.values = new ModelInstance[tree.primCount()];
    }

    static String treeFileName(int mapId) {
        return String.format("%03d.vmtree", mapId);
    }

    /** MapTree.cpp getTileFileName: tileY precedes tileX. */
    static String tileFileName(int mapId, int tileX, int tileY) {
        return String.format("%03d_%02d_%02d.vmtile", mapId, tileY, tileX);
    }

    /** InitMap; null when the file is missing, has a wrong magic or is truncated. */
    static StaticMapTree open(int mapId, Path basePath, Function<String, WorldModel> models) {
        Path file = basePath.resolve(treeFileName(mapId));
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            VMapReader r = VMapReader.open(file);
            if (!r.chunk(VMapManager.MAGIC)) {
                return null;
            }
            boolean tiled = r.u8() != 0;
            if (!r.chunk("NODE")) {
                return null;
            }
            Bih tree = Bih.read(r);
            if (!r.chunk("GOBJ")) {
                return null;
            }
            StaticMapTree map = new StaticMapTree(mapId, basePath, models, tree, tiled);
            if (!tiled) {
                map.readSpawns(r, Integer.MAX_VALUE);
            }
            return map;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** LoadMapTile once per tile; a missing tile file is remembered as empty. */
    void ensureTile(int tileX, int tileY) {
        int tile = (tileX << 8) | tileY;
        if (!tiled || loadedTiles.contains(tile)) {
            return;
        }
        long start = System.nanoTime();
        synchronized (reading) {
            if (!loadedTiles.contains(tile)) {
                readTile(tileX, tileY);
                loadedTiles.add(tile); // last: from here on the answer is complete
            }
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        if (ms >= SLOW_MS && !SurroundingTiles.THREAD.equals(Thread.currentThread().getName())) {
            log.warn("Building files: {} itself had to wait {} ms for map {} tile {},{}", Thread.currentThread().getName(),
                    ms, mapId, tileX, tileY);
        }
    }

    private void readTile(int tileX, int tileY) {
        Path file = basePath.resolve(tileFileName(mapId, tileX, tileY));
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            VMapReader r = VMapReader.open(file);
            if (r.chunk(VMapManager.MAGIC)) {
                readSpawns(r, r.u32());
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Map tile {} read in part: enemies see and walk through the buildings it still had. {}",
                    file.getFileName(), e.toString());
        }
    }

    private void readSpawns(VMapReader r, int max) {
        for (int i = 0; i < max; i++) {
            ModelInstance.Spawn spawn = ModelInstance.Spawn.read(r);
            if (spawn == null || !r.hasRemaining()) {
                return;
            }
            int ref = r.u32();
            if (ref < 0 || ref >= values.length || values[ref] != null) {
                continue;
            }
            ModelInstance placed = new ModelInstance(spawn, models.apply(spawn.name()));
            synchronized (this) {
                values[ref] = placed;
            }
        }
    }

    /** StaticMapTree::getHeight; +inf when nothing is hit. Position is in vmap internal coordinates. */
    synchronized float getHeight(float x, float y, float z, float maxSearchDist) {
        float dirZ = maxSearchDist >= 0f ? -1f : 1f;
        float[] maxDist = {Math.abs(maxSearchDist)};
        boolean[] hit = {false};
        tree.intersectRay(Ray.of(x, y, z, 0f, 0f, dirZ).toNearest(), (ray, entry, d) -> {
            ModelInstance instance = values[entry];
            if (instance != null && instance.intersectRay(ray, d)) {
                hit[0] = true;
            }
            return false;
        }, maxDist);
        if (!hit[0]) {
            return Float.POSITIVE_INFINITY;
        }
        return maxSearchDist >= 0f ? z - maxDist[0] : z + maxDist[0];
    }

    /** StaticMapTree::getAreaInfo: the room with the highest floor under a point, or null. Never reads a tile. */
    synchronized Room roomAt(float x, float y, float z) {
        Room[] highest = {null};
        tree.intersectRay(Ray.at(new float[]{x, y, z}, new float[]{0f, 0f, -1f}), (ray, entry, d) -> {
            ModelInstance instance = values[entry];
            Room room = instance == null ? null : instance.roomAt(x, y, z);
            if (room != null && (highest[0] == null || room.floor() > highest[0].floor())) {
                highest[0] = room;
            }
            return false;
        }, new float[]{Room.POINT});
        return highest[0];
    }

    /**
     * StaticMapTree::isInLineOfSight. Position is vmap-internal. True when nothing is hit.
     * A segment without a length, or with NaN in it, is clear: the walk through the tree would not end.
     */
    synchronized boolean isInLineOfSight(float x1, float y1, float z1, float x2, float y2, float z2,
            boolean ignoreM2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        float maxDist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!(maxDist >= 1e-10f)) {
            return true;
        }
        float inv = 1f / maxDist;
        float[] dist = {maxDist};
        boolean[] hit = {false};
        tree.intersectRay(Ray.of(x1, y1, z1, dx * inv, dy * inv, dz * inv), (ray, entry, d) -> {
            ModelInstance instance = values[entry];
            if (instance != null && instance.intersectRay(ray, d, ignoreM2)) {
                hit[0] = true;
                return true;
            }
            return false;
        }, dist);
        return !hit[0];
    }
}
