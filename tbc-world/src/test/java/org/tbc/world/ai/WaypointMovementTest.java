package org.tbc.world.ai;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.session.TaxiHandler;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MovementType 2 / 1 (context pack creature-waypoints): loop, waittime, resume after evade, wander radius. */
class WaypointMovementTest {
    private static final float NO_O = Float.NaN;

    @Test
    void waypointWhenLastPointReachedShouldWalkToTheFirstAgain() {
        List<WaypointNode> path = List.of(node(5, 0, 0), node(5, 5, 0), node(0, 0, 0));
        Creature c = patrol(path);

        tick(c, 2_000, 50);
        assertEquals(1, c.motion.waypointIndex(), "node 1 reached");
        tick(c, 2_000, 50);
        assertEquals(2, c.motion.waypointIndex());
        tick(c, 2_900, 50);
        assertEquals(0, c.motion.waypointIndex(), "last node reached: back to the first");
        assertEquals(0f, c.x, 0.2f, "at the first point again (already stepping on)");
        tick(c, 2_000, 50);
        assertEquals(5f, c.x, 0.01f);
        assertEquals(1, c.motion.waypointIndex(), "second lap");
    }

    @Test
    void waypointWhenStartingShouldSendAWalkSplineToTheFirstNode() {
        Creature c = patrol(List.of(node(10, 0, 0), node(0, 0, 0)));
        byte[] spline = c.motion.update(c, 50);
        assertNotNull(spline);
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        assertEquals(TaxiHandler.MONSTER_MOVE_NORMAL, pkt.getU8());
        assertEquals(0, pkt.getU32() & TaxiHandler.SPLINE_FLAG_RUNMODE, "walk, not run");
        assertEquals(4_000, pkt.getU32(), "10 yards at walk speed");
        assertEquals(1, pkt.getU32());
        assertEquals(10f, pkt.getFloat(), 0.01f);
    }

    @Test
    void waypointWhenNodeHasWaittimeShouldPauseThere() {
        Creature c = patrol(List.of(new WaypointNode(5, 0, 0, NO_O, 3_000, 0), node(5, 5, 0)));
        tick(c, 2_000, 50);
        assertEquals(5f, c.x, 0.01f);
        assertEquals(3_000, c.motion.waypointWaitMs(), "waiting at node 0");

        tick(c, 2_500, 50);
        assertEquals(0f, c.y, 0.01f, "still waiting");
        assertNull(c.motion.update(c, 400), "no spline while waiting");
        assertEquals(0f, c.y, 0.01f);

        byte[] next = c.motion.update(c, 200);
        assertNotNull(next, "wait over: spline to the next node");
        assertTrue(c.y > 0f);
    }

    @Test
    void waypointWhenNodeHasOrientationAndWaitShouldFaceIt() {
        Creature c = patrol(List.of(new WaypointNode(2.5f, 0, 0, 1.5f, 1_000, 0), node(0, 0, 0)));
        c.motion.update(c, 50);
        byte[] face = null;
        for (int i = 0; i < 25 && face == null; i++) {
            face = c.motion.update(c, 50);
        }
        assertNotNull(face, "facing on arrival");
        assertEquals(1.5f, c.o, 0.001f);
    }

    @Test
    void waypointWhenOnePointWithoutDelayShouldWaitFiveSeconds() {
        Creature c = patrol(List.of(node(2.5f, 0, 0)));
        tick(c, 1_050, 50);
        assertEquals(MotionMaster.SINGLE_POINT_WAIT_MS, c.motion.waypointWaitMs(), 60);
    }

    @Test
    void waypointWhenNodeHasScriptShouldReportItOnce() {
        Creature c = patrol(List.of(new WaypointNode(2.5f, 0, 0, NO_O, 0, 77), node(0, 0, 0)));
        tick(c, 1_050, 50);
        assertEquals(77, c.motion.takeArrivedScript());
        assertEquals(0, c.motion.takeArrivedScript());
    }

    @Test
    void waypointAfterEvadeShouldReturnToTheResetPointAndContinueToTheSameNode() {
        Creature c = patrol(List.of(node(10, 0, 0), node(10, 10, 0)));
        tick(c, 2_000, 50);
        assertEquals(5f, c.x, 0.01f);
        assertEquals(0, c.motion.waypointIndex());

        Player p = new Player();
        p.guid = 1;
        p.relocate(5, -20, 0, 0);
        c.motion.moveChase(p);
        tick(c, 1_000, 50);
        assertTrue(c.y < -1f, "chased away from the path");

        c.motion.moveHome();
        assertEquals(5f, c.homeX(), 0.01f, "home = point where the walk was interrupted, not the spawn");
        assertEquals(0f, c.homeY(), 0.01f);
        for (int i = 0; i < 200 && !c.motion.homeArrived(c); i++) {
            c.motion.update(c, 50);
        }
        assertTrue(c.motion.homeArrived(c));
        assertEquals(5f, c.x, 0.01f);
        assertEquals(0f, c.y, 0.01f);

        c.startOocMotion();
        assertEquals(MotionMaster.WAYPOINT, c.motion.type());
        assertEquals(0, c.motion.waypointIndex(), "still heading for node 0");
        tick(c, 2_050, 50);
        assertEquals(10f, c.x, 0.01f);
        assertEquals(1, c.motion.waypointIndex());
    }

    @Test
    void waypointWhenRespawnedShouldStartAtTheFirstNode() {
        List<WaypointNode> path = List.of(node(5, 0, 0), node(5, 5, 0));
        Creature c = patrol(path);
        tick(c, 2_050, 50);
        assertEquals(1, c.motion.waypointIndex());
        c.motion.resetWaypointProgress();
        c.startOocMotion();
        assertEquals(0, c.motion.waypointIndex());
        assertFalse(c.motion.hasWaypointReset());
        assertEquals(c.spawnX, c.homeX());
    }

    @Test
    void startOocMotionWhenWaypointTypeWithoutPathShouldStayIdle() {
        Creature c = creature();
        c.movementType = MotionMaster.WAYPOINT;
        c.startOocMotion();
        assertEquals(MotionMaster.IDLE, c.motion.type());
        c.motion.moveWaypoint(null);
        assertEquals(MotionMaster.IDLE, c.motion.type());
        assertNull(c.motion.update(c, 50));
    }

    @Test
    void wanderWhenManyLegsShouldStayWithinSpawnDist() {
        Creature c = creature();
        c.movementType = MotionMaster.RANDOM;
        c.spawnDist = 6f;
        java.util.Random r = new java.util.Random(7);
        c.motion.rng(r::nextDouble);
        c.startOocMotion();
        assertEquals(MotionMaster.RANDOM, c.motion.type());
        for (int i = 0; i < 2_000; i++) {
            c.motion.update(c, 100);
            assertTrue(c.spawnDistance2d(c.x, c.y) <= 6f + 0.01f, "tick " + i);
        }
        assertTrue(c.spawnDistance2d(c.x, c.y) > 0f || c.x != 0f, "it moved");
    }

    @Test
    void storeWhenGuidPathExistsShouldPreferItOverTheEntryPath() {
        WaypointStore store = new WaypointStore();
        List<WaypointNode> byGuid = List.of(node(1, 1, 0));
        List<WaypointNode> byEntry = List.of(node(2, 2, 0));
        store.putGuidPath(100, byGuid);
        store.putEntryPath(5, byEntry);
        assertEquals(byGuid, store.pathFor(100, 5));
        assertEquals(byEntry, store.pathFor(101, 5));
        assertTrue(store.pathFor(101, 6).isEmpty());
        assertEquals(1, store.guidPaths());
        assertEquals(1, store.entryPaths());
        store.putEscortPath(7, byGuid);
        assertEquals(byGuid, store.escortPath(7));
        store.load(null);
        assertTrue(store.pathFor(100, 5).isEmpty());
        assertTrue(store.escortPath(7).isEmpty());
    }

    private static Creature patrol(List<WaypointNode> path) {
        Creature c = creature();
        c.movementType = MotionMaster.WAYPOINT;
        c.waypointPath = path;
        c.startOocMotion();
        assertEquals(MotionMaster.WAYPOINT, c.motion.type());
        return c;
    }

    private static Creature creature() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 0, 0);
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 0;
        return c;
    }

    private static WaypointNode node(float x, float y, float z) {
        return new WaypointNode(x, y, z, NO_O, 0, 0);
    }

    private static void tick(Creature c, int totalMs, int stepMs) {
        for (int t = 0; t < totalMs; t += stepMs) {
            c.motion.update(c, stepMs);
        }
    }

    @Test
    void sharedPathWhenAPointIsLeftOutShouldKeepTheNumbersOfTheOthers() {
        java.util.TreeMap<Integer, WaypointNode> rows = new java.util.TreeMap<>();
        for (int point : new int[] {1, 2, 4}) {
            rows.put(point, new WaypointNode(point * 10, 0, 0, Float.NaN, 500, point));
        }
        List<WaypointNode> path = WaypointStore.numbered(rows);
        assertEquals(4, path.size());
        assertEquals(20, path.get(2).x(), "it stays where it was");
        assertEquals(0, path.get(2).waitMs());
        assertEquals(0, path.get(2).scriptId(), "and does not do the same again");
        assertEquals(40, path.get(3).x());
    }
}
