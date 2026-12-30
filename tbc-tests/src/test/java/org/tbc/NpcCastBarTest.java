package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Action;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.ai.EventCreatureAI;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInterrupts;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-094..097: an enemy casts behind a cast bar, and an interrupt ends the cast and locks its school. */
class NpcCastBarTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int CASTER = 474;
    private static final int BOLT = 99_031;
    private static final int KICK = 99_032;
    private static final int STUN = 99_033;
    private static final int LONG_CAST = 99_034;
    private static final int SAME_SCHOOL = 99_035;
    private static final int OTHER_SCHOOL = 99_036;
    private static final int PUMMEL = 99_037;
    private static final int FROST = 16;
    private static final int FIRE = 4;
    private static final int BOLT_MS = 2_000;
    private static final int LOCK_MS = 5_000;
    private static final int FULL_CASTER = 1;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Kicker", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FROST, BOLT_MS, 0);
        spell(KICK, SpellEngine.EFFECT_INTERRUPT_CAST, 0, 1, 0, LOCK_MS);
        spell(STUN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN, 1, 0, 1_000);
        spell(LONG_CAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FIRE, 3_000, 0);
        spell(SAME_SCHOOL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FIRE, 0, 0);
        spell(OTHER_SCHOOL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FROST, 0, 0);
    }

    /** TP-SL34-094 */
    @Test
    void anEnemyStandsStillBehindItsCastBarAndHitsWithTheSpellAtTheEnd() {
        Creature c = caster(20, 1_000);
        engage(c);
        untilCasting(c);
        WowBuffer start = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_START));
        start.getPackedGuid();
        assertEquals(c.guid, start.getPackedGuid());
        assertEquals(BOLT, start.getU32());
        start.getU8();
        start.getU16();
        assertEquals(BOLT_MS, start.getU32());
        int life = p.health();
        float x = c.x;
        run(BOLT_MS - 300);
        assertEquals(x, c.x, "it does not walk on while it casts");
        assertEquals(life, p.health());
        assertEquals(0, count(Opcodes.SMSG_SPELL_GO, c));

        run(500);
        assertEquals(1, count(Opcodes.SMSG_SPELL_GO, c));
        assertEquals(1, count(Opcodes.SMSG_SPELL_START, c), "the bar is shown once");
        assertTrue(p.health() < life);
        float moved = c.x;
        run(400);
        assertTrue(c.x < moved, "then it comes on");
    }

    /** TP-SL34-094 */
    @Test
    void anEnemyDoesNotHitWhileItCasts() {
        Creature c = caster(2, 100);
        engage(c);
        untilCasting(c);
        client.clear();
        run(BOLT_MS - 200);
        assertEquals(0, count(Opcodes.SMSG_ATTACKERSTATEUPDATE, c));
    }

    /** TP-SL34-095 */
    @Test
    void kickStopsTheCastAndLocksTheSchool() {
        Creature c = caster(2, 100);
        engage(c);
        untilCasting(c);
        run(500);
        int life = p.health();
        client.clear();
        client.castSpell(world, KICK, 1, c.guid);
        run(100);
        assertFailed(c);
        run(LOCK_MS - 500);
        assertEquals(0, count(Opcodes.SMSG_SPELL_START, c), "frost stays locked");
        assertTrue(count(Opcodes.SMSG_ATTACKERSTATEUPDATE, c) > 0, "so it hits");
        assertTrue(p.health() <= life);
        run(1_500);
        assertEquals(1, count(Opcodes.SMSG_SPELL_START, c), "and casts again afterwards");
    }

    /** TP-SL34-095: without a cast there is nothing to lock. */
    @Test
    void kickOnAnEnemyThatCastsNothingDoesNotLock() {
        Creature c = caster(2, 3_000);
        engage(c);
        run(500);
        client.castSpell(world, KICK, 1, c.guid);
        untilCasting(c);
        run(BOLT_MS + 200);
        assertEquals(1, count(Opcodes.SMSG_SPELL_GO, c));
    }

    /** TP-SL34-095: a spell that no interrupt can stop, such as one that is not prevented by silence. */
    @Test
    void someCastsCannotBeKicked() {
        world.spells.rules.interrupts.put(BOLT, new SpellInterrupts.Row(0x09, 0, false));
        Creature c = caster(2, 100);
        engage(c);
        untilCasting(c);
        client.castSpell(world, KICK, 1, c.guid);
        run(BOLT_MS + 200);
        assertEquals(1, count(Opcodes.SMSG_SPELL_GO, c));
    }

    /** TP-SL34-096: a caster that keeps its distance comes over when it cannot cast, and goes on casting later. */
    @Test
    void aKickedCasterWalksUpToTheEnemy() {
        Creature c = caster(20, 100, new Script(EventAi.EVENT_SPAWNED, 0, 100, 0, 0, 0, 0, 0,
                new Action(EventAi.ACTION_SET_RANGED_MODE, FULL_CASTER, 25, 0), Action.none(), Action.none()));
        engage(c);
        untilCasting(c);
        run(BOLT_MS + 500);
        assertTrue(c.distance2d(p) > 19, "it shoots from where it is");
        client.castSpell(world, KICK, 1, c.guid);
        run(LOCK_MS - 200);
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p));
        client.clear();
        run(1_500);
        assertEquals(1, count(Opcodes.SMSG_SPELL_START, c));
    }

    /** TP-SL34-096 */
    @Test
    void aStunOrATargetOutOfRangeEndsTheCast() {
        Creature c = caster(2, 100);
        engage(c);
        untilCasting(c);
        client.clear();
        client.castSpell(world, STUN, 1, c.guid);
        run(200);
        assertFailed(c);

        Creature far = caster(25, 100);
        engage(far);
        untilCasting(far);
        client.clear();
        client.heartbeat(world, p.x - 25, p.y, p.z, p.o);
        run(BOLT_MS + 100);
        assertFailed(far);
    }

    /** TP-SL34-096 */
    @Test
    void aCorpseCastsNoMore() {
        Creature c = caster(2, 100);
        engage(c);
        untilCasting(c);
        c.setHealth(1);
        for (int i = 0; i < 20 && c.alive(); i++) {
            client.castSpell(world, OTHER_SCHOOL, 1, c.guid);
        }
        assertFalse(c.alive());
        client.clear();
        run(BOLT_MS + 200);
        assertFailed(c);
    }

    /** TP-SL34-097: the client greys out the spells of the school, and the server refuses them. */
    @Test
    void aKickedPlayerCannotUseThatSchoolForAWhile() {
        Creature c = caster(2, 600_000);
        // Pummel does damage first and interrupts with its second effect.
        world.spells.catalog.putTemplate(PUMMEL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 5, 5, 30f, 0, 0, 0, LOCK_MS,
                SpellEngine.EFFECT_INTERRUPT_CAST, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        c.eventAi.load(List.of(timer(1_000, PUMMEL)));
        world.engage(c, p);
        client.castSpell(world, LONG_CAST, 3, c.guid);
        run(600);
        client.clear();
        run(800);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILURE));

        Map<Integer, Integer> locked = cooldowns();
        assertTrue(locked.keySet().containsAll(Set.of(LONG_CAST, SAME_SCHOOL)));
        assertFalse(locked.containsKey(OTHER_SCHOOL));
        assertFalse(locked.containsKey(KICK));
        assertEquals(LOCK_MS, locked.get(SAME_SCHOOL));

        assertEquals(SpellEngine.SPELL_FAILED_NOT_READY, refusal(SAME_SCHOOL, c));
        assertEquals(-1, refusal(OTHER_SCHOOL, c));
        run(LOCK_MS);
        assertEquals(-1, refusal(SAME_SCHOOL, c));
    }

    /** SMSG_SPELL_COOLDOWN: a raw GUID, a flag and then spells with their time. */
    private Map<Integer, Integer> cooldowns() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_COOLDOWN));
        assertEquals(p.guid, b.getU64());
        assertEquals(0, b.getU8());
        Map<Integer, Integer> spells = new HashMap<>();
        while (b.remaining() > 0) {
            spells.put(b.getU32(), b.getU32());
        }
        return spells;
    }

    /** The reason in SMSG_CAST_RESULT, or -1 when the spell went off. */
    private int refusal(int spell, Creature c) {
        client.clear();
        client.castSpell(world, spell, 1, c.guid);
        if (client.saw(Opcodes.SMSG_SPELL_GO)) {
            return -1;
        }
        return client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF;
    }

    /** SMSG_SPELL_FAILURE and SMSG_SPELL_FAILED_OTHER: caster, spell and, in the first, the reason. */
    private void assertFailed(Creature c) {
        assertEquals(1, count(Opcodes.SMSG_SPELL_FAILURE, c));
        assertEquals(1, count(Opcodes.SMSG_SPELL_FAILED_OTHER, c));
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_FAILURE));
        b.getPackedGuid();
        assertEquals(BOLT, b.getU32());
        assertEquals(SpellEngine.SPELL_FAILED_INTERRUPTED, b.getU8());
        assertEquals(0, count(Opcodes.SMSG_SPELL_GO, c));
    }

    private void spell(int id, int effect, int aura, int school, int castMs, int durationMs) {
        p.spells.add(id);
        world.spells.catalog.putTemplate(id, effect, aura, school, 0, 20, 20, 30f, castMs, 0, 0, durationMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static Script timer(int firstMs, int spell) {
        return new Script(EventAi.EVENT_TIMER_IN_COMBAT, 0, 100,
                EventAi.EFLAG_REPEATABLE | EventAi.EFLAG_COMBAT_ACTION, firstMs, firstMs, 500, 500,
                new Action(EventAi.ACTION_CAST, spell, EventAi.TARGET_HOSTILE, EventAi.CAST_MAIN_SPELL),
                Action.none(), Action.none());
    }

    private Creature caster(float away, int firstMs, Script... more) {
        world.objectMgr.creatures.put(CASTER, new CreatureTemplate(CASTER, "Defias Rogue Wizard", 1, 14, 1_000, 8, 0,
                "", "", 0));
        Creature c = world.objectMgr.spawnCreature(CASTER, p.mapId, p.x + away, p.y, p.z, 0f, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        c.setHealth(1_000);
        c.eventAi = new EventAi(() -> 0);
        List<Script> rows = new ArrayList<>(List.of(more));
        rows.add(timer(firstMs, BOLT));
        c.eventAi.load(rows);
        c.ai = new EventCreatureAI();
        c.eventAi.onSpawned(c, EventAi.NOOP);
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }

    private void engage(Creature c) {
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        client.clear();
        world.engage(c, p);
    }

    private void untilCasting(Creature c) {
        for (int i = 0; i < 100 && c.casting == null; i++) {
            run(100);
        }
        assertTrue(c.casting != null, "it casts");
    }

    private long count(int opcode, Creature c) {
        long n = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) != opcode) {
                continue;
            }
            WowBuffer b = new WowBuffer(client.payloads.get(i));
            if (opcode == Opcodes.SMSG_ATTACKERSTATEUPDATE) {
                b.getU32();
            }
            n += b.getPackedGuid() == c.guid ? 1 : 0;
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
