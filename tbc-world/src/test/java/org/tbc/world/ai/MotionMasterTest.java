package org.tbc.world.ai;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.CreatureGrounding;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.Terrain;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.vmap.VMapManager;
import org.tbc.world.session.TaxiHandler;
import org.tbc.world.session.WorldSession;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MotionMasterTest {
    @Test
    void chaseWhenOutOfMeleeShouldAdvanceTowardVictim() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        c.motion.update(c, 1000);
        assertEquals(20f - UpdateBuilder.RUN, c.x, 0.01f);
        assertTrue(c.distance2d(p) > WorldSession.MELEE_RANGE);
    }

    /** TP-SL10-028: a creature that stopped a hair outside its reach stood there for good. */
    @Test
    void chaseWhenArrivedShouldAlwaysEndWithinMeleeReach() {
        for (int i = 0; i < 60; i++) {
            Player p = new Player();
            p.guid = 1;
            p.setHealth(100);
            p.relocate(-20.84706f - i * 101.3f, -797.28284f + i * 57.7f, 20f, 0);
            Creature c = new Creature();
            c.guid = 2;
            c.setFloat(UpdateFields.UNIT_FIELD_COMBATREACH, 3f + i * 0.01f);
            c.relocate(p.x + 15 * (float) Math.cos(i * 0.37), p.y + 15 * (float) Math.sin(i * 0.37), 20f, 0);
            c.motion.moveChase(p);
            for (int t = 0; t < 4_000; t += 50) {
                c.motion.update(c, 50);
            }
            assertTrue(MeleeReach.canReachWithMeleeAttack(c, p), "round " + i + " stands at " + c.distance2d(p));
        }
    }

    @Test
    void chaseWhenLaunchingShouldEmitNormalRunNotFacingTarget() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        byte[] spline = c.motion.update(c, 50);
        assertNotNull(spline);
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        assertEquals(TaxiHandler.MONSTER_MOVE_NORMAL, pkt.getU8());
        pkt.getU32();
        pkt.getU32();
        assertEquals(1, pkt.getU32());
    }

    @Test
    void monsterMoveWhenPathBendsShouldPackTheMiddlePoint() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 0, 0);
        byte[] spline = MotionMaster.monsterMove(c,
                List.of(new Waypoint(10, 0, 0), new Waypoint(10, 10, 0)),
                UpdateBuilder.RUN, 0, 7);
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        assertEquals(0f, pkt.getFloat(), 1e-4f);
        assertEquals(0f, pkt.getFloat(), 1e-4f);
        assertEquals(0f, pkt.getFloat(), 1e-4f);
        assertEquals(7, pkt.getU32());
        assertEquals(TaxiHandler.MONSTER_MOVE_NORMAL, pkt.getU8());
        pkt.getU32();
        pkt.getU32();
        assertEquals(2, pkt.getU32());
        assertEquals(10f, pkt.getFloat(), 1e-4f);
        assertEquals(10f, pkt.getFloat(), 1e-4f);
        assertEquals(0f, pkt.getFloat(), 1e-4f);
        float midX = 5f;
        float midY = 5f;
        int packed = MotionMaster.packXyz(midX - 10f, midY - 0f, 0f);
        assertEquals(packed, pkt.getU32());
    }

    @Test
    void chaseWhenVictimSidestepsShouldSendNewSpline() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        assertNotNull(c.motion.update(c, 50));
        p.relocate(2, 0, 0, 0);
        assertNotNull(c.motion.update(c, MotionMaster.CHASE_REACTION_MS));
    }

    @Test
    void chaseWhenVictimMovesBeforeReactionMsShouldKeepCurrentSpline() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        assertNotNull(c.motion.update(c, 50));
        p.relocate(1, 0, 0, 0);
        assertEquals(null, c.motion.update(c, 50));
    }

    @Test
    void chaseWhenVictimNudgesShouldKeepTheSpline() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        assertNotNull(c.motion.update(c, 50));
        p.relocate(0.1f, 0, 0, 0);
        assertNull(c.motion.update(c, MotionMaster.CHASE_REACTION_MS));
    }

    @Test
    void chaseWhenRepathShouldUseNewSplineId() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        byte[] first = c.motion.update(c, 50);
        p.relocate(2, 0, 0, 0);
        byte[] second = c.motion.update(c, MotionMaster.CHASE_REACTION_MS);
        assertNotNull(first);
        assertNotNull(second);
        assertNotEquals(splineId(first), splineId(second));
    }

    @Test
    void chaseWhenTargetDriftsAnInchShouldKeepTheSpline() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        assertNotNull(c.motion.update(c, 50));
        p.relocate(0.05f, 0, 0, 0);
        assertNull(c.motion.update(c, MotionMaster.CHASE_REACTION_MS));
    }

    @Test
    void chaseWhenInMeleeVictimCirclesShouldFaceWithAngleNotTargetGuid() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(2, 0, 0, 0);
        c.motion.moveChase(p);
        assertNotNull(c.motion.update(c, 50));
        assertTrue(c.distance2d(p) <= MeleeReach.meleeRange(c, p) + 0.05f);
        p.relocate(0, 2, 0, 0);
        assertTrue(c.distance2d(p) <= MeleeReach.meleeRange(c, p) + 0.05f);
        byte[] face = c.motion.update(c, MotionMaster.CHASE_REACTION_MS);
        assertNotNull(face);
        WowBuffer pkt = new WowBuffer(face);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        assertEquals(TaxiHandler.MONSTER_MOVE_FACING_ANGLE, pkt.getU8());
        float expected = (float) Math.atan2(2, 0);
        assertEquals(expected, pkt.getFloat(), 0.05f);
        assertEquals(expected, c.o, 0.05f);
    }

    /**
     * Chase run arrives with MonsterMoveStop (CMaNGOS HandleFinalizedMovement StopMoving)
     * before in-melee FacingAngle — otherwise the client keeps the run spline live.
     */
    @Test
    void chaseWhenArrivingInMeleeShouldMonsterMoveStopToDropFacingTarget() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        assertNotNull(c.motion.update(c, 50));
        byte[] arrive = null;
        for (int i = 0; i < 40 && arrive == null; i++) {
            byte[] pkt = c.motion.update(c, MotionMaster.CHASE_REACTION_MS);
            if (pkt != null && moveType(pkt) == TaxiHandler.MONSTER_MOVE_STOP) {
                arrive = pkt;
            }
        }
        assertNotNull(arrive, "melee arrive must MonsterMoveStop to finalize the chase run");
        assertTrue(c.distance2d(p) <= MeleeReach.meleeRange(c, p) + 0.05f);
    }

    /**
     * Death StopMoving while a chase run is live: after stop, circling must not rotate.
     * (FACING_TARGET chase used to keep the corpse tracking the looter on 8606.)
     */
    @Test
    void chaseWhenStoppedMidRunShouldNotRotateWhenVictimCircles() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        assertNotNull(c.motion.update(c, 50));
        byte[] stop = c.motion.stop(c);
        assertNotNull(stop);
        assertEquals(TaxiHandler.MONSTER_MOVE_STOP, moveType(stop));
        float o = c.o;
        p.relocate(0, 5, 0, 0);
        assertEquals(null, c.motion.update(c, MotionMaster.CHASE_REACTION_MS));
        p.relocate(5, 5, 0, 0);
        assertEquals(null, c.motion.update(c, MotionMaster.CHASE_REACTION_MS));
        p.relocate(5, 0, 0, 0);
        assertEquals(null, c.motion.update(c, MotionMaster.CHASE_REACTION_MS));
        assertEquals(o, c.o, 0.001f);
        assertEquals(MotionMaster.IDLE, c.motion.type());
    }

    private static int moveType(byte[] payload) {
        WowBuffer pkt = new WowBuffer(payload);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        return pkt.getU8();
    }

    /**
     * A corpse left in CHASE must not rotate toward the looter. Health 0 alone is not enough:
     * motion tests chase with unset health. A real corpse has {@code corpseExpireAtMs} set.
     */
    @Test
    void updateWhenCorpseStillChasingShouldNotRotate() {
        Creature c = new Creature();
        c.guid = 2;
        c.setHealth(100);
        c.relocate(5, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        c.setHealth(0);
        c.corpseExpireAtMs = 60_000;
        float o = c.o;
        p.relocate(0, 5, 0, 0);
        assertNull(c.motion.update(c, 200));
        assertEquals(o, c.o, 0.001f);
        assertEquals(MotionMaster.IDLE, c.motion.type());
    }

    @Test
    void stopWhenCalledShouldIdleSoUpdateDoesNotFace() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(5, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        c.motion.stop(c);
        float o = c.o;
        p.relocate(0, 5, 0, 0);
        assertEquals(null, c.motion.update(c, 50));
        assertEquals(o, c.o, 0.001f);
        assertEquals(MotionMaster.IDLE, c.motion.type());
    }

    @Test
    void stopWhenCalledShouldEmitMonsterMoveStopAndIdle() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(5, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        c.motion.moveChase(p);
        byte[] stop = c.motion.stop(c);
        assertNotNull(stop);
        WowBuffer pkt = new WowBuffer(stop);
        pkt.getPackedGuid();
        assertEquals(5f, pkt.getFloat(), 0.001f);
        assertEquals(0f, pkt.getFloat(), 0.001f);
        assertEquals(0f, pkt.getFloat(), 0.001f);
        pkt.getU32();
        assertEquals(TaxiHandler.MONSTER_MOVE_STOP, pkt.getU8());
        assertEquals(MotionMaster.IDLE, c.motion.type());
    }

    /**
     * CMaNGOS InterruptMoving → UpdateSplinePosition before Stop:
     * if the server lagged behind the walk packet the client is still interpolating,
     * stop must relocate to ComputePosition (not the stale server xyz) or the client jumps.
     */
    @Test
    void stopWhenServerLaggedBehindWalkSplineShouldSyncToClientPosition() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 0, 0);
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 0;
        int[] n = {0};
        c.motion.rng(() -> n[0]++ == 0 ? 0.0 : 1.0);
        c.motion.moveRandom(10f);
        assertNotNull(c.motion.update(c, 1000));
        assertEquals(UpdateBuilder.WALK, c.x, 0.05f);
        c.relocate(0.5f, 0f, 0f, 0f);
        byte[] stop = c.motion.stop(c);
        assertEquals(UpdateBuilder.WALK, c.x, 0.05f);
        assertEquals(0f, c.y, 0.05f);
        WowBuffer pkt = new WowBuffer(stop);
        pkt.getPackedGuid();
        assertEquals(UpdateBuilder.WALK, pkt.getFloat(), 0.05f);
        assertEquals(0f, pkt.getFloat(), 0.05f);
    }

    @Test
    void chaseWhenArrivingShouldStopAtMeleeAndFaceVictim() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        c.motion.update(c, 3000);
        assertEquals(MeleeReach.meleeRange(c) / 2, c.distance2d(p), 0.05f);
        assertEquals((float) Math.PI, c.o, 0.05f);
    }

    /** TP-SL34-792 (D-53): the player counts height, so the chaser has to come near enough to be hit back. */
    @Test
    void aChaserOnASlopeStopsWhereThePlayerCanHitItBack() {
        for (float distance : new float[] {-1f, 4.25f}) {
            for (float steep : new float[] {0f, 0.5f, -0.5f, 1f}) {
                Creature c = chaserOnSlope(steep, distance);
                assertTrue(c.distance3d(c.motion.target()) <= MeleeReach.ATTACK_DISTANCE, distance + " yards at " + steep);
                assertEquals(null, c.motion.update(c, 1000, slope(steep)), "it stands");
            }
        }
    }

    /** TP-SL34-792: ChaseMovementGenerator::RequiresNewPosition, 0.75 of its reach. */
    @Test
    void aFighterOnlyFollowsAVictimThatIsWellAway() {
        Creature c = chaserOnSlope(0f, -1f);
        Unit p = c.motion.target();
        float x = c.x;
        p.relocate(-1f, 0, 0, 0);
        c.motion.update(c, 1000, slope(0f));
        assertEquals(x, c.x);
        p.relocate(-2f, 0, 0, 0);
        c.motion.update(c, 3000, slope(0f));
        assertEquals(p.x + 2.5f, c.x, 0.05f);
    }

    /** TP-SL34-792: a jump of its master does not make a pet run. */
    @Test
    void aFollowerDoesNotMindTheHeightOfAJump() {
        Creature c = chaserOnSlope(0f, 4.25f);
        Unit p = c.motion.target();
        Player master = new Player();
        master.guid = 3;
        master.relocate(p.x, p.y, p.z, 0);
        c.motion.moveChase(master, 4.25f);
        c.motion.update(c, 1000, slope(0f));
        float x = c.x;
        master.relocate(p.x, p.y, p.z + 1.6f, 0);
        c.motion.update(c, 1000, slope(0f));
        assertEquals(x, c.x);
    }

    private static SurfaceQuery slope(float steep) {
        return SurfaceQuery.of((map, x, y) -> new float[] {x * steep});
    }

    private static Creature chaserOnSlope(float steep, float distance) {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 20 * steep, 0);
        Creature victim = new Creature();
        victim.guid = 1;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        victim.setHealth(100);
        victim.relocate(0, 0, 0, 0);
        c.motion.moveChase(victim, distance);
        for (int i = 0; i < 50; i++) {
            c.motion.update(c, 100, slope(steep));
        }
        return c;
    }

    @Test
    void chaseWhenVictimLeavesMeleeShouldResumeRunTowardVictim() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(5, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.moveChase(p);
        c.motion.update(c, 50);
        assertTrue(c.distance2d(p) <= MeleeReach.meleeRange(c, p) + 0.05f);
        p.relocate(20, 0, 0, 0);
        byte[] spline = c.motion.update(c, MotionMaster.CHASE_REACTION_MS);
        assertNotNull(spline);
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        assertEquals(TaxiHandler.MONSTER_MOVE_NORMAL, pkt.getU8());
        assertTrue(c.x > 5f);
    }

    @Test
    void wanderWhenSpawnDistShouldMoveWithinRadius() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 0, 0);
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 0;
        int[] n = {0};
        c.motion.rng(() -> n[0]++ == 0 ? 0.0 : 1.0);
        c.motion.moveRandom(10f);
        byte[] spline = c.motion.update(c, 1000);
        assertNotNull(spline);
        assertEquals(UpdateBuilder.WALK, c.x, 0.01f);
        assertEquals(0f, c.y, 0.01f);
        assertTrue(c.spawnDistance2d(c.x, c.y) <= 10f + 0.01f);
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        pkt.getU8();
        pkt.getU32();
        pkt.getU32();
        assertEquals(1, pkt.getU32());
        byte[] again = c.motion.update(c, 50);
        assertEquals(null, again);
        assertTrue(c.x > UpdateBuilder.WALK);
    }

    @Test
    void wanderWhenAdtFarBelowSpawnShouldKeepSpawnZ() {
        Creature c = new Creature();
        c.guid = 2;
        c.mapId = 0;
        c.relocate(0, 0, 12, 0);
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 12;
        int[] n = {0};
        c.motion.rng(() -> n[0]++ == 0 ? 0.0 : 1.0);
        c.motion.moveRandom(10f);
        byte[] spline = c.motion.update(c, 1000, (map, x, y, hint) -> 40f);
        assertNotNull(spline);
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        pkt.getU8();
        pkt.getU32();
        pkt.getU32();
        pkt.getU32();
        pkt.getFloat();
        pkt.getFloat();
        assertEquals(12f, pkt.getFloat(), 0.01f);
    }

    @Test
    void wanderWhenAdtNearSpawnShouldUseTerrainZ() {
        Creature c = new Creature();
        c.guid = 3;
        c.mapId = 0;
        c.relocate(0, 0, 12, 0);
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 12;
        int[] n = {0};
        c.motion.rng(() -> n[0]++ == 0 ? 0.0 : 1.0);
        c.motion.moveRandom(10f);
        byte[] spline = c.motion.update(c, 1000, (map, x, y, hint) -> 12.2f);
        assertNotNull(spline);
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        pkt.getU8();
        pkt.getU32();
        pkt.getU32();
        pkt.getU32();
        pkt.getFloat();
        pkt.getFloat();
        assertEquals(12.2f, pkt.getFloat(), 0.01f);
    }

    @Test
    void startOocMotionWhenRandomTypeShouldResumeAfterChase() {
        Creature c = new Creature();
        c.movementType = 1;
        c.spawnDist = 8f;
        c.startOocMotion();
        assertEquals(MotionMaster.RANDOM, c.motion.type());
        Player p = new Player();
        p.guid = 1;
        c.motion.moveChase(p);
        assertEquals(MotionMaster.CHASE, c.motion.type());
        c.startOocMotion();
        assertEquals(MotionMaster.RANDOM, c.motion.type());
    }

    @Test
    void homeWhenAwayShouldEmitSplineAndAdvanceTowardSpawn() {
        Creature c = new Creature();
        c.guid = 2;
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 0;
        c.relocate(20, 0, 0, 0);
        c.motion.moveHome();
        byte[] spline = c.motion.update(c, 50);
        assertNotNull(spline);
        assertEquals(MotionMaster.HOME, c.motion.type());
        c.motion.update(c, 1000);
        assertTrue(c.x < 20f);
    }

    @Test
    void chaseWhenWallBetweenShouldNotTunnelThroughWall() {
        Creature c = new Creature();
        c.guid = 2;
        c.mapId = 0;
        c.relocate(0, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(20, 0, 0, 0);
        c.motion.pathFinder(PathFinder.requiring(GridNavQuery.wallAtX(5, -2, 2, -20, 20)));
        c.motion.moveChase(p);
        for (int i = 0; i < 40; i++) {
            c.motion.update(c, 200);
            assertFalse(Math.round(c.x) == 5 && Math.abs(c.y) <= 2, "tunneled through wall");
        }
        assertTrue(c.x > 0.5f || Math.abs(c.y) > 0.5f);
    }

    /** The way to the next spot starts where the creature stands, not at its home behind the wall. */
    @Test
    void wanderFromElsewhereShouldNotStartAtHome() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(8, 0, 0, 0);
        int[] n = {0};
        c.motion.rng(() -> n[0]++ == 0 ? 0.0 : 1.0);
        c.motion.pathFinder(PathFinder.requiring(GridNavQuery.wallAtX(5, -2, 2, -20, 20)));
        c.motion.moveRandom(10f);
        assertNotNull(c.motion.update(c, 200));
        for (int i = 0; i < 9; i++) {
            c.motion.update(c, 200);
            assertTrue(c.x >= 8f, "it turned back to " + c.x);
            assertEquals(0f, c.y, 0.01f);
        }
        assertEquals(10f, c.x, 0.1f);
    }

    /** A cave with a roof at four yards and ground on top of it, and a victim three yards higher up beyond it. */
    @Test
    void chaseOfAVictimHigherUpShouldPassUnderALowRoof() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(20, 0, 3, 0);
        c.motion.pathFinder(PathFinder.requiring(new NavQuery() {
            @Override
            public boolean available(int mapId) {
                return true;
            }

            @Override
            public List<Waypoint> findPath(int mapId, float sx, float sy, float sz,
                    float dx, float dy, float dz, boolean straightLine) {
                Waypoint victim = new Waypoint(dx, dy, dz);
                return sx < 13 ? List.of(new Waypoint(13, 0, 0), new Waypoint(14, 0, 3), victim) : List.of(victim);
            }

            @Override
            public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius,
                    double angle01, double dist01) {
                return List.of();
            }
        }));
        c.motion.lineOfSight(LineOfSight.probe((map, x1, y1, z1, x2, y2, z2, ignoreM2) ->
                Math.min(x1, x2) > 12 || Math.max(z1, z2) < 4, null));
        c.motion.moveChase(p);
        SurfaceQuery cave = SurfaceQuery.of((map, x, y) -> x < 13 ? new float[]{0f, 4.5f} : new float[]{3f});
        for (int i = 0; i < 40; i++) {
            c.motion.update(c, 200, cave);
        }
        assertTrue(c.distance2d(p) < 6f, "it stopped at " + c.x);
    }

    @Test
    void chaseWhenCloserThanTwelveYardsShouldFollowDetour() {
        Creature c = new Creature();
        c.guid = 2;
        c.mapId = 0;
        c.relocate(0, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(8, 0, 0, 0);
        c.motion.pathFinder(PathFinder.requiring(new NavQuery() {
            @Override
            public boolean available(int mapId) {
                return true;
            }

            @Override
            public List<Waypoint> findPath(int mapId, float sx, float sy, float sz,
                    float dx, float dy, float dz, boolean straightLine) {
                if (straightLine) {
                    return List.of(new Waypoint(dx, dy, dz));
                }
                return List.of(new Waypoint(sx, sy + 4f, sz), new Waypoint(dx, dy, dz));
            }

            @Override
            public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius,
                    double angle01, double dist01) {
                return List.of();
            }
        }));
        c.motion.moveChase(p);
        c.motion.update(c, 200);
        assertTrue(c.y > 1f, "close chase must step along the detour");
        assertTrue(Math.abs(c.x) < 0.2f, "close chase must not take the straight chord");
    }

    /** Out of sight a caster keeps walking; once it sees its victim it stops within its distance. */
    @Test
    void casterWithoutSightShouldWalkOnUntilItSees() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(20, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.lineOfSight(LineOfSight.probe((map, x1, y1, z1, x2, y2, z2, ignoreM2) -> Math.min(x1, x2) > 1 || Math.max(x1, x2) < 12, null));
        c.motion.keepDistance(25);
        c.motion.moveChase(p);
        assertFalse(c.motion.shootsFrom(c, p));
        for (int i = 0; i < 100; i++) {
            c.motion.update(c, 100);
        }
        assertEquals(11.5, c.x, 0.8);
        assertTrue(c.motion.shootsFrom(c, p));
    }

    /** A wall behind the caster: it stays where it is and goes on with the fight. */
    @Test
    void stepBackWithoutRoomShouldFightOn() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(1, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(0, 0, 0, 0);
        c.motion.stepBack(9);
        assertFalse(c.motion.steppingBack(), "not in a fight");
        c.motion.moveChase(p);
        c.motion.pathFinder(PathFinder.requiring(new GridNavQuery(-2, 2, -2, 2, (x, y) -> true)));
        c.motion.stepBack(9);
        assertTrue(c.motion.steppingBack());
        c.motion.update(c, 100);
        assertFalse(c.motion.steppingBack());
        assertEquals(MotionMaster.CHASE, c.motion.type());
        assertFalse(c.chaseUnreachable);
        assertEquals(1, c.x, 0.01);
    }

    @Test
    void chaseWhenNopathShouldStandUnreachable() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(50, 0, 0, 0);
        NavQuery island = new GridNavQuery(-2, 2, -2, 2, (x, y) -> true);
        c.motion.pathFinder(PathFinder.requiring(island));
        c.motion.moveChase(p);
        c.motion.update(c, 50);
        assertTrue(c.chaseUnreachable);
        assertEquals(MotionMaster.CHASE, c.motion.type());
    }

    @Test
    void flyerWhenSurfaceBelowShouldKeepHintZ() {
        Creature c = new Creature();
        c.guid = 2;
        c.inhabitType = CreatureGrounding.INHABIT_AIR;
        c.relocate(0, 0, 80, 0);
        Player p = new Player();
        p.guid = 1;
        p.relocate(20, 0, 80, 0);
        SurfaceQuery sq = SurfaceQuery.of((map, x, y) -> new float[]{0f});
        c.motion.moveChase(p);
        c.motion.update(c, 200, sq);
        assertEquals(80f, c.z, 1.0f);
        assertEquals(MotionMaster.CHASE, c.motion.type());
    }

    @Test
    void wanderWhenHoleShouldNotEmitSpline() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 12, 0);
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 12;
        c.motion.rng(() -> 0.0);
        c.motion.moveRandom(10f);
        SurfaceQuery hole = SurfaceQuery.of((map, x, y) -> new float[0]);
        assertEquals(null, c.motion.update(c, 1000, hole));
        assertEquals(12f, c.z, 1e-3f);
    }

    @Test
    void chaseWhenBodyUnderFloorWallShouldStop() {
        Creature c = new Creature();
        c.guid = 2;
        c.mapId = 0;
        c.relocate(0, 0, 9, 0);
        Player p = new Player();
        p.guid = 1;
        p.mapId = 0;
        p.relocate(8, 0, 10, 0);
        c.motion.pathFinder(PathFinder.straightLine());
        // Collision height is added before the ray. Under the tread (z 9 → about 11) the wall is missed.
        c.motion.lineOfSight(LineOfSight.probe(
                (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> z1 < 11.5f || z2 < 11.5f,
                (map, x, y, z, dist) -> 10f));
        SurfaceQuery floor = SurfaceQuery.of((map, x, y) -> new float[] {10f});
        c.motion.moveChase(p);
        c.motion.update(c, 200, floor);
        assertTrue(c.chaseUnreachable);
        assertEquals(MotionMaster.CHASE, c.motion.type());
        assertEquals(0f, c.x, 1e-3f);
    }

    /** No vmaps tree means the step is open. A missing tile is not a wall. */
    @Test
    void chaseWhenVmapFileMissingShouldStayOpen() {
        Creature c = new Creature();
        c.guid = 2;
        c.mapId = 0;
        c.relocate(0, 0, 0, 0);
        Player p = new Player();
        p.guid = 1;
        p.mapId = 0;
        p.relocate(8, 0, 10, 0);
        c.motion.bindNavigation(PathFinder.straightLine(), new LineOfSight(VMapManager.fromDataDir(null)));
        SurfaceQuery floor = SurfaceQuery.of((map, x, y) -> new float[] {10f});
        c.motion.moveChase(p);
        c.motion.update(c, 200, floor);
        assertFalse(c.chaseUnreachable);
        assertTrue(c.x > 0f);
    }

    @Test
    void chaseWhenShortcutCrossesWallShouldStayUnreachable() {
        Creature c = new Creature();
        c.guid = 2;
        c.mapId = 0;
        c.relocate(0, 0, 10, 0);
        Player p = new Player();
        p.guid = 1;
        p.mapId = 0;
        p.relocate(8, 0, 10, 0);
        c.motion.pathFinder(PathFinder.straightLine());
        c.motion.lineOfSight(LineOfSight.probe(
                (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> ignoreM2,
                (map, x, y, z, dist) -> Terrain.INVALID));
        c.motion.moveChase(p);
        c.motion.update(c, 200);
        assertTrue(c.chaseUnreachable);
        assertEquals(MotionMaster.CHASE, c.motion.type());
        assertEquals(0f, c.x, 1e-3f);
    }

    /** D-31: the ray strikes a root that the mesh walks over; the chase goes on. A building stops it. */
    @Test
    void chaseOnTheMeshShouldPassADoodadButNoBuilding() {
        assertTrue(chasedOnTheMesh((map, x1, y1, z1, x2, y2, z2, ignoreM2) -> ignoreM2) > 1f);
        assertEquals(0f, chasedOnTheMesh((map, x1, y1, z1, x2, y2, z2, ignoreM2) -> false), 1e-3f);
    }

    private static float chasedOnTheMesh(LineOfSight.Ray ray) {
        Creature c = new Creature();
        c.guid = 2;
        Player p = new Player();
        p.guid = 1;
        p.relocate(8, 0, 0, 0);
        c.motion.pathFinder(PathFinder.requiring(new GridNavQuery(-2, 10, -2, 2, (x, y) -> true)));
        c.motion.lineOfSight(LineOfSight.probe(ray, null));
        c.motion.moveChase(p);
        c.motion.update(c, 400);
        return c.x;
    }

    /** The point at arm's length lies in a tree: the mesh ends before it, but the victim itself can be reached. */
    @Test
    void chaseWhenMeleePointIsInsideATreeShouldWalkToTheVictim() {
        Creature c = chaser();
        Player p = victimAt(20);
        c.motion.pathFinder(PathFinder.requiring(meshEndingAt(dx -> dx > 19.9f ? dx : 13f)));
        c.motion.moveChase(p);
        walk(c, 5000);
        assertTrue(c.distance2d(p) <= 5f, "it stands " + c.distance2d(p) + " yards away");
        assertFalse(c.chaseUnreachable);
    }

    /** The victim stands off the mesh: the creature walks as far as it can, and comes once there is a way. */
    @Test
    void chaseWhenVictimIsOffTheMeshShouldBeUnreachableUntilThereIsAWay() {
        Creature c = chaser();
        Player p = victimAt(20);
        float[] end = {10f};
        c.motion.pathFinder(PathFinder.requiring(meshEndingAt(dx -> Math.min(dx, end[0]))));
        c.motion.moveChase(p);
        walk(c, 4000);
        assertEquals(10f, c.x, 0.1f);
        assertTrue(c.chaseUnreachable);
        end[0] = 100f;
        walk(c, 4000);
        assertTrue(c.distance2d(p) <= 5f, "it stands " + c.distance2d(p) + " yards away");
        assertFalse(c.chaseUnreachable);
    }

    /** Only the point at arm's length has a route: it goes there. */
    @Test
    void chaseWhenOnlyTheShortRouteExistsShouldTakeIt() {
        Creature c = chaser();
        Player p = victimAt(20);
        c.motion.pathFinder(PathFinder.requiring(meshEndingAt(dx -> dx > 19.9f ? Float.NaN : 13f)));
        c.motion.moveChase(p);
        walk(c, 4000);
        assertEquals(13f, c.x, 0.1f);
        assertTrue(c.chaseUnreachable);
    }

    /** The victim comes to a creature that found no way: from then on it can be reached. */
    @Test
    void chaseWhenVictimComesToAStuckCreatureShouldBeReachable() {
        Creature c = chaser();
        Player p = victimAt(20);
        c.motion.pathFinder(PathFinder.requiring(meshEndingAt(dx -> Math.min(dx, 10f))));
        c.motion.moveChase(p);
        walk(c, 4000);
        assertTrue(c.chaseUnreachable);
        p.relocate(12, 0, 0, 0);
        walk(c, 100);
        assertFalse(c.chaseUnreachable);
    }

    /** No route at all is no reason to give up the chase: it looks again, without a packet for every look. */
    @Test
    void chaseWhenARouteOpensShouldGoOn() {
        Creature c = chaser();
        Player p = victimAt(20);
        float[] end = {Float.NaN};
        c.motion.pathFinder(PathFinder.requiring(meshEndingAt(dx -> end[0])));
        c.motion.moveChase(p);
        for (int t = 0; t < 2000; t += 100) {
            assertNull(c.motion.update(c, 100), "it never moved, so there is nothing to stop");
        }
        assertTrue(c.chaseUnreachable);
        assertEquals(MotionMaster.CHASE, c.motion.type());
        end[0] = 20f;
        walk(c, 4000);
        assertTrue(c.distance2d(p) <= 5f, "it stands " + c.distance2d(p) + " yards away");
        assertFalse(c.chaseUnreachable);
    }

    /** A door that shuts stops the run once; when it opens the creature runs on. */
    @Test
    void chaseWhenADoorOpensAgainShouldRunOn() {
        Creature c = chaser();
        Player p = victimAt(20);
        boolean[] shut = {false};
        c.motion.pathFinder(PathFinder.straightLine());
        c.motion.lineOfSight(LineOfSight.probe(
                (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> !shut[0] || x2 < 5f,
                (map, x, y, z, dist) -> Terrain.INVALID));
        c.motion.moveChase(p);
        walk(c, 300);
        shut[0] = true;
        int stops = 0;
        for (int t = 0; t < 3000; t += 100) {
            byte[] sent = c.motion.update(c, 100);
            stops += sent != null && moveType(sent) == TaxiHandler.MONSTER_MOVE_STOP ? 1 : 0;
        }
        assertEquals(1, stops);
        assertTrue(c.x > 3f && c.x < 5f, "it stands at " + c.x);
        assertTrue(c.chaseUnreachable);
        shut[0] = false;
        walk(c, 4000);
        assertTrue(c.distance2d(p) <= 5f, "it stands " + c.distance2d(p) + " yards away");
        assertFalse(c.chaseUnreachable);
    }

    private static Creature chaser() {
        Creature c = new Creature();
        c.guid = 2;
        c.relocate(0, 0, 0, 0);
        return c;
    }

    private static Player victimAt(float x) {
        Player p = new Player();
        p.guid = 1;
        p.relocate(x, 0, 0, 0);
        return p;
    }

    private static void walk(Creature c, int ms) {
        for (int t = 0; t < ms; t += 100) {
            c.motion.update(c, 100);
        }
    }

    /** A mesh along the x axis; {@code end} says where the route to a point ends, NaN for no route. */
    private static NavQuery meshEndingAt(java.util.function.UnaryOperator<Float> end) {
        return new NavQuery() {
            @Override
            public boolean available(int mapId) {
                return true;
            }

            @Override
            public List<Waypoint> findPath(int mapId, float sx, float sy, float sz,
                    float dx, float dy, float dz, boolean straightLine) {
                float x = end.apply(dx);
                return Float.isNaN(x) ? List.of() : List.of(new Waypoint(x, dy, dz));
            }

            @Override
            public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius,
                    double angle01, double dist01) {
                return List.of();
            }
        };
    }

    private static int splineId(byte[] spline) {
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        return pkt.getU32();
    }
}
