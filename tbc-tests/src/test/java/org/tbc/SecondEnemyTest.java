package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.MeleeHitService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-142: a kill ends the fight only when nobody else is after the player. */
class SecondEnemyTest extends NpcScriptFixture {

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

    private Creature attacker(int x) {
        Creature foe = npc(MONSTER, x);
        world.onCreatureAttackedBySpell(p, foe, 1, 0);
        assertEquals(p.guid, foe.victim);
        return foe;
    }

    private boolean fightingOnTheWire() {
        return (client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
    }
}
