package org.tbc.world.map;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.tbc.world.vmap.VMapManager;

/**
 * The height of the floor under a creature. Of the ground and all floors of a building it chooses the one that belongs
 * to the height at which the creature already is. CMaNGOS GetHeightInRange and GetHeightStatic.
 *
 * <p>Changes when: the choice between floors changes.
 * <p>Works with: {@link Terrain} (the ground), {@code VMapManager} (buildings), {@link CreatureGrounding} (when to
 * keep the height of the database), {@code MotionMaster} (asks at every step).
 */
public final class SurfaceQuery {
    /** GridDefines.h DEFAULT_HEIGHT_SEARCH. */
    public static final float DEFAULT_HEIGHT_SEARCH = 10f;

    /** VMapManager2::getHeight shape; a miss is at or below {@link #INVALID_HEIGHT}. */
    @FunctionalInterface
    interface VmapHeight {
        float getHeight(int mapId, float x, float y, float z, float maxSearchDist);
    }

    /** MapDefines INVALID_HEIGHT: anything at or below is "no height". */
    private static final float INVALID_HEIGHT = -100000f;

    private final List<GeometryProvider> providers;
    private final boolean available;
    private final Function<QueryArgs, SurfaceResult> override;
    /** Missing vmaps stay clear. {@link #combine} replaces this when a manager is loaded. */
    private LineOfSight sight = new LineOfSight(VMapManager.fromDataDir(null));

    private Outdoors outdoors = Outdoors.EVERYWHERE;
    private SurroundingTiles tiles = new SurroundingTiles((mapId, x, y) -> { });
    private Terrain.Height adt = Terrain.NONE;
    private VmapHeight vmap = (mapId, x, y, z, search) -> INVALID_HEIGHT;

    private record QueryArgs(int mapId, float x, float y, float hintZ, int inhabitType, float maxSearchDist) {
    }

    private SurfaceQuery(List<GeometryProvider> providers, boolean available,
            Function<QueryArgs, SurfaceResult> override) {
        this.providers = providers;
        this.available = available;
        this.override = override;
    }

    public static SurfaceQuery of(GeometryProvider... providers) {
        List<GeometryProvider> list = new ArrayList<>();
        if (providers != null) {
            for (GeometryProvider p : providers) {
                if (p != null) {
                    list.add(p);
                }
            }
        }
        return new SurfaceQuery(List.copyOf(list), !list.isEmpty(), null);
    }

    public static SurfaceQuery unavailable() {
        return new SurfaceQuery(List.of(), false, null);
    }

    /**
     * ADT-only adapter. Keeps floor-safe rule: never pull down to ADT far below the hint
     * (building floors sit above terrain under WMOs). Near-hint ADT syncs outdoor slopes.
     */
    public static SurfaceQuery fromHeight(Terrain.Height height) {
        Terrain.Height h = height == null ? Terrain.NONE : height;
        return new SurfaceQuery(List.of(), true, args -> {
            if (CreatureGrounding.canFly(args.inhabitType)) {
                return SurfaceResult.valid(args.hintZ);
            }
            float mapZ = h.at(args.mapId, args.x, args.y, args.hintZ);
            if (!Float.isFinite(mapZ) || mapZ <= Terrain.INVALID + 1) {
                return SurfaceResult.noFloor();
            }
            if (Math.abs(args.hintZ - mapZ) <= CreatureGrounding.SNAP_EPSILON) {
                return SurfaceResult.valid(mapZ);
            }
            if (mapZ < args.hintZ - CreatureGrounding.SNAP_EPSILON) {
                return SurfaceResult.valid(args.hintZ);
            }
            if (mapZ <= args.hintZ + args.maxSearchDist) {
                return SurfaceResult.valid(mapZ);
            }
            return SurfaceResult.valid(args.hintZ);
        });
    }

    /** TerrainInfo::GetHeightStatic with ADT + VMAP; falls back to {@link #fromHeight} when vmap misses. */
    public static SurfaceQuery combine(Terrain.Height adt, VMapManager vmap) {
        if (vmap == null) {
            return fromHeight(adt);
        }
        SurfaceQuery query = combineHeights(adt, vmap::getHeight);
        query.sight = new LineOfSight(vmap);
        query.adt = adt == null ? Terrain.NONE : adt;
        query.vmap = vmap::getHeight;
        query.outdoors = new Outdoors(query.adt, vmap::roomAt);
        return query;
    }

    static SurfaceQuery combineHeights(Terrain.Height adt, VmapHeight vmap) {
        Terrain.Height h = adt == null ? Terrain.NONE : adt;
        SurfaceQuery adtOnly = fromHeight(h);
        return new SurfaceQuery(List.of(), true, args -> {
            if (CreatureGrounding.canFly(args.inhabitType)) {
                return SurfaceResult.valid(args.hintZ);
            }
            float mapZ = h.at(args.mapId, args.x, args.y, Terrain.INVALID);
            boolean haveMap = Float.isFinite(mapZ) && mapZ > INVALID_HEIGHT;
            float z2 = args.hintZ + 2f;
            float search = args.maxSearchDist;
            if (haveMap && z2 - mapZ > search) {
                search = z2 - mapZ + 1f;
            }
            float vmapZ = vmap.getHeight(args.mapId, args.x, args.y, z2, search);
            if (vmapZ <= INVALID_HEIGHT) {
                vmapZ = vmap.getHeight(args.mapId, args.x, args.y, z2, 10000f);
            }
            if (vmapZ <= INVALID_HEIGHT && haveMap && mapZ > z2 && Math.abs(z2 - mapZ) > 30f) {
                vmapZ = vmap.getHeight(args.mapId, args.x, args.y, z2, -search);
            }
            if (vmapZ <= INVALID_HEIGHT && haveMap && z2 < mapZ) {
                vmapZ = vmap.getHeight(args.mapId, args.x, args.y, mapZ + 2f, DEFAULT_HEIGHT_SEARCH);
            }
            if (vmapZ <= INVALID_HEIGHT) {
                return adtOnly.query(args.mapId, args.x, args.y, args.hintZ, args.inhabitType,
                        args.maxSearchDist);
            }
            if (!haveMap) {
                return SurfaceResult.valid(vmapZ);
            }
            // Under the terrain: the vmap is a cave floor. A hit on another storey is a roof.
            if (args.hintZ < mapZ) {
                if (sameStorey(args.hintZ, vmapZ)) {
                    return SurfaceResult.valid(vmapZ);
                }
                return SurfaceResult.valid(args.hintZ);
            }
            // Building, bridge, or stair above the ADT. Lift a hint that is underneath it.
            if (vmapZ > mapZ) {
                return SurfaceResult.valid(vmapZ);
            }
            // Hint is already on that higher surface. Do not bury it in the ADT.
            if (args.hintZ > mapZ + CreatureGrounding.SNAP_EPSILON) {
                return SurfaceResult.valid(args.hintZ);
            }
            return SurfaceResult.valid(mapZ);
        });
    }

    /** Map::GetHeightInRange: the floor within {@code range} yards of {@code z}, or {@link Float#NaN}. */
    public float floorInRange(int mapId, float x, float y, float z, float range) {
        float ground = adt.at(mapId, x, y, Terrain.INVALID);
        float building = vmap.getHeight(mapId, x, y, z + 2f, range + 2f);
        float up = Math.abs(ground - z);
        float down = Math.abs(building - z);
        if (up >= range && down >= range) {
            return Float.NaN;
        }
        if (up >= range || down < range && (building > ground || up > down)) {
            return building;
        }
        return ground;
    }

    /** {@code files} reads what this answers from. */
    public void readBy(SurroundingTiles.Source files) {
        tiles = new SurroundingTiles(files);
    }

    public SurroundingTiles tiles() {
        return tiles;
    }

    public LineOfSight lineOfSight() {
        return sight;
    }

    public Outdoors outdoors() {
        return outdoors;
    }

    public SurfaceResult query(int mapId, float x, float y, float hintZ, int inhabitType) {
        return query(mapId, x, y, hintZ, inhabitType, DEFAULT_HEIGHT_SEARCH);
    }

    public SurfaceResult query(int mapId, float x, float y, float hintZ, int inhabitType,
            float maxSearchDist) {
        if (override != null) {
            return override.apply(new QueryArgs(mapId, x, y, hintZ, inhabitType, maxSearchDist));
        }
        if (CreatureGrounding.canFly(inhabitType)) {
            return SurfaceResult.valid(hintZ);
        }
        if (!available) {
            return SurfaceResult.unavailable(hintZ);
        }
        List<Float> candidates = new ArrayList<>();
        boolean sawProvider = false;
        for (GeometryProvider p : providers) {
            float[] floors = p.floors(mapId, x, y);
            if (floors == null) {
                continue;
            }
            sawProvider = true;
            for (float z : floors) {
                if (!Float.isFinite(z)) {
                    continue;
                }
                if (Math.abs(z - hintZ) <= maxSearchDist) {
                    candidates.add(z);
                }
            }
        }
        if (!sawProvider) {
            return SurfaceResult.unavailable(hintZ);
        }
        if (candidates.isEmpty()) {
            return SurfaceResult.noFloor();
        }
        float best = candidates.get(0);
        float bestDist = Math.abs(best - hintZ);
        for (int i = 1; i < candidates.size(); i++) {
            float z = candidates.get(i);
            float d = Math.abs(z - hintZ);
            if (d < bestDist) {
                best = z;
                bestDist = d;
            }
        }
        return SurfaceResult.valid(best);
    }

    /**
     * UpdateAllowedPositionZ for a follower. The downward ray starts at the higher of the path
     * point and the master's client Z, so a navmesh point already under the tread still hits it.
     */
    public static float allowedPositionZ(SurfaceQuery surfaces, int mapId, float x, float y,
            float pointZ, float masterZ, int inhabitType) {
        float hint = Math.max(pointZ, masterZ);
        return resolveOrHint(surfaces.query(mapId, x, y, hint, inhabitType), hint);
    }

    /**
     * Relocate helper. A floor above the hint is a lift. A floor more than one storey below
     * stays the path or spawn hint.
     */
    public static float resolveOrHint(SurfaceResult result, float hintZ) {
        if (result != null && result.kind() == SurfaceResult.Kind.VALID) {
            float floor = result.z();
            if (floor >= hintZ || sameStorey(hintZ, floor)) {
                return floor;
            }
        }
        return hintZ;
    }

    private static boolean sameStorey(float hintZ, float floorZ) {
        return Math.abs(hintZ - floorZ) <= LineOfSight.FLOOR_STEP_YARDS;
    }
}
