package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.MeleeHitService;
import org.tbc.world.world.ThreatPullService;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-142 and 182: a kill ends the fight only when nobody else is after the player. */
class SecondEnemyTest extends NpcScriptFixture {
    /** Fights back, but does not start a fight (a boar, a wolf). */
    private static final int PEACEFUL = 9_015;

    @BeforeEach
    void peacefulFaction() {
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(PEACEFUL, PEACEFUL, 0),
                new FactionTemplate.GroupMasks(0, 0, 0),
                new FactionTemplate.FactionLists(new int[4], new int[4])));
    }

    /** With one of two enemies dead the player got health back every two seconds while the other went on hitting. */
    @Test
    void killingOneOfTwoKeepsThePlayerInCombat() {
        Creature first = attacker(2);
        Creature second = attacker(-2);
        p.setInt(UpdateFields.UNIT_FIELD_STAT4, 200);
        p.setHealth(p.maxHealth() / 2);
        run(200);
        assertTrue(fightingOnTheWire());

        p.victim = first.guid;
        first.setHealth(1);
        MeleeHitService.applyPlayerVsCreature(world, p, first, false);
        assertFalse(first.alive());
        assertEquals(0, p.victim, "the swinging stops with the dead one");

        int health = p.health();
        for (int i = 0; i < 60; i++) {
            run(100);
            assertTrue(p.health() <= health, "health came back in the middle of the fight");
            health = p.health();
        }
        assertTrue(fightingOnTheWire());
        assertEquals(p.guid, second.victim);

        p.victim = second.guid;
        second.setHealth(1);
        MeleeHitService.applyPlayerVsCreature(world, p, second, false);
        run(200);
        assertFalse(p.inCombat);
        assertFalse(fightingOnTheWire());
        run(4_100);
        assertTrue(p.health() > health, "now it rests");
    }

    /** A damage-over-time spell that ends one enemy leaves the attack on the other alone. */
    @Test
    void aKillElsewhereDoesNotStopTheSwinging() {
        Creature dying = attacker(2);
        Creature other = attacker(-2);
        p.victim = other.guid;
        dying.setHealth(0);
        world.onCreatureKilledBySpell(p, dying);
        assertEquals(other.guid, p.victim);
        assertTrue(p.inCombat);
    }

    /**
     * TP-SL34-182: a dead enemy keeps no grudge. Before, it came back with the old threat list and held the player in
     * combat after every later kill nearby.
     */
    @Test
    void anEnemyThatCameBackDoesNotHoldThePlayerInCombat() {
        Creature first = attacker(PEACEFUL, 2);
        killWithASwing(first);
        run(200);
        assertFalse(fightingOnTheWire());

        world.combat.respawn(first);
        assertTrue(first.alive());
        Creature second = attacker(-2);
        run(200);
        assertTrue(fightingOnTheWire());
        killWithASwing(second);
        run(200);
        assertFalse(fightingOnTheWire());
        assertFalse(first.inCombat);
    }

    /** A companion that did the killing is not hated by the enemy that comes back either. */
    @Test
    void anEnemyThatACompanionKilledForgetsThemBoth() {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        Creature first = attacker(PEACEFUL, 2);
        p.victim = first.guid;
        first.setHealth(1);
        first.threatManager.add(body, 50f, p);
        client.clear();
        ThreatPullService.companionAssistMelee(world, p, body, first);
        assertFalse(first.alive());
        assertTrue(attackStopped(first), "the client stops swinging at the corpse");
        settle();
        assertFalse(fightingOnTheWire());

        world.combat.respawn(first);
        Creature second = attacker(-2);
        settle();
        assertTrue(fightingOnTheWire());
        killWithASwing(second);
        settle();
        assertFalse(fightingOnTheWire());
    }

    /** Unit::Kill stops everyone who was swinging at the dead one, whatever killed it. */
    @Test
    void aSpellThatKillsStopsTheSwingingOnTheWire() {
        Creature foe = attacker(2);
        p.victim = foe.guid;
        client.clear();
        foe.setHealth(0);
        world.onCreatureKilledBySpell(p, foe);
        assertTrue(attackStopped(foe));
        assertEquals(0, p.victim);
        run(200);
        assertFalse(fightingOnTheWire());
    }

    private void killWithASwing(Creature foe) {
        p.victim = foe.guid;
        foe.setHealth(1);
        MeleeHitService.applyPlayerVsCreature(world, p, foe, false);
        assertFalse(foe.alive());
    }

    /** The companions think in the session tick, which a test runs by itself. */
    private void settle() {
        for (int i = 0; i < 5; i++) {
            CompanionBehavior.tick(world, p, 50);
            run(50);
        }
    }

    private boolean attackStopped(Creature foe) {
        if (!client.saw(Opcodes.SMSG_ATTACKSTOP)) {
            return false;
        }
        return Arrays.equals(CombatPackets.encodeAttackStop(p.guid, foe.guid, false),
                client.payload(Opcodes.SMSG_ATTACKSTOP));
    }

    private Creature attacker(int x) {
        return attacker(MONSTER, x);
    }

    private Creature attacker(int faction, int x) {
        Creature foe = npc(faction, x);
        world.onCreatureAttackedBySpell(p, foe, 1, 0);
        assertEquals(p.guid, foe.victim);
        return foe;
    }

    private boolean fightingOnTheWire() {
        return (client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
    }
}
