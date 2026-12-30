package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventCreatureAI;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-043..046: enemies run away at low health or in fear, and come back to the fight. */
class FleeingTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int STEP_MS = 100;

    private World world;
    private WowClientDouble client;
    private Player p;
    private Creature footpad;

    @BeforeEach
    void fight() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Chaser", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
        footpad = world.objectMgr.spawnCreature(6, p.mapId, p.x + 2, p.y, p.z, p.o, world.scripts);
        footpad.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        footpad.setHealth(1_000);
        footpad.eventAi = new EventAi(() -> 0);
        // creature_ai_scripts 224002: flee at 15% health.
        footpad.eventAi.load(List.of(new EventAi.Script(EventAi.EVENT_HP, 0, 100, 0, 15, 0, 0, 0,
                new EventAi.Action(EventAi.ACTION_FLEE, 0, 0, 0), EventAi.Action.none(), EventAi.Action.none())));
        footpad.ai = new EventCreatureAI();
        // The place to run to is random and may lie next to the player; this draw is a long way off.
        footpad.motion.rng(() -> 0.9);
        world.map(p.mapId, p.instanceId).add(footpad);
        world.engage(footpad, p);
        run(1_000);
    }

    /** TP-SL34-043 */
    @Test
    void anEnemyAtLowHealthRunsAwayStopsHittingAndReturnsAfterTenSeconds() {
        assertFalse(fleeing());
        footpad.setHealth(150);
        client.clear();
        run(1_000);
        assertTrue((client.valuesField(footpad.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING) != 0);
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
        assertTrue(client.saw(Opcodes.SMSG_ATTACKSTOP));
        client.clear();
        run(6_000);
        assertTrue(footpad.distance2d(p) > 8, "ran " + footpad.distance2d(p));
        assertFalse(footpadHits(), "does not hit while running");

        client.clear();
        run(4_000);
        assertEquals(0, client.valuesField(footpad.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING);
        assertTrue(client.saw(Opcodes.SMSG_ATTACKSTART));
        assertEquals(p.guid, footpad.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        run(12_000);
        assertTrue(footpadHits(), "back in the fight");
        assertFalse(fleeing(), "only once");
    }

    /** TP-SL34-044 */
    @Test
    void aFearedEnemyRunsUntilTheFearEnds() {
        footpad.control.addFearAura();
        footpad.control.setFleeing(true);
        run(3_000);
        assertEquals(MotionMaster.FLEE, footpad.motion.type());
        assertTrue(footpad.distance2d(p) > 5);
        footpad.control.removeFearAura();
        footpad.control.setFleeing(false);
        run(200);
        assertEquals(MotionMaster.CHASE, footpad.motion.type());
    }

    /** TP-SL34-045 */
    @Test
    void aRootedEnemyStaysWhereItIs() {
        footpad.setHealth(150);
        footpad.control.addRootAura();
        float x = footpad.x;
        float y = footpad.y;
        run(3_000);
        assertTrue(fleeing());
        assertEquals(x, footpad.x);
        assertEquals(y, footpad.y);
        footpad.control.removeRootAura();
        run(3_000);
        assertNotEquals(x, footpad.x);
    }

    /** TP-SL34-046 */
    @Test
    void anEnemyKilledOnTheRunLosesTheFright() {
        footpad.setHealth(150);
        run(1_500);
        assertTrue(fleeing());
        footpad.setHealth(1);
        p.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 40f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 40f);
        world.meleeHit(p, footpad);
        assertFalse(footpad.alive());
        run(200);
        assertFalse(fleeing());
    }

    /** Guards of the abbey may hit the footpad as it runs by; only its own swings count. */
    private boolean footpadHits() {
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_ATTACKERSTATEUPDATE) {
                WowBuffer log = new WowBuffer(client.payloads.get(i));
                log.getU32();
                if (log.getPackedGuid() == footpad.guid) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean fleeing() {
        return (footpad.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING) != 0;
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += STEP_MS) {
            world.advanceMs(STEP_MS);
            world.tick(STEP_MS);
        }
    }
}
