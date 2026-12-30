package org.tbc.world.mmap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.ai.NavQuery;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.map.Terrain;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The navmesh of the world, from the files in {@code mmaps}: where a creature can walk, around walls and over bridges.
 * Without the files or the native library {@link #available} is false.
 *
 * <p>Changes when: the navmesh files or the native library change.
 * <p>Works with: {@link DetourNative} (does the searching), {@code PathFinder} (asks for a path through
 * {@link NavQuery}).
 */
public final class MMapManager implements NavQuery {
    public static final int MMAP_MAGIC = 0x4d4d4150;
    public static final int MMAP_VERSION = 8;

    private static final Logger log = LoggerFactory.getLogger(MMapManager.class);

    private final Path mmapsDir;
    private final boolean enabled;
    private final boolean nativeReady;
    private final Map<Integer, Boolean> mapFiles = new ConcurrentHashMap<>();

    public static MMapManager fromDataDir(Path dataDir, boolean enabled) {
        Path dir = dataDir == null ? null : dataDir.resolve("mmaps");
        boolean on = enabled && dir != null && Files.isDirectory(dir);
        MMapManager m = new MMapManager(dir, on, DetourNative.isLoaded());
        if (m.nativeReady && dataDir != null) {
            try {
                DetourNative.setDataDir(dataDir.toAbsolutePath().toString());
            } catch (UnsatisfiedLinkError ignored) {
                return new MMapManager(dir, on, false);
            }
        }
        return m;
    }

    MMapManager(Path mmapsDir, boolean enabled, boolean nativeReady) {
        this.mmapsDir = mmapsDir;
        this.enabled = enabled;
        this.nativeReady = nativeReady;
    }

    /** Tells in world.log at the start whether creatures walk around obstacles. */
    public void logState() {
        String problem = problem(DetourNative.failure());
        if (problem.isEmpty()) {
            log.info("Navigation: loaded, creatures walk around obstacles ({})", mmapsDir);
        } else {
            log.warn("Navigation: NOT loaded, creatures walk in straight lines: {}", problem);
        }
    }

    /** What keeps it from finding routes; empty when nothing does. */
    String problem(String libraryFailure) {
        if (!enabled) {
            return mmapsDir == null || !Files.isDirectory(mmapsDir) ? "no mmaps folder in DataDir (" + mmapsDir + ")"
                    : "mmap.enabled = 0";
        }
        return nativeReady ? "" : "library tbcnav did not load: " + libraryFailure;
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean nativeReady() {
        return nativeReady;
    }

    /** True when the mmap params file exists (MMAP v8). */
    public boolean hasMapFile(int mapId) {
        if (mmapsDir == null) {
            return false;
        }
        Path f = mmapsDir.resolve(String.format("%03d.mmap", mapId));
        if (!Files.isRegularFile(f)) {
            return false;
        }
        try {
            byte[] raw = Files.readAllBytes(f);
            if (raw.length < 4) {
                return false;
            }
            // dtNavMeshParams blob — presence is enough; native validates on load.
            return raw.length >= 28;
        } catch (Exception e) {
            return false;
        }
    }

    /** Tile header magic/version (MoveMap.cpp addTile). */
    public static boolean validTileHeader(byte[] header) {
        if (header == null || header.length < 20) {
            return false;
        }
        ByteBuffer b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        return b.getInt() == MMAP_MAGIC && b.getInt() >= 0 && b.getInt() == MMAP_VERSION;
    }

    @Override
    public boolean available(int mapId) {
        return enabled && nativeReady && mapFiles.computeIfAbsent(mapId, this::hasMapFile);
    }

    /**
     * Reads the routes of a tile. The library holds up every other route meanwhile, so the file comes into the memory of
     * the system first, and {@code quiet} picks the moment to load it.
     */
    public void read(int mapId, int gx, int gy, Consumer<Runnable> quiet) {
        if (!available(mapId)) {
            return;
        }
        Path tile = mmapsDir.resolve(String.format("%03d%02d%02d.mmtile", mapId, gx, gy));
        try (InputStream in = Files.newInputStream(tile)) {
            in.transferTo(OutputStream.nullOutputStream());
        } catch (IOException e) {
            return; // no routes here, which is what the library finds as well
        }
        float x = (32 - gx - 0.5f) * Terrain.SIZE_OF_GRIDS;
        float y = (32 - gy - 0.5f) * Terrain.SIZE_OF_GRIDS;
        quiet.accept(() -> DetourNative.findPath(mapId, x, y, 0f, x, y, 0f, false));
    }

    @Override
    public List<Waypoint> findPath(int mapId, float sx, float sy, float sz,
            float dx, float dy, float dz, boolean straightLine) {
        if (!available(mapId)) {
            return List.of();
        }
        float[] pts = DetourNative.findPath(mapId, sx, sy, sz, dx, dy, dz, straightLine);
        return decode(pts);
    }

    @Override
    public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius,
            double angle01, double dist01) {
        if (!available(mapId)) {
            return List.of();
        }
        float[] pts = DetourNative.randomPoint(mapId, hx, hy, hz, radius, (float) angle01, (float) dist01);
        return decode(pts);
    }

    static List<Waypoint> decode(float[] xyz) {
        if (xyz == null || xyz.length < 3 || xyz.length % 3 != 0) {
            return List.of();
        }
        List<Waypoint> out = new ArrayList<>(xyz.length / 3);
        for (int i = 0; i < xyz.length; i += 3) {
            out.add(new Waypoint(xyz[i], xyz[i + 1], xyz[i + 2]));
        }
        return out;
    }
}
