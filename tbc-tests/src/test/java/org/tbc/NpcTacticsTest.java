package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.ai.NavQuery;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Teleports;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-115..121: when an enemy uses its abilities in a fight, and how it gets help. */
class NpcTacticsTest extends NpcScriptFixture {
    private static final int SLOW_SPELL = 99_103;
    private static final int ROOT = 99_104;
    private static final int BEHIND = 0;
    private static final int IN_FRONT = 1;

    /** TP-SL34-115: Backstab comes from behind, another blow only from the front. */
    @Test
    void whatNeedsYourBackWaitsForIt() {
        Creature thief = npc(MONSTER, 2, facing(BEHIND, BOLT), facing(IN_FRONT, BUFF));
        turn(0f);
        hit(thief);
        run(4_000);
        assertEquals(0, casts(thief, BOLT), "the player looks at it");
        assertTrue(casts(thief, BUFF) > 0);

        turn((float) Math.PI);
        client.clear();
        run(4_000);
        assertTrue(casts(thief, BOLT) > 0);
        assertEquals(0, casts(thief, BUFF));

        thief.combatMovement = false;
        thief.motion.moveIdle();
        client.heartbeat(world, thief.x - 15, p.y, p.z, (float) Math.PI);
        client.clear();
        run(3_000);
        assertEquals(0, casts(thief, BOLT), "out of its reach");
    }

    /** TP-SL34-116: Shield Bash and Kick are kept for a player who casts. */
    @Test
    void aKickWaitsForASpell() {
        spell(SLOW_SPELL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 5, 3_000);
        p.spells.add(SLOW_SPELL);
        Creature guard = npc(MONSTER, 2, row(EventAi.EVENT_TARGET_CASTING, TACTIC, 8_000, 8_000, 0, 0,
                act(EventAi.ACTION_CAST, BOLT, EventAi.TARGET_HOSTILE, 0)));
        hit(guard);
        run(4_000);
        assertEquals(0, casts(guard, BOLT));
        client.castSpell(world, SLOW_SPELL, 1, guard.guid);
        run(1_500);
        assertEquals(1, casts(guard, BOLT));
    }

    /** TP-SL34-117: at low health a murloc calls those around it, but not the rest of the camp. */
    @Test
    void aCallForHelpReachesTheFriendsNearby() {
        Creature caller = npc(PACK, 2, row(EventAi.EVENT_HP, 0, 50, 0, 0, 0, act(EventAi.ACTION_CALL_FOR_HELP, 20)));
        Creature near = quiet(PACK, 16);
        Creature far = quiet(PACK, 45);
        Creature stranger = quiet(12, 14);
        hit(caller);
        run(2_000);
        assertFalse(near.inCombat, "it has not called yet");
        caller.setHealth(HEALTH / 4);
        run(1_500);
        assertTrue(near.inCombat);
        assertEquals(p.guid, near.victim);
        assertEquals((int) p.guid, client.valuesField(near.guid, UpdateFields.UNIT_FIELD_TARGET));
        assertFalse(far.inCombat);
        assertFalse(stranger.inCombat);
        assertEquals(caller.guid, p.victim, "the player keeps hitting the first one");
        run(6_000);
        assertTrue(MeleeReach.canReachWithMeleeAttack(near, p), "it ran up to the player");
    }

    /** TP-SL34-118: what a boss summons in a dungeon goes for the players by itself. */
    @Test
    void summonedEnemiesInADungeonAttackAtOnce() {
        Teleports.teleport(world, p, 36, -14f, -385f, 62f, 0f);
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);
        map = world.map(36, p.instanceId);
        Creature add = quiet(PACK, 40, row(EventAi.EVENT_SPAWNED, 0, 0, 0, 0, 0,
                act(EventAi.ACTION_ZONE_COMBAT_PULSE, 0)));
        run(500);
        assertTrue(add.inCombat);
        assertEquals(p.guid, add.victim);
        assertTrue(p.inCombat);
    }

    /** TP-SL34-118: outside a dungeon only an enemy it already has a grudge against. */
    @Test
    void outsideADungeonThePulseOnlyFindsKnownEnemies() {
        Creature loner = quiet(PACK, 20, row(EventAi.EVENT_TIMER_OOC, REPEAT, 1_000, 1_000, 1_000, 1_000,
                act(EventAi.ACTION_ZONE_COMBAT_PULSE, 0), act(EventAi.ACTION_EMOTE, 15)));
        run(6_000);
        assertFalse(gestures(loner.guid).isEmpty(), "the pulse went off");
        assertFalse(loner.inCombat);
    }

    /** TP-SL34-118: a summoned demon attacks its summoner, one that is freed whoever freed it. */
    @Test
    void aScriptPicksWhomToAttack() {
        Creature demon = quiet(MONSTER, 10, row(EventAi.EVENT_TIMER_GENERIC, 0, 1_000, 1_000, 0, 0,
                act(EventAi.ACTION_ATTACK_START, EventAi.TARGET_SPAWNER)));
        demon.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, p.guid);
        Creature orphan = quiet(MONSTER, 12, row(EventAi.EVENT_TIMER_GENERIC, 0, 1_000, 1_000, 0, 0,
                act(EventAi.ACTION_ATTACK_START, EventAi.TARGET_SPAWNER)));
        Creature freed = quiet(MONSTER, 14, row(EventAi.EVENT_SPELLHIT, 0, BUFF, 0, 0, 0,
                act(EventAi.ACTION_ATTACK_START, EventAi.TARGET_INVOKER)));
        run(1_800);
        assertEquals(p.guid, demon.victim);
        assertFalse(orphan.inCombat);
        assertFalse(freed.inCombat);
        world.sendEventAiCast(map, p, freed, BUFF);
        assertEquals(p.guid, freed.victim);
    }

    /** TP-SL34-119: a shaman shields one friend after the other, and only in the fight. */
    @Test
    void aCasterBuffsTheFriendsThatLackIt() {
        Creature shaman = quiet(PACK, 2, row(EventAi.EVENT_FRIENDLY_MISSING_BUFF, TACTIC, BUFF, 30, 1_000, 1_000,
                act(EventAi.ACTION_CAST, BUFF, EventAi.TARGET_EVENT_SPECIFIC, 0)));
        Creature friend = quiet(PACK, 6);
        Creature idle = quiet(PACK, 30);
        run(1_500);
        assertFalse(shaman.hasAura(BUFF), "not outside a fight");
        hit(shaman);
        world.engage(friend, p);
        run(6_000);
        assertTrue(shaman.hasAura(BUFF));
        assertTrue(friend.hasAura(BUFF));
        assertFalse(idle.hasAura(BUFF), "that one does not fight");
        assertEquals(2, casts(shaman, BUFF));
    }

    /** TP-SL34-119 */
    @Test
    void aHealerFreesAFriendThatIsHeld() {
        spell(ROOT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ROOT, 0);
        Creature priest = npc(PACK, 2, row(EventAi.EVENT_FRIENDLY_IS_CC, TACTIC, 0, 30, 1_000, 1_000,
                act(EventAi.ACTION_CAST, BUFF, EventAi.TARGET_EVENT_SPECIFIC, 0)));
        Creature friend = quiet(PACK, 4);
        hit(priest);
        world.engage(friend, p);
        run(3_000);
        assertEquals(0, casts(priest, BUFF));
        world.sendEventAiCast(map, p, friend, ROOT);
        run(1_500);
        assertTrue(friend.hasAura(BUFF));
    }

    /** TP-SL34-120: a throw for whoever stands off, never at the one in front of it. */
    @Test
    void someAbilitiesAreForThoseAtADistance() {
        Creature thrower = npc(MONSTER, 2, row(EventAi.EVENT_SELECT_ATTACKING_TARGET, TACTIC, 8, 40, 1_000, 1_000,
                act(EventAi.ACTION_CAST, BOLT, EventAi.TARGET_EVENT_SPECIFIC, 0)));
        hit(thrower);
        run(4_000);
        assertEquals(0, casts(thrower, BOLT));
        thrower.combatMovement = false;
        thrower.motion.moveIdle();
        client.heartbeat(world, thrower.x - 20, p.y, p.z, 0f);
        run(2_500);
        assertTrue(casts(thrower, BOLT) > 0);
    }

    /** TP-SL34-120: an Abomination pulls in a player it cannot walk to. */
    @Test
    void anEnemyThatCannotReachYouUsesItsHook() {
        Creature hooker = npc(MONSTER, 2, row(EventAi.EVENT_TARGET_NOT_REACHABLE, REPEAT, 0, 0, 0, 0,
                act(EventAi.ACTION_CAST, BOLT, EventAi.TARGET_HOSTILE, EventAi.CAST_TRIGGERED)));
        hit(hooker);
        run(2_000);
        assertEquals(0, casts(hooker, BOLT));
        hooker.eventAi.update(unreachable(hooker), p, 600, new org.tbc.world.world.CreatureCasts(world, map));
        assertEquals(1, casts(hooker, BOLT));
    }

    /** TP-SL34-121: a script goes on after the creature's own spell: a yell, less threat for who was hit. */
    @Test
    void anNpcReactsToItsOwnSpell() {
        Creature boss = npc(MONSTER, 2,
                row(EventAi.EVENT_TIMER_IN_COMBAT, 0, 1_000, 1_000, 0, 0,
                        act(EventAi.ACTION_CAST, BOLT, EventAi.TARGET_HOSTILE, 0)),
                row(EventAi.EVENT_SPELL_CAST, REPEAT, BOLT, 0, 0, 0, act(EventAi.ACTION_EMOTE, 15)),
                row(EventAi.EVENT_SPELL_CAST, REPEAT, BUFF, 0, 0, 0, act(EventAi.ACTION_EMOTE, 16)),
                row(EventAi.EVENT_SPELLHIT_TARGET, REPEAT, BOLT, -1, 0, 0,
                        act(EventAi.ACTION_CAST, BUFF, EventAi.TARGET_SELF, EventAi.CAST_TRIGGERED)));
        hit(boss);
        run(2_500);
        assertEquals(java.util.List.of(15, 16), gestures(boss.guid));
        assertTrue(boss.hasAura(BUFF));
    }

    /** TP-SL34-264: an enemy that could not get to you for a moment fights on once you stand beside it. */
    @Test
    void anEnemyYouWalkUpToDoesNotGiveUp() {
        Creature dockworker = npc(MONSTER, 20);
        world.pathFinder(PathFinder.requiring(new NoRoutes()));
        hit(dockworker);
        world.engage(dockworker, p);
        dockworker.setHealth(HEALTH / 2);
        run(3_000);
        assertEquals(p.x + 20, dockworker.x, 0.1f, "it has no way to the player");
        client.heartbeat(world, dockworker.x - 2, p.y, p.z, 0f);
        client.clear();
        run(20_000);
        assertTrue(dockworker.inCombat);
        assertTrue(dockworker.health() <= HEALTH * 3 / 4, "it healed to " + dockworker.health());
        assertTrue(packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).size() > 5, "both keep hitting");
    }

    /** TP-SL34-265: out of its reach it still gives up after ten seconds and heals. */
    @Test
    void anEnemyThatCannotReachYouGivesUp() {
        Creature dockworker = npc(MONSTER, 20);
        world.pathFinder(PathFinder.requiring(new NoRoutes()));
        world.engage(dockworker, p);
        dockworker.setHealth(HEALTH / 2);
        run(9_000);
        assertTrue(dockworker.inCombat);
        run(2_000);
        assertFalse(dockworker.inCombat && dockworker.health() < HEALTH);
        assertEquals(HEALTH, dockworker.health());
    }

    /** TP-SL34-266: with another attacker beside it, it turns to that one and does not heal. */
    @Test
    void anEnemyThatCannotReachYouTurnsToTheNext() {
        Creature dockworker = npc(MONSTER, 20);
        Creature friend = quiet(12, 18);
        world.pathFinder(PathFinder.requiring(new NoRoutes()));
        world.engage(dockworker, p);
        dockworker.threatManager.add(p, 100f);
        dockworker.threatManager.add(friend, 1f);
        dockworker.setHealth(HEALTH / 2);
        run(9_000);
        assertEquals(p.guid, dockworker.victim);
        run(4_000);
        assertEquals(friend.guid, dockworker.victim);
        assertTrue(dockworker.inCombat);
        assertTrue(dockworker.health() < HEALTH * 3 / 4, "it healed to " + dockworker.health());

        dockworker.threatManager.add(p, 100f);
        assertEquals(p.guid, dockworker.threatManager.highestGuid(), "who hurts it again counts again");
    }

    /** A mesh on which nothing leads anywhere. */
    private static final class NoRoutes implements NavQuery {
        @Override
        public boolean available(int mapId) {
            return true;
        }

        @Override
        public List<Waypoint> findPath(int mapId, float sx, float sy, float sz, float dx, float dy, float dz,
                boolean straightLine) {
            return List.of();
        }

        @Override
        public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius, double angle01,
                double dist01) {
            return List.of();
        }
    }

    private Creature unreachable(Creature c) {
        c.chaseUnreachable = true;
        return c;
    }

    private static Script facing(int side, int spell) {
        return row(EventAi.EVENT_FACING_TARGET, TACTIC, side, 0, 1_000, 1_000,
                act(EventAi.ACTION_CAST, spell, side == BEHIND ? EventAi.TARGET_HOSTILE : EventAi.TARGET_SELF, 0));
    }

    /** Hostile, but it waits until something brings it into the fight. */
    private Creature quiet(int faction, float away, Script... rows) {
        Creature c = npc(faction, away, rows);
        c.react = 1;
        return c;
    }

    private void turn(float o) {
        client.heartbeat(world, p.x, p.y, p.z, o);
    }

    /** TP-SL34-147: the guards of Blackrock Spire that say something still fight like the guards that do not. */
    @Test
    void oneSpawnWithItsOwnRowsShouldStillUseTheRowsOfItsKindInAFight() {
        world.objectMgr.eventAiStore.put(60_900, row(EventAi.EVENT_TIMER_IN_COMBAT, TACTIC, 1_000, 1_000, 2_000, 2_000,
                act(EventAi.ACTION_CAST, BOLT, 1, 0)));
        world.objectMgr.eventAiStore.putForSpawn(700, row(EventAi.EVENT_TIMER_OOC, REPEAT, 0, 0, 2_000, 2_000,
                act(EventAi.ACTION_EMOTE, 1)));
        world.objectMgr.creatures.put(60_900, new CreatureTemplate(60_900, "Sentry", 1, MONSTER, HEALTH, 1, 0,
                "EventAI", "", 0));
        Creature guard = world.objectMgr.spawnCreature(
                new Spawn(700, 60_900, p.mapId, p.x + 3, p.y, p.z, (float) Math.PI), world.scripts);
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        guard.setHealth(HEALTH);
        map.add(guard);
        client.heartbeat(world, p.x, p.y, p.z, p.o);

        hit(guard);
        run(5_000);

        assertTrue(casts(guard, BOLT) > 0, "the client sees the guard cast what every guard casts");
    }
}
