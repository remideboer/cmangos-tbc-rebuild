package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Action;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.ai.EventCreatureAI;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.NpcSpellRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-070..079: casters that shoot from a distance, and enemies that heal each other. */
class RangedCreatureTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int CASTER = 476;
    private static final int BOLT = 99_011;
    private static final int HEAL = 99_012;
    private static final int FULL_CASTER = 1;
    private static final int PROXIMITY = 2;
    private static final int NO_MELEE = 3;
    private static final int COMBAT_ACTION = EventAi.EFLAG_REPEATABLE | EventAi.EFLAG_COMBAT_ACTION;

    private World world;
    private WowClientDouble client;
    private Player p;
    private int nextEntry = CASTER;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Farshot", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 20, 90, 40f);
        spell(HEAL, SpellEngine.EFFECT_HEAL, 300, 50, 40f);
    }

    /** TP-SL34-070 */
    @Test
    void theCasterStaysWhereItIsAndShootsFromThere() {
        Creature c = caster(25, 1_000, mode(PROXIMITY, 25));
        engage(c);
        run(6_000);
        assertEquals(25, c.distance2d(p), 0.1, "does not come closer");
        assertTrue(bolts() >= 2);
        assertFalse(hitBy(c), "no blows from a distance");
        assertEquals(1_000 - 90 * bolts(), client.valuesField(c.guid, UpdateFields.UNIT_FIELD_POWER1),
                "the client sees the mana go down");
    }

    /** TP-SL34-070: without the ranged mode the same creature walks up and hits. */
    @Test
    void aCreatureWithoutTheModeWalksUp() {
        Creature c = caster(25, 1_000, Action.none());
        engage(c);
        run(8_000);
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p));
        assertTrue(hitBy(c));
    }

    /** TP-SL34-071: too far away it comes closer, but only as far as it needs to. */
    @Test
    void itComesNoCloserThanItsDistance() {
        Creature c = caster(38, 1_000, mode(PROXIMITY, 20));
        engage(c);
        run(5_000);
        assertEquals(20 * 0.875, c.distance2d(p), 2.5);
        double before = c.distance2d(p);
        run(2_000);
        assertEquals(before, c.distance2d(p), 0.01, "and then stands");
    }

    /** TP-SL34-072: next to it, it fights hand to hand; well away from it, it shoots again and stays put. */
    @Test
    void thePlayerNextToItMakesItFightHandToHand() {
        Creature c = caster(20, 1_000, mode(PROXIMITY, 25));
        engage(c);
        run(1_000);
        stand(c.x - 2);
        run(3_000);
        assertTrue(hitBy(c), "hits back");

        float x = c.x;
        stand(c.x - 20);
        client.clear();
        run(4_000);
        assertEquals(x, c.x, 0.5, "lets the player go and shoots");
        assertTrue(bolts() > 0);
    }

    /** TP-SL34-073 */
    @Test
    void outOfManaItWalksUpAndHits() {
        Creature c = caster(25, 200, mode(FULL_CASTER, 30));
        engage(c);
        run(20_000);
        assertEquals(2, bolts(), "two bolts of 90 out of 200 mana");
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p));
        assertTrue(hitBy(c));
    }

    /** TP-SL34-073: a shooter that has no melee mode stays away, also without mana. */
    @Test
    void theOneThatNeverFightsHandToHandStaysAway() {
        Creature c = caster(25, 100, mode(NO_MELEE, 30));
        engage(c);
        run(20_000);
        assertEquals(1, bolts());
        assertEquals(25, c.distance2d(p), 0.1);
    }

    /** TP-SL34-074 */
    @Test
    void silencedItWalksUpUnlessItIsImmune() {
        world.spells.rules.npc.put(BOLT, new NpcSpellRules.Row(0f, 0, NpcSpellRules.PREVENTED_BY_SILENCE, 0, false, 0,
                false));
        Creature c = caster(25, 1_000, mode(PROXIMITY, 25));
        c.control.setSilenced(true);
        engage(c);
        run(6_000);
        assertEquals(0, bolts());
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p));

        world.spells.rules.immunity.putCreature(nextEntry, 1 << 8, 0);
        Creature boss = caster(25, 1_000, mode(PROXIMITY, 25));
        boss.control.setSilenced(true);
        engage(boss);
        run(3_000);
        assertTrue(bolts() > 0);
    }

    /** TP-SL34-075: a victim that cannot move is left standing; the caster steps back and shoots. */
    @Test
    void itStepsBackFromARootedPlayer() {
        Creature c = caster(2, 1_000, mode(PROXIMITY, 25));
        engage(c);
        run(1_000);
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p));
        p.setRooted(true);
        run(4_000);
        double away = c.distance2d(p);
        assertFalse(MeleeReach.canReachWithMeleeAttack(c, p));
        assertEquals(1 + 1.5 * MeleeReach.meleeRange(c, p), away, 0.5);
        client.clear();
        run(4_000);
        assertEquals(away, c.distance2d(p), 0.01);
        assertTrue(bolts() > 0);
        assertFalse(hitBy(c));
    }

    /** TP-SL34-076: back home it has its mana again, and the next fight starts at a distance too. */
    @Test
    void theNextFightStartsAtADistanceAgain() {
        Creature c = caster(25, 100, mode(FULL_CASTER, 30));
        engage(c);
        run(10_000);
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p), "out of mana");
        client.clear();
        world.combat.evade(c, EventAi.NOOP);
        world.combat.finishEvade(c, EventAi.NOOP);
        assertEquals(100, c.power());
        engage(c);
        run(5_000);
        assertEquals(1, bolts());
    }

    /** TP-SL34-077 */
    @Test
    void aSpellDoesNotReachFurtherThanItsRange() {
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 20, 0, 10f);
        Creature c = caster(38, 1_000, Action.none());
        engage(c);
        run(1_500);
        assertEquals(0, bolts(), "still too far away");
        run(4_000);
        assertTrue(bolts() > 0);
    }

    /** TP-SL34-078: the healer picks the friend that misses the most health; the client gets the heal. */
    @Test
    void theHealerHealsTheMostWoundedFriend() {
        Creature healer = healer(12);
        Creature scratched = friend(6);
        Creature wounded = friend(8);
        Creature stranger = friend(10);
        faction(stranger, 77);
        for (Creature c : List.of(healer, scratched, wounded, stranger)) {
            engage(c);
        }
        scratched.setHealth(800);
        wounded.setHealth(500);
        stranger.setHealth(100);
        run(1_700);
        assertEquals(800, client.valuesField(wounded.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(800, scratched.health());
        assertEquals(100, stranger.health());
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLHEALLOG));
        assertEquals(wounded.guid, log.getPackedGuid());
        assertEquals(healer.guid, log.getPackedGuid());
        assertEquals(HEAL, log.getU32());
        assertEquals(300, log.getU32());
    }

    /** TP-SL34-079: nobody hurt enough, nobody in a fight, nobody near: no heal. Itself counts as a friend. */
    @Test
    void theHealerKeepsItsManaUntilSomeoneNeedsIt() {
        Creature healer = healer(12);
        Creature scratched = friend(6);
        Creature idle = friend(20);
        idle.eventAi = null;
        idle.ai = null;
        idle.setHealth(100);
        engage(healer);
        engage(scratched);
        scratched.setHealth(900);
        run(6_000);
        assertFalse(client.saw(Opcodes.SMSG_SPELLHEALLOG));
        healer.setHealth(600);
        run(2_000);
        assertEquals(900, healer.health());
    }

    private void spell(int id, int effect, int amount, int mana, float range) {
        world.spells.catalog.putTemplate(id, effect, 0, 1, mana, amount, amount, range, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static Action mode(int type, int distance) {
        return new Action(EventAi.ACTION_SET_RANGED_MODE, type, distance, 0);
    }

    private Creature caster(float away, int mana, Action onAggro) {
        return creature(away, mana, new Script(EventAi.EVENT_AGGRO, 0, 100, 0, 0, 0, 0, 0, onAggro, Action.none(),
                        Action.none()),
                new Script(EventAi.EVENT_TIMER_IN_COMBAT, 0, 100, COMBAT_ACTION, 0, 0, 2_000, 2_000,
                        Action.cast(BOLT, EventAi.TARGET_HOSTILE, EventAi.CAST_MAIN_SPELL), Action.none(), Action.none()));
    }

    private Creature healer(float away) {
        return creature(away, 1_000, new Script(EventAi.EVENT_FRIENDLY_HP, 0, 100, COMBAT_ACTION, 150, 40, 1_000, 1_000,
                Action.cast(HEAL, EventAi.TARGET_EVENT_SPECIFIC), Action.none(), Action.none()));
    }

    private Creature friend(float away) {
        return creature(away, 0);
    }

    private Creature creature(float away, int mana, Script... scripts) {
        int entry = nextEntry++;
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Kobold", 1, 14, 1_000, 8, 0, "", "", 0));
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + away, p.y, p.z, 0f, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        c.setHealth(1_000);
        c.applyMana(mana);
        faction(c, 26);
        c.eventAi = new EventAi(() -> 0);
        c.eventAi.load(List.of(scripts));
        c.ai = new EventCreatureAI();
        c.eventAi.onSpawned(c, EventAi.NOOP);
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }

    private void faction(Creature c, int id) {
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(id, id, 0),
                new FactionTemplate.GroupMasks(8, 0, 1),
                new FactionTemplate.FactionLists(new int[4], new int[]{id, 0, 0, 0})));
        c.faction = id;
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, id);
    }

    private void engage(Creature c) {
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        world.engage(c, p);
    }

    private void stand(float x) {
        float ox = p.x;
        p.relocate(x, p.y, p.z, p.o);
        world.map(p.mapId, p.instanceId).reindex(p, ox, p.y);
    }

    /** SMSG_ATTACKERSTATEUPDATE: hit info, attacker, victim. */
    private boolean hitBy(Creature c) {
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_ATTACKERSTATEUPDATE) {
                WowBuffer hit = new WowBuffer(client.payloads.get(i));
                hit.getU32();
                if (hit.getPackedGuid() == c.guid) {
                    return true;
                }
            }
        }
        return false;
    }

    private int bolts() {
        int n = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_SPELLNONMELEEDAMAGELOG) {
                n++;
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
