package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Action;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Account;
import org.tbc.world.world.EvadeService;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-099..101: EventAI action 50 makes an NPC passive, defensive or aggressive. */
class ReactStateTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int EGG = 5781;
    private static final int HEALTH = 10_000;
    private static final int PASSIVE = 0;
    private static final int DEFENSIVE = 1;
    private static final int AGGRESSIVE = 2;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Eggs", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
    }

    /** TP-SL34-099: an egg is hostile, but attacks nobody and lets itself be hit. */
    @Test
    void aPassiveNpcNeitherAttacksNorAnswers() {
        Creature egg = creature(10, spawned(PASSIVE));
        run(3_000);
        assertFalse(egg.inCombat, "it lets the player come near");
        walkTo(egg.x - 2);
        run(2_000);
        assertFalse(egg.inCombat);

        client.clear();
        client.attackSwing(world, egg.guid);
        run(6_000);
        assertTrue(egg.health() < HEALTH);
        assertTrue(egg.inCombat);
        assertEquals(0, count(Opcodes.SMSG_ATTACKERSTATEUPDATE, egg, 4));
        assertEquals(0, count(Opcodes.SMSG_ATTACKSTART, egg, 0));
        assertEquals(0L, egg.getGuid(UpdateFields.UNIT_FIELD_TARGET), "it does not turn to the player");
        client.handle(world, Opcodes.CMSG_ATTACKSTOP, new byte[0]);
        float x = egg.x;
        walkTo(egg.x - 12);
        run(2_000);
        assertEquals(x, egg.x, "nor follows");
    }

    /** TP-SL34-100: a defensive NPC leaves the player alone until it is hit. */
    @Test
    void aDefensiveNpcOnlyFightsBack() {
        Creature c = creature(2, spawned(DEFENSIVE));
        run(4_000);
        assertFalse(c.inCombat);
        client.attackSwing(world, c.guid);
        run(5_000);
        assertTrue(count(Opcodes.SMSG_ATTACKERSTATEUPDATE, c, 4) > 0);

        world.objectMgr.eventAiStore.put(EGG);
        Creature other = creature(2);
        run(500);
        assertTrue(other.inCombat, "an ordinary one attacks by itself");
    }

    /** TP-SL34-101: Bloodpetal Pest: passive at first, aggressive during the fight. */
    @Test
    void anNpcThatWakesUpGoesForItsAttacker() {
        Creature c = creature(2, spawned(PASSIVE), new Script(EventAi.EVENT_TIMER_IN_COMBAT, 0, 100, 0,
                4_000, 4_000, 0, 0, react(AGGRESSIVE), Action.none(), Action.none()));
        client.attackSwing(world, c.guid);
        run(1_000);
        client.handle(world, Opcodes.CMSG_ATTACKSTOP, new byte[0]);
        walkTo(c.x - 12);
        run(2_000);
        assertEquals(0, count(Opcodes.SMSG_ATTACKSTART, c, 0));
        run(6_000);
        assertEquals(1, count(Opcodes.SMSG_ATTACKSTART, c, 0));
        assertEquals((int) p.guid, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_TARGET));
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p));
        assertTrue(count(Opcodes.SMSG_ATTACKERSTATEUPDATE, c, 4) > 0);
    }

    /** TP-SL34-101: Angered Infernal: defensive for 1.5 seconds, then it attacks by itself. */
    @Test
    void timersRunAtFullSpeedOutsideAFight() {
        Creature c = creature(2, spawned(DEFENSIVE), new Script(EventAi.EVENT_TIMER_GENERIC, 0, 100, 0,
                1_500, 1_500, 0, 0, react(AGGRESSIVE), Action.none(), Action.none()));
        run(1_300);
        assertFalse(c.inCombat);
        run(2_500);
        assertTrue(c.inCombat);
    }

    /** TP-SL34-101: after the fight it is where it was, passive again when it respawns. */
    @Test
    void aPassiveNpcStaysWhereTheFightEnded() {
        Creature c = creature(2, spawned(PASSIVE));
        client.attackSwing(world, c.guid);
        c.relocate(c.x + 5, c.y, c.z, c.o);
        float x = c.x;
        EvadeService.enterEvadeMode(world, world.map(p.mapId, p.instanceId), c, EventAi.NOOP);
        assertFalse(c.evading);
        assertFalse(c.inCombat);
        assertEquals(x, c.x);
        c.react = AGGRESSIVE;
        c.eventAi.onSpawned(c, EventAi.NOOP);
        assertEquals(PASSIVE, c.react);
    }

    private static Script spawned(int state) {
        return new Script(EventAi.EVENT_SPAWNED, 0, 100, 0, 0, 0, 0, 0, react(state), Action.none(), Action.none());
    }

    private static Action react(int state) {
        return new Action(EventAi.ACTION_SET_REACT_STATE, state, 0, 0);
    }

    private Creature creature(float away, Script... rows) {
        if (rows.length > 0) {
            world.objectMgr.eventAiStore.put(EGG, rows);
        }
        world.objectMgr.creatures.put(EGG, new CreatureTemplate(EGG, "Silithid Creeper Egg", 1, 14, HEALTH, 1, 0,
                "EventAI", "", 0));
        Creature c = world.objectMgr.spawnCreature(EGG, p.mapId, p.x + away, p.y, p.z, (float) Math.PI, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        c.setHealth(HEALTH);
        world.map(p.mapId, p.instanceId).add(c);
        client.heartbeat(world, p.x, p.y, p.z, 0f);
        return c;
    }

    private void walkTo(float x) {
        client.heartbeat(world, x, p.y, p.z, 0f);
    }

    private long count(int opcode, Creature attacker, int skip) {
        long n = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == opcode) {
                WowBuffer b = new WowBuffer(client.payloads.get(i));
                for (int s = 0; s < skip; s++) {
                    b.getU8();
                }
                long guid = opcode == Opcodes.SMSG_ATTACKSTART ? b.getU64() : b.getPackedGuid();
                n += guid == attacker.guid ? 1 : 0;
            }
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
