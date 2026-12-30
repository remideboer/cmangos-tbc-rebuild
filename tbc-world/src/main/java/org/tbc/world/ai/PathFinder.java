package org.tbc.world.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * A way from one point to another around walls and gaps, or a random point that can be reached. CMaNGOS PathFinder.
 *
 * <p>Without a navmesh ({@link NavQuery}) it answers with a straight line, {@link PathType#NOT_USING_PATH}. With one,
 * a point that cannot be reached gives {@link PathType#NOPATH}.
 *
 * <p>Changes when: the judgement of a path changes (too long, too far beside the target).
 * <p>Works with: {@link NavQuery} (searches the navmesh), {@link MotionMaster} (walks the path).
 */
public final class PathFinder {
    public record Result(int type, List<Waypoint> points) {
        public boolean nopath() {
            return PathType.nopath(type);
        }

        public boolean usable() {
            return PathType.usable(type);
        }
    }

    /** The floor within {@code range} yards of {@code z}, or NaN. */
    @FunctionalInterface
    public interface Floor {
        float near(int mapId, float x, float y, float z, float range);
    }

    /** SMOOTH_PATH_STEP_SIZE. */
    private static final float STEP_YARDS = 4f;
    /** The look upwards is two yards ({@code floorInRange}); the steepest slope of the mesh, 60 degrees, stays below it. */
    private static final float LOOK_YARDS = 1f;
    private static final float FLOOR_RANGE = 5f;
    /** A straight line this close to the ground is good enough. */
    private static final float SLACK = 0.4f;

    private final NavQuery nav;
    private Floor floor = (mapId, x, y, z, range) -> Float.NaN;
    /** When true, missing mesh is NOPATH (lab with mmap.enabled). CI false → shortcut. */
    private final boolean requireMesh;

    public PathFinder(NavQuery nav, boolean requireMesh) {
        this.nav = nav;
        this.requireMesh = requireMesh;
    }

    public static PathFinder straightLine() {
        return new PathFinder(null, false);
    }

    public static PathFinder requiring(NavQuery nav) {
        return new PathFinder(nav, true);
    }

    /**
     * PathFinder::findSmoothPath and NormalizePath. The mesh gives corners only, and a line between two corners cuts
     * through a hill or floats over a dip.
     */
    public PathFinder over(Floor ground) {
        this.floor = ground;
        return this;
    }

    private List<Waypoint> alongTheGround(int mapId, Waypoint from, List<Waypoint> corners) {
        List<Waypoint> path = new ArrayList<>();
        Waypoint at = from;
        for (Waypoint corner : corners) {
            path.addAll(between(mapId, at, corner));
            path.add(corner);
            at = corner;
        }
        return List.copyOf(path);
    }

    private List<Waypoint> between(int mapId, Waypoint a, Waypoint b) {
        int looks = (int) Math.ceil(Math.hypot(b.x() - a.x(), b.y() - a.y()) / LOOK_YARDS);
        int each = Math.round(STEP_YARDS / LOOK_YARDS);
        List<Waypoint> steps = new ArrayList<>();
        boolean bends = false;
        float z = a.z();
        for (int i = 1; i < looks; i++) {
            float t = i / (float) looks;
            float x = a.x() + (b.x() - a.x()) * t;
            float y = a.y() + (b.y() - a.y()) * t;
            float line = a.z() + (b.z() - a.z()) * t;
            float ground = floor.near(mapId, x, y, z, FLOOR_RANGE);
            z = Float.isNaN(ground) ? line : ground;
            bends |= Math.abs(z - line) > SLACK;
            if (i % each == 0) {
                steps.add(new Waypoint(x, y, z));
            }
        }
        return bends ? steps : List.of();
    }

    public Result calculate(int mapId, float sx, float sy, float sz,
            float dx, float dy, float dz, boolean forceDest, boolean straightLine) {
        if (nav == null || !nav.available(mapId)) {
            if (requireMesh) {
                return new Result(PathType.NOPATH, List.of());
            }
            return shortcut(dx, dy, dz);
        }
        List<Waypoint> path = nav.findPath(mapId, sx, sy, sz, dx, dy, dz, straightLine);
        if (path == null || path.isEmpty()) {
            return new Result(PathType.NOPATH, List.of());
        }
        return new Result(PathType.NORMAL, alongTheGround(mapId, new Waypoint(sx, sy, sz), path));
    }

    public Result randomPoint(int mapId, float hx, float hy, float hz, float radius,
            DoubleSupplier rng) {
        double a = rng == null ? 0 : rng.getAsDouble();
        double d = rng == null ? 1 : rng.getAsDouble();
        if (nav == null || !nav.available(mapId)) {
            if (requireMesh) {
                return new Result(PathType.NOPATH, List.of());
            }
            float x = hx + (float) (Math.cos(a * Math.PI * 2) * d * radius);
            float y = hy + (float) (Math.sin(a * Math.PI * 2) * d * radius);
            return shortcut(x, y, hz);
        }
        List<Waypoint> path = nav.randomPoint(mapId, hx, hy, hz, radius, a, d);
        if (path == null || path.isEmpty()) {
            return new Result(PathType.NOPATH, List.of());
        }
        return new Result(PathType.NORMAL, List.copyOf(path));
    }

    private static Result shortcut(float x, float y, float z) {
        List<Waypoint> pts = new ArrayList<>(1);
        pts.add(new Waypoint(x, y, z));
        return new Result(PathType.NOT_USING_PATH | PathType.SHORTCUT, pts);
    }
}
