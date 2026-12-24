package org.tbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.dbscript.Formation;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-134..137: spawn groups that walk together, and the scripts that change how a creature moves. */
class PatrolTest extends NpcScriptFixture {
    private static final int WALKER = 60_800;
    private static final int GROUP = 7;
    private static final int PATH = 77;
    private static final int LOOP = 2;
    private static final int THERE_AND_BACK = 4;
    /** Walks off to the east, 60 yards. */
    private static final float FAR = 60f;

    private Creature[] patrol(int shape, int movement, int size, Script... rows) {
        world.objectMgr.creatures.put(WALKER, new CreatureTemplate(WALKER, "Walker", 1, 35, HEALTH, 1, 0,
                "EventAI", "", 0));
        world.objectMgr.eventAiStore.put(WALKER, rows);
        world.objectMgr.waypoints.putSharedPath(PATH, List.of(node(5), node(35), node(FAR)));
        SpawnGroups groups = world.objectMgr.spawnGroups;
        SpawnGroups.Group g = groups.add(GROUP, SpawnGroups.TYPE_CREATURE, 0);
        g.formation = new SpawnGroups.Shape(shape, 3f, PATH, movement);
        Creature[] all = new Creature[size];
        for (int i = 0; i < size; i++) {
            Spawn s = new Spawn(800_000 + i, WALKER, p.mapId, p.x + 5 - i, p.y, p.z, 0, 0, 0, 300, 300);
            all[i] = world.objectMgr.spawnCreature(s, world.scripts);
            all[i].setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
            all[i].setHealth(HEALTH);
            map.add(all[i]);
            groups.addMember(g, s.guid(), WALKER, List.of());
        }
        groups.finish(SpawnGroups.TYPE_CREATURE);
        Formation.assemble(world.objectMgr, map);
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        client.clear();
        return all;
    }

    private WaypointNode node(float east) {
        return new WaypointNode(p.x + east, p.y, p.z, 100f, 0, 0);
    }

    /** Behind and left of the leader while it walks east. */
    @ParameterizedTest
    @CsvSource({"0, 4.2, 1.2, 4.2, -1.2", "1, 3, 0, 6, 0", "2, 0, 3, 0, -3", "3, 2.1, 2.1, 2.1, -2.1", "4, 0, 3, 3, 0",
            "5, 0, -3, -3, 0", "6, -3, 0, 0, 3"})
    void membersKeepTheirPlaceWhileTheLeaderWalks(int shape, float back1, float left1, float back2, float left2) {
        Creature[] all = patrol(shape, LOOP, shape > 3 ? shape == 6 ? 5 : 4 : 3);
        run(14_000);
        assertTrue(all[0].x > p.x + 30, "the leader is under way");
        assertEquals(back1, all[0].x - all[1].x, 0.8);
        assertEquals(left1, all[1].y - all[0].y, 0.8);
        if (shape < 4) {
            assertEquals(back2, all[0].x - all[2].x, 0.8);
            assertEquals(left2, all[2].y - all[0].y, 0.8);
        }
        long moves = packets(Opcodes.SMSG_MONSTER_MOVE).size();
        assertTrue(moves > 10 && moves < 80, "a walk per second and member: " + moves);
    }

    /** MovementType 4 turns round at the end, 2 starts again at the first point. */
    @Test
    void aLinearPatrolComesBackTheSameWay() {
        Creature leader = patrol(1, THERE_AND_BACK, 2)[0];
        run(27_000);
        assertTrue(leader.x < p.x + FAR && leader.x > p.x + 35, "on its way back: " + (leader.x - p.x));
        run(6_000);
        assertTrue(leader.x < p.x + 45);
    }

    /** The next one goes on where the leader fell, and the leader starts again at the first point. */
    @Test
    void aFallenLeaderIsSucceeded() {
        Creature[] all = patrol(1, LOOP, 3);
        run(8_000);
        float fell = all[0].x;
        world.combat.creatureDied(all[0], p, world.nowMs(), null);
        all[0].setHealth(0);
        run(6_000);
        assertTrue(all[1].x > fell + 5, "the second one leads on");
        assertEquals(6, all[1].x - all[2].x, 0.8, "the third keeps its own place");
        world.combat.removeCorpse(all[0]);
        all[0].respawnAtMs = world.nowMs();
        run(3_000);
        assertTrue(all[0].alive());
        assertTrue(all[1].x < fell + 20);
        run(12_000);
        assertEquals(3, all[0].x - all[1].x, 1);
        assertEquals(6, all[0].x - all[2].x, 1);
    }

    /** After a fight a member goes back to where it walked, not to where it was born. */
    @Test
    void aFightEndsInTheFormation() {
        Creature[] all = patrol(1, LOOP, 2);
        run(12_000);
        float east = all[1].x;
        assertTrue(east > p.x + 15);
        assertEquals(east, all[1].homeX(), 3);
        assertEquals(all[0].x, all[0].homeX(), 0.5);
    }

    /** A member that is back far away does not walk through half the zone. */
    @Test
    void aLostMemberIsPutBackBesideTheLeader() {
        Creature[] all = patrol(1, LOOP, 2);
        float oldX = all[1].x;
        all[1].relocate(p.x + 300, p.y, p.z, 0);
        map.reindex(all[1], oldX, p.y);
        run(3_000);
        assertEquals(3, all[0].x - all[1].x, 1);
    }

    /** The children of Stormwind stop following their teacher and join her again. */
    @Test
    void aScriptLetsAMemberStayBehind() {
        Creature[] all = patrol(1, LOOP, 2);
        Creature child = all[1];
        child.eventAi = new EventAi();
        child.eventAi.load(List.of(
                row(EventAi.EVENT_RECEIVE_AI_EVENT, REPEAT, 5, 0, 0, 0, act(EventAi.ACTION_SET_FOLLOW, 0)),
                row(EventAi.EVENT_RECEIVE_AI_EVENT, REPEAT, 6, 0, 0, 0, act(EventAi.ACTION_SET_FOLLOW, 1))));
        run(4_000);
        child.eventAi.onAiEvent(child, 5, all[0], all[0], EventAi.NOOP);
        run(2_000);
        float stays = child.x;
        run(4_000);
        assertEquals(stays, child.x, 0.01);
        child.eventAi.onAiEvent(child, 6, all[0], all[0], EventAi.NOOP);
        run(6_000);
        assertEquals(3, all[0].x - child.x, 1);
    }

    /** Raider Jhash runs along his path. */
    @Test
    void aScriptMakesTheLeaderRun() {
        Creature[] all = patrol(1, LOOP, 2, row(EventAi.EVENT_SPAWNED, 0, 0, 0, 0, 0, act(EventAi.ACTION_SET_WALK, 0)));
        run(6_000);
        assertTrue(all[0].x > p.x + 35, "ran " + (all[0].x - p.x));
        assertEquals(3, all[0].x - all[1].x, 2);
    }

    /** Resonating Crystal: it fights whoever stands next to it but never moves, until the script lets go. */
    @Test
    void anImmobilizedCreatureStaysWhereItIs() {
        Creature crystal = npc(MONSTER, 20,
                row(EventAi.EVENT_SPAWNED, 0, 0, 0, 0, 0, act(EventAi.ACTION_SET_IMMOBILIZED, 1)),
                row(EventAi.EVENT_HP, 0, 50, 0, 0, 0, act(EventAi.ACTION_SET_IMMOBILIZED, 0)));
        world.engage(crystal, p);
        float at = crystal.x;
        run(3_000);
        assertEquals(at, crystal.x, 0.01);
        assertFalse(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE));
        crystal.setHealth(HEALTH / 3);
        run(4_000);
        assertTrue(crystal.distance2d(p) < 6);
    }
}
