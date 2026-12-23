package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Action;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.ai.EventCreatureAI;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.Combat;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellImmunity;
import org.tbc.world.world.EvadeService;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-080..090, 098: stuns, roots and Polymorph hold a creature, unless its template is immune. */
class CrowdControlTest {
    private static final World.Account ACC = new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int STUN = 99_021;
    private static final int ROOT = 99_022;
    private static final int SHEEP = 99_023;
    private static final int GOUGE = 99_024;
    private static final int BLAST = 99_025;
    private static final int CHILL = 99_026;
    private static final int NPC_BOLT = 99_027;
    private static final int MECHANIC_ROOT = 7;
    private static final int MECHANIC_STUN = 12;
    private static final int HOLD_MS = 6_000;

    private World world;
    private WowClientDouble client;
    private Player p;
    private int nextEntry = 476;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Holder", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
        aura(STUN, AuraEngine.SPELL_AURA_MOD_STUN);
        aura(ROOT, AuraEngine.SPELL_AURA_MOD_ROOT);
        aura(SHEEP, AuraEngine.SPELL_AURA_MOD_CONFUSE);
        spell(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 0, 0);
        spell(NPC_BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 0, 0);
        // Damage and a hold in one spell, the way Gouge and Frost Nova have it.
        spell(GOUGE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 50, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STUN);
        spell(CHILL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 50, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_ROOT);
        world.spells.rules.breaks.putAlways(SHEEP);
        world.spells.rules.breaks.putAlways(GOUGE);
        world.spells.rules.breaks.putByChance(ROOT);
    }

    /** TP-SL34-080 */
    @Test
    void aStunnedCreatureNeitherHitsNorCasts() {
        Creature c = creature(2);
        engage(c);
        run(3_000);
        assertTrue(hitBy(c) && bolts(c) > 0, "it fights");

        client.castSpell(world, STUN, 1, c.guid);
        run(100);
        assertTrue(shows(c, Unit.UNIT_FLAG_STUNNED), "the client sees the stun");
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_TARGET), "and does not turn it");
        client.clear();
        run(HOLD_MS - 500);
        assertFalse(hitBy(c));
        assertEquals(0, bolts(c));
        assertTrue(c.inCombat);

        run(3_000);
        assertFalse(shows(c, Unit.UNIT_FLAG_STUNNED));
        assertEquals((int) p.guid, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_TARGET));
        assertTrue(hitBy(c) && bolts(c) > 0, "and fights on");
    }

    /** TP-SL34-081 */
    @Test
    void aStunStopsTheRun() {
        Creature c = creature(25);
        engage(c);
        run(1_000);
        client.clear();
        client.castSpell(world, STUN, 1, c.guid);
        run(100);
        assertTrue(client.saw(Opcodes.SMSG_SPLINE_MOVE_ROOT));
        assertEquals(1, from(c, Opcodes.SMSG_MONSTER_MOVE, 0), "a stop");
        float x = c.x;
        assertTrue(c.distance2d(p) > 10);
        client.clear();
        run(HOLD_MS - 500);
        assertEquals(x, c.x);
        assertEquals(0, from(c, Opcodes.SMSG_MONSTER_MOVE, 0));
        run(6_000);
        assertTrue(client.saw(Opcodes.SMSG_SPLINE_MOVE_UNROOT));
        assertTrue(Combat.canReachWithMeleeAttack(c, p), "then it comes on");
    }

    /** TP-SL34-082: longer than the 10 seconds after which an unreachable enemy goes home. */
    @Test
    void aRootedCreatureStaysButCasts() {
        aura(ROOT, AuraEngine.SPELL_AURA_MOD_ROOT, 30_000);
        Creature c = creature(25);
        engage(c);
        run(1_000);
        client.castSpell(world, ROOT, 1, c.guid);
        run(100);
        float x = c.x;
        client.clear();
        run(26_000);
        assertEquals(x, c.x);
        assertFalse(hitBy(c));
        assertTrue(bolts(c) > 0);
        assertTrue(c.inCombat);
    }

    /** TP-SL34-082 */
    @Test
    void aRootedCreatureHitsWhoStandsNextToIt() {
        Creature c = creature(2);
        engage(c);
        run(1_000);
        client.castSpell(world, ROOT, 1, c.guid);
        client.clear();
        run(HOLD_MS - 1_000);
        assertTrue(hitBy(c));
    }

    /** TP-SL34-083 */
    @Test
    void damageEndsPolymorphButNotAStun() {
        Creature c = creature(2);
        engage(c);
        client.castSpell(world, SHEEP, 1, c.guid);
        run(1_000);
        assertTrue(shows(c, Unit.UNIT_FLAG_CONFUSED));
        client.clear();
        run(1_000);
        assertFalse(hitBy(c));
        blast(c);
        run(100);
        assertFalse(shows(c, Unit.UNIT_FLAG_CONFUSED));
        assertFalse(c.hasAura(SHEEP));
        run(3_000);
        assertTrue(hitBy(c));

        client.castSpell(world, STUN, 1, c.guid);
        run(500);
        blast(c);
        run(500);
        assertTrue(c.hasAura(STUN));
    }

    /** TP-SL34-098: it strolls within a few yards, turns to nobody, and comes back to the fight afterwards. */
    @Test
    void aSheepWandersAroundWhereItWas() {
        aura(SHEEP, AuraEngine.SPELL_AURA_MOD_CONFUSE, 12_000);
        Creature c = creature(20);
        engage(c);
        run(1_000);
        client.clear();
        client.castSpell(world, SHEEP, 1, c.guid);
        run(100);
        float x = c.x;
        float y = c.y;
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_TARGET));
        assertEquals(1, from(c, Opcodes.SMSG_ATTACKSTOP, 0));
        double farthest = 0;
        for (int i = 0; i < 110; i++) {
            run(100);
            farthest = Math.max(farthest, Math.hypot(c.x - x, c.y - y));
        }
        assertTrue(farthest > 0.3 && farthest < 3.5, "it walked " + farthest);
        assertTrue(from(c, Opcodes.SMSG_MONSTER_MOVE, 0) >= 3, "the client sees it go");
        assertFalse(hitBy(c));
        run(8_000);
        assertEquals((int) p.guid, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_TARGET));
        assertTrue(Combat.canReachWithMeleeAttack(c, p));
        assertTrue(hitBy(c));
    }

    /** TP-SL34-098 */
    @Test
    void aStunnedSheepStandsStill() {
        Creature c = creature(20);
        engage(c);
        client.castSpell(world, SHEEP, 1, c.guid);
        run(1_000);
        client.castSpell(world, STUN, 1, c.guid);
        run(100);
        float x = c.x;
        float y = c.y;
        run(HOLD_MS - 1_500);
        assertEquals(x, c.x);
        assertEquals(y, c.y);
    }

    /** TP-SL34-098: outside a fight too, and then it picks up its round again. */
    @Test
    void aPeacefulSheepWandersAndGoesBackToItsRound() {
        walkTo(p.x + 2_000);
        Creature c = creature(35);
        c.ai = null;
        c.eventAi = null;
        c.movementType = MotionMaster.RANDOM;
        c.spawnDist = 5;
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        world.spells.apply(p, c, world.spells.info(SHEEP), world.nowMs());
        run(3_000);
        assertEquals(MotionMaster.CONFUSED, c.motion.type());
        run(HOLD_MS);
        assertEquals(MotionMaster.RANDOM, c.motion.type());
    }

    /** TP-SL34-083: the damage of the spell itself leaves its own hold alone. */
    @Test
    void gougeSurvivesItsOwnDamage() {
        Creature c = creature(2);
        engage(c);
        run(500);
        until(() -> client.castSpell(world, GOUGE, 1, c.guid), c);
        run(1_000);
        assertTrue(shows(c, Unit.UNIT_FLAG_STUNNED));
        blast(c);
        run(100);
        assertFalse(shows(c, Unit.UNIT_FLAG_STUNNED));
    }

    /** TP-SL34-084: 50 damage always breaks a root below level 9; next to nothing hardly ever does. */
    @Test
    void enoughDamageEndsARoot() {
        Creature c = creature(25);
        engage(c);
        client.castSpell(world, ROOT, 1, c.guid);
        run(500);
        assertTrue(c.rooted());
        blast(c);
        run(100);
        assertFalse(c.rooted());
        assertFalse(c.hasAura(ROOT));
    }

    /** TP-SL34-085 */
    @Test
    void aCreatureImmuneToStunsFightsOnAndTheClientSaysImmune() {
        world.spells.rules.immunity.putSpell(STUN, false, MECHANIC_STUN);
        Creature boss = creature(2);
        world.spells.rules.immunity.putCreature(boss.entry, 1 << MECHANIC_STUN - 1, 0);
        engage(boss);
        run(1_000);
        client.clear();
        client.castSpell(world, STUN, 1, boss.guid);
        assertMissed(STUN, boss, SpellEngine.SPELL_MISS_IMMUNE);
        assertFalse(boss.hasAura(STUN));
        run(3_000);
        assertTrue(hitBy(boss));

        Creature mob = creature(2);
        engage(mob);
        client.clear();
        client.castSpell(world, STUN, 1, mob.guid);
        assertFalse(client.saw(Opcodes.SMSG_SPELLLOGMISS));
        assertTrue(mob.hasAura(STUN));
    }

    /** TP-SL34-086: only the root in the spell has the mechanic, so its damage still lands. */
    @Test
    void immunityToOneEffectLeavesTheRestOfTheSpell() {
        world.spells.rules.immunity.putSpell(CHILL, false, 0, new SpellImmunity.Effect(SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_ROOT, MECHANIC_ROOT));
        Creature boss = creature(10);
        world.spells.rules.immunity.putCreature(boss.entry, 1 << MECHANIC_ROOT - 1, 0);
        engage(boss);
        until(() -> client.castSpell(world, CHILL, 1, boss.guid), boss);
        assertFalse(boss.rooted());
        run(5_000);
        assertTrue(Combat.canReachWithMeleeAttack(boss, p));
    }

    /** TP-SL34-087: a school the creature is immune to does no damage; a spell that ignores immunity does. */
    @Test
    void aSchoolTheCreatureIsImmuneTo() {
        Creature c = creature(10);
        world.spells.rules.immunity.putCreature(c.entry, 0, 1);
        engage(c);
        client.clear();
        client.castSpell(world, BLAST, 1, c.guid);
        assertMissed(BLAST, c, SpellEngine.SPELL_MISS_IMMUNE);
        assertEquals(1_000, c.health());
        world.spells.rules.immunity.putSpell(BLAST, true, 0);
        blast(c);
        assertNotEquals(1_000, c.health());
    }

    /** TP-SL34-090: Sap only before the fight, Polymorph only on the creature types it is for. */
    @Test
    void someSpellsRefuseTheTarget() {
        world.spells.rules.targets.put(STUN, 0, true);
        world.spells.rules.targets.put(SHEEP, 1 << 7 - 1, false);
        Creature c = creature(2);
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        c.creatureType = 7;
        client.castSpell(world, STUN, 1, c.guid);
        assertTrue(c.hasAura(STUN));
        client.castSpell(world, SHEEP, 1, c.guid);
        assertTrue(c.hasAura(SHEEP));

        Creature elemental = creature(2);
        elemental.creatureType = 4;
        engage(elemental);
        assertRefused(STUN, elemental, 0x69);
        assertRefused(SHEEP, elemental, SpellEngine.SPELL_FAILED_BAD_TARGETS);
    }

    /** SMSG_CAST_RESULT: spell, reason. */
    private void assertRefused(int spell, Creature c, int why) {
        client.clear();
        client.castSpell(world, spell, 1, c.guid);
        WowBuffer result = new WowBuffer(client.payload(Opcodes.SMSG_CAST_RESULT));
        assertEquals(spell, result.getU32());
        assertEquals(why, result.getU8());
        assertFalse(c.hasAura(spell));
    }

    /** TP-SL34-088: neither the corpse nor what respawns from it, nor one that went home, is still held. */
    @Test
    void deathAndGoingHomeEndTheHold() {
        Creature c = creature(2);
        engage(c);
        client.castSpell(world, STUN, 1, c.guid);
        client.castSpell(world, ROOT, 1, c.guid);
        run(200);
        c.setHealth(1);
        blast(c);
        run(200);
        assertFalse(c.alive());
        assertFalse(c.rooted());
        assertFalse(shows(c, Unit.UNIT_FLAG_STUNNED));

        Creature rooted = creature(25);
        engage(rooted);
        client.castSpell(world, ROOT, 1, rooted.guid);
        run(200);
        EvadeService.enterEvadeMode(world, world.map(p.mapId, p.instanceId), rooted, EventAi.NOOP);
        assertFalse(rooted.rooted());
    }

    /** TP-SL34-089: Sap on a patrol: it stops, and does not attack whoever walks past. */
    @Test
    void aSappedPatrolStandsStill() {
        walkTo(p.x + 2_000);
        Creature c = creature(35);
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        c.motion.movePoint(c.x + 30, c.y, c.z, 0f, 2.5f);
        run(500);
        world.spells.apply(p, c, world.spells.info(STUN), world.nowMs());
        run(100);
        float x = c.x;
        walkTo(c.x - 3);
        run(3_000);
        assertEquals(x, c.x);
        assertFalse(c.inCombat);
        run(6_000);
        assertTrue(c.inCombat, "awake it does");
    }

    private void walkTo(float x) {
        float ox = p.x;
        p.relocate(x, p.y, p.z, p.o);
        world.map(p.mapId, p.instanceId).reindex(p, ox, p.y);
    }

    private void aura(int id, int aura) {
        aura(id, aura, HOLD_MS);
    }

    private void aura(int id, int aura, int durationMs) {
        p.spells.add(id);
        world.spells.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, 0, 0, 40f, 0, 0, 0, durationMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private void spell(int id, int effect, int aura, int amount, int effect2, int aura2) {
        p.spells.add(id);
        world.spells.putTemplate(id, effect, aura, 1, 0, amount, amount, 40f, 0, 0, 0, HOLD_MS,
                effect2, aura2, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private Creature creature(float away) {
        int entry = nextEntry++;
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Kobold", 1, 14, 1_000, 8, 0, "", "", 0));
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + away, p.y, p.z, 0f, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        c.setHealth(1_000);
        c.eventAi = new EventAi(() -> 0);
        c.eventAi.load(List.of(new Script(EventAi.EVENT_TIMER_IN_COMBAT, 0, 100,
                EventAi.EFLAG_REPEATABLE | EventAi.EFLAG_COMBAT_ACTION, 0, 0, 2_000, 2_000,
                Action.cast(NPC_BOLT, EventAi.TARGET_HOSTILE), Action.none(), Action.none())));
        c.ai = new EventCreatureAI();
        c.eventAi.onSpawned(c, EventAi.NOOP);
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }

    private void engage(Creature c) {
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        world.engage(c, p);
    }

    /** One hit of 100; a spell can miss, so again until it lands. */
    private void blast(Creature c) {
        until(() -> client.castSpell(world, BLAST, 1, c.guid), c);
    }

    private static void until(Runnable cast, Creature c) {
        int before = c.health();
        for (int i = 0; i < 20 && c.health() == before; i++) {
            cast.run();
        }
        assertTrue(c.health() < before);
    }

    private boolean shows(Creature c, int flag) {
        return (c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & flag) != 0
                && (client.valuesField(c.guid, UpdateFields.UNIT_FIELD_FLAGS) & flag) != 0;
    }

    /** SMSG_SPELLLOGMISS: spell, caster, a zero byte, one target, its GUID and why it missed. */
    private void assertMissed(int spell, Creature c, int why) {
        WowBuffer miss = new WowBuffer(client.payload(Opcodes.SMSG_SPELLLOGMISS));
        assertEquals(spell, miss.getU32());
        assertEquals(p.guid, miss.getU64());
        miss.getU8();
        assertEquals(1, miss.getU32());
        assertEquals(c.guid, miss.getU64());
        assertEquals(why, miss.getU8());
    }

    private boolean hitBy(Creature c) {
        return from(c, Opcodes.SMSG_ATTACKERSTATEUPDATE, 4) > 0;
    }

    private int bolts(Creature c) {
        int n = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_SPELLNONMELEEDAMAGELOG) {
                WowBuffer log = new WowBuffer(client.payloads.get(i));
                log.getPackedGuid();
                n += log.getPackedGuid() == c.guid ? 1 : 0;
            }
        }
        return n;
    }

    private int from(Creature c, int opcode, int skip) {
        int n = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == opcode) {
                WowBuffer b = new WowBuffer(client.payloads.get(i));
                for (int s = 0; s < skip; s++) {
                    b.getU8();
                }
                n += b.getPackedGuid() == c.guid ? 1 : 0;
            }
        }
        return n;
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
        }
    }
}
