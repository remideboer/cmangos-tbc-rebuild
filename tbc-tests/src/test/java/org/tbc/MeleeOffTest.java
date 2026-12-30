package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Action;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.content.CreatureStaticFlags;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-091..093: a creature whose melee is off stays in the fight without hitting. */
class MeleeOffTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int COMBAT_DUMMY = 4952;
    private static final int KOBOLD = 476;
    private static final int NEUTRAL = 7;
    private static final int HOSTILE = 14;
    private static final int HEALTH = 10_000;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Practice", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
    }

    /** TP-SL34-091: the dummy's own row switches its melee off when it spawns. */
    @Test
    void thePracticeDummyNeverHitsBackAndIsFullTenSecondsAfterTheLastHit() {
        world.objectMgr.eventAiStore.put(COMBAT_DUMMY, onEvent(EventAi.EVENT_SPAWNED, 0));
        Creature dummy = creature(COMBAT_DUMMY, NEUTRAL);
        dummy.extraFlags |= Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT;
        int life = p.health();
        client.clear();
        client.attackSwing(world, dummy.guid);
        run(12_000);
        assertTrue(dummy.health() < HEALTH, "the player hits it");
        assertTrue(hits(p.guid) > 0);
        assertEquals(p.guid, dummy.victim, "it still has the player as its target");
        assertEquals(0, hits(dummy.guid));
        assertEquals(0, starts(dummy.guid), "nor does the client show an attack stance");
        assertEquals(life, p.health());

        client.handle(world, Opcodes.CMSG_ATTACKSTOP, new byte[0]);
        run(9_000);
        assertTrue(dummy.health() < HEALTH, "not yet");
        run(1_500);
        assertEquals(HEALTH, dummy.health());
        assertFalse(dummy.inCombat);
    }

    /** TP-SL34-092 */
    @Test
    void aSwitchInTheMiddleOfAFightStopsAndStartsTheHits() {
        world.objectMgr.eventAiStore.put(KOBOLD,
                inCombat(3_000, 0), inCombat(9_000, 1));
        Creature c = creature(KOBOLD, HOSTILE);
        world.engage(c, p);
        run(2_900);
        assertTrue(hits(c.guid) > 0, "it fights");
        assertEquals(1, starts(c.guid));

        client.clear();
        run(1_200);
        assertEquals(1, stops(c.guid), "the client drops the attack stance");
        client.clear();
        run(4_400);
        assertEquals(0, hits(c.guid));
        assertTrue(c.inCombat);

        run(5_000);
        assertEquals(1, starts(c.guid));
        assertTrue(hits(c.guid) > 0, "and it hits again");
    }

    /** TP-SL34-093 */
    @Test
    void aCreatureWithTheNoMeleeFlagNeverHits() {
        world.objectMgr.models.staticFlags.put(KOBOLD, CreatureStaticFlags.NO_MELEE);
        Creature c = creature(KOBOLD, HOSTILE);
        world.engage(c, p);
        run(5_000);
        assertTrue(c.inCombat);
        assertEquals(0, hits(c.guid));
        assertEquals(0, starts(c.guid));
    }

    private static Script onEvent(int event, int state) {
        return new Script(event, 0, 100, 0, 0, 0, 0, 0, melee(state), Action.none(), Action.none());
    }

    private static Script inCombat(int afterMs, int state) {
        return new Script(EventAi.EVENT_TIMER_IN_COMBAT, 0, 100, 0, afterMs, afterMs, 0, 0,
                melee(state), Action.none(), Action.none());
    }

    private static Action melee(int state) {
        return new Action(EventAi.ACTION_AUTO_ATTACK, state, 0, 0);
    }

    private Creature creature(int entry, int faction) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Target", 1, faction, HEALTH, 1, 0,
                "EventAI", "", 0));
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + 2, p.y, p.z, (float) Math.PI, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        c.setHealth(HEALTH);
        world.map(p.mapId, p.instanceId).add(c);
        client.heartbeat(world, p.x, p.y, p.z, 0f);
        return c;
    }

    private long hits(long attacker) {
        return count(Opcodes.SMSG_ATTACKERSTATEUPDATE, attacker);
    }

    private long starts(long attacker) {
        return count(Opcodes.SMSG_ATTACKSTART, attacker);
    }

    private long stops(long attacker) {
        return count(Opcodes.SMSG_ATTACKSTOP, attacker);
    }

    /** SMSG_ATTACKSTART has a raw GUID; the hit log (after its flags) and the stop have a packed one. */
    private long count(int opcode, long attacker) {
        int n = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) != opcode) {
                continue;
            }
            WowBuffer b = new WowBuffer(client.payloads.get(i));
            if (opcode == Opcodes.SMSG_ATTACKERSTATEUPDATE) {
                b.getU32();
            }
            long who = opcode == Opcodes.SMSG_ATTACKSTART ? b.getU64() : b.getPackedGuid();
            n += who == attacker ? 1 : 0;
        }
        return n;
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
            client.session().tick(world, 100);
        }
    }
}
