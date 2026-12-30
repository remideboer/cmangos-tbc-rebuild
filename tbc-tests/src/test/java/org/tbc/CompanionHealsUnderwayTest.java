package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Healers that see what the others are casting. docs/features/companion-heals-underway.md. */
class CompanionHealsUnderwayTest extends NpcScriptFixture {
    private static final int SINGLE = 75_111;
    private static final int PRAYER = 75_112;
    private static final int GROUP = 20;
    private static final int HEAL = 500;
    private static final int COST = 50;
    private static final int CAST_MS = 2_000;
    private static final int POWER = 1_000;
    private static final int FULL = 2_000;
    /** One heal leaves a scratch. */
    private static final int LIGHT = 1_400;
    /** Two heals do not close it. */
    private static final int HEAVY = 700;

    /** A companion regains some health by itself. */
    private static final int REGENERATED = 20;

    private Creature foe;

    @BeforeEach
    void spells() {
        heal(SINGLE, 40f);
        heal(PRAYER, 0f);
        world.spells.rules.area.put(PRAYER, new AreaTargets.Row(new int[] {GROUP, 0, 0}, new int[3],
                new float[] {30f, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
        world.spells.rules.auraTargets.put(PRAYER, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_HEAL, 0, 0}, new int[] {GROUP, 0, 0}, new int[3]));
        foe = npc(MONSTER, 6);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        health(p, FULL);
    }

    @Test
    @DisplayName("TP-SL34-1101: one healer closes a light wound, the other saves its mana")
    void oneHealIsEnoughForALightWound() {
        Companion first = summon("Helpera", SINGLE);
        Companion second = summon("Helperb", SINGLE);
        health(p, LIGHT);
        fight(CAST_MS + 300);
        assertEquals(LIGHT + HEAL, p.health());
        assertEquals(POWER - COST, mana(first));
        assertEquals(POWER, mana(second));
    }

    @Test
    @DisplayName("TP-SL34-1101: two healers work on a heavy wound together")
    void aHeavyWoundGetsBoth() {
        summon("Helpera", SINGLE);
        summon("Helperb", SINGLE);
        health(p, HEAVY);
        fight(CAST_MS + 300);
        assertEquals(HEAVY + 2 * HEAL, p.health());
    }

    @Test
    @DisplayName("TP-SL34-1102: the second healer helps another friend")
    void theSecondHealerHelpsAnotherFriend() {
        summon("Helpera", SINGLE);
        summon("Helperb", SINGLE);
        Creature friend = summon("Friend").worldBody();
        health(p, LIGHT);
        health(friend, LIGHT);
        fight(CAST_MS + 300);
        assertEquals(LIGHT + HEAL, p.health());
        assertEquals(LIGHT + HEAL, friend.health(), REGENERATED);
    }

    @Test
    @DisplayName("TP-SL34-1103: a healer takes over when the cast of the other one ends")
    void anInterruptedHealNoLongerCounts() {
        Companion first = summon("Helpera", SINGLE);
        Companion second = summon("Helperb", SINGLE);
        health(p, LIGHT);
        fight(300);
        assertTrue(first.isCasting());
        assertFalse(second.isCasting());
        first.worldBody().setHealth(0);
        fight(300);
        assertTrue(second.isCasting());
    }

    @Test
    @DisplayName("TP-SL34-1104: a companion does not cast over the heal of the player")
    void theHealOfThePlayerCounts() {
        Companion helper = summon("Helpera", SINGLE);
        p.spells.add(SINGLE);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, POWER);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, POWER);
        health(p, LIGHT);
        client.castSpell(world, SINGLE, 1, p.guid);
        assertTrue(p.castBar);
        fight(CAST_MS - 300);
        assertFalse(helper.isCasting());
        assertEquals(POWER, mana(helper));
    }

    @Test
    @DisplayName("TP-SL34-1105: a group heal underway counts for everyone it reaches")
    void aGroupHealCountsForEveryone() {
        Companion first = summon("Helpera", PRAYER);
        Companion second = summon("Helperb", SINGLE);
        health(p, LIGHT);
        health(first.worldBody(), LIGHT);
        fight(CAST_MS + 300);
        assertEquals(LIGHT + HEAL, p.health());
        assertEquals(LIGHT + HEAL, first.worldBody().health(), REGENERATED);
        assertEquals(POWER, mana(second));
    }

    @Test
    @DisplayName("TP-SL34-1106: the healer with the most mana left closes the wound, whichever was summoned first")
    void theHealerWithTheMostManaGoesFirst() {
        Companion first = summon("Helpera", SINGLE);
        Companion second = summon("Helperb", SINGLE);
        first.snapshot().setInt(UpdateFields.UNIT_FIELD_POWER1, POWER / 2);
        health(p, LIGHT);
        fight(300);
        assertFalse(first.isCasting());
        assertTrue(second.isCasting());
    }

    @Test
    @DisplayName("TP-SL34-1107: over a long fight the healers spend the same")
    void healersShareTheWork() {
        Companion first = summon("Helpera", SINGLE);
        Companion second = summon("Helperb", SINGLE);
        for (int wound = 0; wound < 6; wound++) {
            health(p, LIGHT);
            // Long enough for the cooldown of the heal: both healers can take every wound.
            fight(CAST_MS + 6_000);
        }
        assertEquals(POWER - 3 * COST, mana(first));
        assertEquals(POWER - 3 * COST, mana(second));
    }

    private void fight(int ms) {
        world.engage(foe, p);
        for (int t = 0; t < ms; t += 100) {
            run(100);
            CompanionBehavior.tick(world, p, 100);
        }
    }

    private static int mana(Companion c) {
        return c.snapshot().getInt(UpdateFields.UNIT_FIELD_POWER1);
    }

    private static void health(Unit unit, int now) {
        unit.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, FULL);
        unit.setHealth(now);
    }

    private Companion summon(String name, int... spells) {
        Player alt = world.characters.create(client.session().account().id(), name, 1, Player.CLASS_WARRIOR, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        for (int i = 0; i < spells.length; i++) {
            alt.spells.add(spells[i]);
            alt.actionButtons[i] = spells[i];
        }
        world.characters.save(alt);
        int slot = p.companions[0] == null ? 0 : p.companions[1] == null ? 1 : 2;
        world.companions.summon(world, p, name);
        Companion c = p.companions[slot];
        c.setRole(CompanionRole.HEALER);
        Creature body = c.worldBody();
        body.relocate(p.x - 10f - slot * 3f, p.y, p.z, 0f);
        for (Unit u : new Unit[] {body, c.snapshot()}) {
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, POWER);
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, POWER);
        }
        health(body, FULL);
        body.meleeCooldownMs = 600_000;
        body.offhandCooldownMs = 600_000;
        for (int i = 3; i < 7; i++) {
            int known = c.pet().actionBar[i] & 0xFFFFFF;
            boolean wanted = IntStream.of(spells).anyMatch(s -> s == known);
            c.pet().actionBar[i] = wanted ? known | PetHandler.ACT_ENABLED << 24 : 0;
        }
        return c;
    }

    private void heal(int id, float range) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_HEAL, 0, 2, COST, HEAL, HEAL,
                range, CAST_MS, 0, 5_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }
}
