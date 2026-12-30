package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which heal a companion chooses by itself. */
class CompanionHealChoiceTest extends NpcScriptFixture {
    private static final int PRAYER = 75_101;
    private static final int SINGLE = 75_102;
    /** Holy Shock, rank 1, and the spell it heals with. */
    private static final int HOLY_SHOCK = 20473;
    private static final int HOLY_SHOCK_HEAL = 25914;
    private static final int HOLY_SHOCK_DAMAGE = 25912;
    private static final int GROUP = 20;
    private static final int HEAL = 300;
    private static final int COST = 50;
    private static final int CAST_MS = 500;
    private static final int POWER = 1_000;
    private static final int FULL = 2_000;
    private static final int WOUNDED = 1_400;
    private static final int IN_DANGER = 500;
    private static final float RADIUS = 30f;
    /** Within the radius of the prayer, but well outside melee. */
    private static final float AWAY = 15f;

    private Creature foe;
    private Creature body;

    @BeforeEach
    void spells() {
        heal(PRAYER, 0f, HEAL);
        world.spells.rules.area.put(PRAYER, new AreaTargets.Row(new int[] {GROUP, 0, 0}, new int[3],
                new float[] {RADIUS, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
        world.spells.rules.auraTargets.put(PRAYER, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_HEAL, 0, 0}, new int[] {GROUP, 0, 0}, new int[3]));
        heal(SINGLE, 40f, HEAL);
        heal(HOLY_SHOCK_HEAL, 40f, HEAL);
        world.spells.catalog.putTemplate(HOLY_SHOCK_DAMAGE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 2, 0, HEAL, HEAL, 20f, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(HOLY_SHOCK, SpellEngine.EFFECT_DUMMY, 0, 2, COST, 0, 0, 20f, 0, 0, 15_000, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        foe = npc(MONSTER, 6);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
    }

    @Test
    @DisplayName("TP-SL34-647: a group heal is for two wounded friends, wherever they stand in its reach")
    void aGroupHealReachesAWoundedFriendAcrossTheRoom() {
        summon(CompanionRole.HEALER, SINGLE, PRAYER);
        health(p, WOUNDED);
        health(body, WOUNDED);
        fight(300 + CAST_MS);
        assertEquals(1, casts(body, PRAYER));
        assertEquals(WOUNDED + HEAL, p.health());
        assertEquals(WOUNDED + HEAL, body.health());
    }

    @Test
    @DisplayName("TP-SL34-648: one wounded friend gets the heal for one")
    void oneWoundedFriendGetsTheHealForOne() {
        summon(CompanionRole.HEALER, SINGLE, PRAYER);
        health(p, WOUNDED);
        fight(300);
        assertEquals(0, casts(body, PRAYER));
        assertEquals(1, casts(body, SINGLE));
        assertEquals(WOUNDED + HEAL, p.health());
    }

    @Test
    @DisplayName("TP-SL34-648: a healer in danger goes before the group")
    void whoIsInDangerGoesBeforeTheGroup() {
        summon(CompanionRole.HEALER, SINGLE, PRAYER);
        health(p, WOUNDED);
        health(body, IN_DANGER);
        fight(300);
        assertEquals(0, casts(body, PRAYER));
        assertEquals(1, casts(body, SINGLE));
        assertEquals(IN_DANGER + HEAL, body.health());
    }

    @Test
    @DisplayName("TP-SL34-648: without another heal the group heal helps one friend as well")
    void withoutAnotherHealTheGroupHealHelpsOneFriend() {
        summon(CompanionRole.HEALER, PRAYER);
        health(p, WOUNDED);
        fight(300 + CAST_MS);
        assertEquals(1, casts(body, PRAYER));
        assertEquals(WOUNDED + HEAL, p.health());
    }

    @Test
    @DisplayName("TP-SL34-650: a player in danger goes before the lighter wounds of the companion")
    void aPlayerInDangerGoesFirst() {
        summon(CompanionRole.HEALER, SINGLE);
        health(p, IN_DANGER);
        health(body, WOUNDED);
        fight(300);
        assertEquals(IN_DANGER + HEAL, p.health());
        assertEquals(WOUNDED, body.health());
    }

    @Test
    @DisplayName("TP-SL34-649: a healing companion uses Holy Shock on a wounded friend in a fight")
    void holyShockHealsAFriendInAFight() {
        summon(CompanionRole.HEALER, HOLY_SHOCK);
        health(p, WOUNDED);
        fight(300);
        assertEquals(WOUNDED + HEAL, p.health());
        assertEquals(HEALTH, foe.health(), "it was not spent on the enemy");
    }

    @Test
    @DisplayName("TP-SL34-649: outside a fight Holy Shock is not worth its mana")
    void holyShockWaitsForAFight() {
        map.remove(foe);
        summon(CompanionRole.HEALER, HOLY_SHOCK);
        health(p, WOUNDED);
        for (int t = 0; t < 1_000; t += 100) {
            run(100);
            CompanionBehavior.tick(world, p, 100);
        }
        assertEquals(0, casts(body, HOLY_SHOCK));
        assertTrue(p.health() < FULL);
    }

    private static void health(Unit unit, int now) {
        unit.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, FULL);
        unit.setHealth(now);
    }

    private void fight(int ms) {
        world.engage(foe, p);
        for (int t = 0; t < ms; t += 100) {
            run(100);
            CompanionBehavior.tick(world, p, 100);
        }
    }

    private void summon(CompanionRole role, int... spells) {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_WARRIOR, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        for (int i = 0; i < spells.length; i++) {
            alt.spells.add(spells[i]);
            alt.actionButtons[i] = spells[i];
        }
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        p.companion.setRole(role);
        body = p.companion.worldBody();
        body.relocate(p.x - AWAY, p.y, p.z, 0f);
        for (Unit u : new Unit[] {body, p.companion.snapshot()}) {
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, POWER);
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, POWER);
        }
        health(p, FULL);
        health(body, FULL);
        body.meleeCooldownMs = 600_000;
        body.offhandCooldownMs = 600_000;
        for (int i = 3; i < 7; i++) {
            int known = p.pet.actionBar[i] & 0xFFFFFF;
            boolean wanted = IntStream.of(spells).anyMatch(s -> s == known);
            p.pet.actionBar[i] = wanted ? known | PetHandler.ACT_ENABLED << 24 : 0;
        }
        client.clear();
    }

    private void heal(int id, float range, int amount) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_HEAL, 0, 2, id == HOLY_SHOCK_HEAL ? 0 : COST, amount, amount,
                range, id == PRAYER ? CAST_MS : 0, 0, 5_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }
}
