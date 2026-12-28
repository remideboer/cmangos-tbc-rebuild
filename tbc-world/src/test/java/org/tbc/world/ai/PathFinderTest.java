package org.tbc.world.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL08-035 — PathFinder wall / NOPATH / shortcut when mesh absent. */
class PathFinderTest {

    @Test
    void calculateWhenNoNavShouldShortcutNotUsingPath() {
        PathFinder pf = PathFinder.straightLine();
        PathFinder.Result r = pf.calculate(0, 0, 0, 0, 10, 0, 0, false, false);
        assertTrue(r.usable());
        assertEquals(PathType.NOT_USING_PATH | PathType.SHORTCUT, r.type());
        assertEquals(10f, r.points().get(0).x(), 1e-4f);
    }

    @Test
    void calculateWhenMeshRequiredAndMissingShouldNopath() {
        PathFinder pf = new PathFinder(null, true);
        PathFinder.Result r = pf.calculate(0, 0, 0, 0, 10, 0, 0, false, false);
        assertTrue(r.nopath());
        assertTrue(r.points().isEmpty());
    }

    @Test
    void calculateWhenWallBetweenShouldRouteAround() {
        GridNavQuery grid = GridNavQuery.wallAtX(5, -2, 2, -20, 20);
        PathFinder pf = PathFinder.requiring(grid);
        PathFinder.Result r = pf.calculate(0, 0, 0, 0, 10, 0, 0, false, false);
        assertEquals(PathType.NORMAL, r.type());
        assertFalse(r.points().isEmpty());
        for (Waypoint p : r.points()) {
            assertFalse(Math.round(p.x()) == 5 && Math.round(p.y()) >= -2 && Math.round(p.y()) <= 2);
        }
        Waypoint last = r.points().get(r.points().size() - 1);
        assertEquals(10f, last.x(), 0.01f);
    }

    @Test
    void calculateWhenDisconnectedShouldNopath() {
        NavQuery island = new GridNavQuery(-2, 2, -2, 2, (x, y) -> x <= 2);
        // dest outside walkable box
        PathFinder pf = PathFinder.requiring(island);
        PathFinder.Result r = pf.calculate(0, 0, 0, 0, 50, 0, 0, false, false);
        assertTrue(r.nopath());
    }

    @Test
    void calculateWhenLedgeBlockedShouldNopath() {
        NavQuery ledge = new GridNavQuery(0, 10, 0, 0, (x, y) -> x < 5);
        PathFinder pf = PathFinder.requiring(ledge);
        PathFinder.Result r = pf.calculate(0, 0, 0, 0, 9, 0, 0, false, false);
        assertTrue(r.nopath());
    }

    @Test
    void calculateWhenForceDestAndEmptyPathShouldNopath() {
        NavQuery none = new NavQuery() {
            @Override
            public boolean available(int mapId) {
                return true;
            }

            @Override
            public List<Waypoint> findPath(int mapId, float sx, float sy, float sz,
                    float dx, float dy, float dz, boolean straightLine) {
                return List.of();
            }

            @Override
            public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius,
                    double angle01, double dist01) {
                return List.of();
            }
        };
        PathFinder pf = PathFinder.requiring(none);
        PathFinder.Result r = pf.calculate(0, 0, 0, 0, 3, 4, 5, true, false);
        assertTrue(r.nopath());
        assertTrue(r.points().isEmpty());
    }

    /** A hill of six yards between two corners at the same height: the route goes over it, not through it. */
    @Test
    void aRouteFollowsTheGroundOverAHill() {
        List<Waypoint> route = overGround(x -> 6f - Math.abs(x - 10f) * 0.6f);
        assertEquals(List.of(4f, 8f, 12f, 16f, 20f), route.stream().map(Waypoint::x).toList());
        for (Waypoint p : route) {
            assertEquals(6f - Math.abs(p.x() - 10f) * 0.6f, p.z(), 0.01f, "at " + p.x());
        }
    }

    @Test
    void aRouteFollowsTheGroundThroughADip() {
        assertEquals(-3f, overGround(x -> Math.abs(x - 10f) * 0.5f - 5f).get(1).z() + 1f, 0.01f);
    }

    /** Few points: the client smooths every one of them. */
    @Test
    void aFlatRouteStaysOneLine() {
        assertEquals(1, overGround(x -> 0.3f).size());
    }

    @Test
    void aRouteWithoutAKnownFloorStaysOneLine() {
        assertEquals(1, overGround(x -> Float.NaN).size());
    }

    /** From (0, 0) to (20, 0) over a mesh that knows the two ends only; the floor is sought near the last known height. */
    private static List<Waypoint> overGround(java.util.function.UnaryOperator<Float> height) {
        PathFinder pf = PathFinder.requiring(new GridNavQuery(-30, 30, -30, 30, (x, y) -> true))
                .over((map, x, y, z, range) -> {
                    float ground = height.apply(x);
                    return ground > z + 2f || ground < z - range ? Float.NaN : ground;
                });
        return pf.calculate(0, 0, 0, 0, 20, 0, 0, false, true).points();
    }
}
