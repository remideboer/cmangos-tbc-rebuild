package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.GroundAreas;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A healer with an enemy after it goes to the tank. docs/features/companion-healer-with-aggro.md. */
class CompanionHealerAggroTest extends NpcScriptFixture {
    private static final int BIG_HEAL = 75_161;
    private static final int QUICK_HEAL = 75_162;
    private static final int FADE = 75_163;
    private static final int TAUNT = 75_164;
    private static final int RIGHTEOUS_DEFENSE = 31_789;
    private static final int RIGHTEOUS_DEFENSE_TAUNT = 31_790;
    private static final int FULL = 20_000;
    private static final int POWER = 100_000;
    private static final int FADES = 5_000;
    private static final int HATE = 3_000;

    private Creature boss;
    private Creature hunter;

    @BeforeEach
    void fight() {
        world.addSession(client.session());
        template(BIG_HEAL, SpellEngine.EFFECT_HEAL, 0, 2_000, 40f, 3_000, 0, 0);
        template(QUICK_HEAL, SpellEngine.EFFECT_HEAL, 0, 1_000, 40f, 1_500, 0, 0);
        template(FADE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_TOTAL_THREAT, -FADES, 0f, 0, 10_000, 30_000);
        template(TAUNT, SpellEngine.EFFECT_ATTACK_ME, 0, 0, 5f, 0, 0, 10_000);
        template(RIGHTEOUS_DEFENSE, SpellEngine.EFFECT_DUMMY, 0, 0, 40f, 0, 0, 15_000);
        template(RIGHTEOUS_DEFENSE_TAUNT, SpellEngine.EFFECT_ATTACK_ME, 0, 0, 100f, 0, 0, 0);
    }

    @Test
    @DisplayName("TP-SL34-1176: it fades first, and the enemy turns to the player again")
    void itFadesFirst() {
        Companion healer = attackedHealer(FADE, QUICK_HEAL);
        float x = healer.worldBody().x;
        run(200);
        assertEquals(1, casts(healer.worldBody(), FADE), "seen by the client");
        assertEquals(x, healer.worldBody().x, 2f);
        assertEquals(0f, hunter.threatManager.threatOf(healer.worldBody()), 1f);
        hunter.threatManager.add(p, 100f);
        world.pullOrRetarget(p, hunter, p);
        assertEquals(p.guid, hunter.victim);
        run(12_000);
        assertTrue(hunter.threatManager.threatOf(healer.worldBody()) >= HATE, "Fade is over");
    }

    @Test
    @DisplayName("TP-SL34-1176: a player who fades gets the threat back when it ends")
    void aPlayerFadesForAWhile() {
        boss = foe(3f);
        hit(boss);
        boss.threatManager.add(p, HATE);
        float before = boss.threatManager.threatOf(p);
        p.spells.add(FADE);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, POWER);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, POWER);
        client.castSpell(world, FADE, 1, 0);
        run(200);
        assertEquals(0f, boss.threatManager.threatOf(p), 1f);
        run(12_000);
        assertTrue(boss.threatManager.threatOf(p) >= before, "Fade is over");
    }

    @Test
    @DisplayName("TP-SL34-1177: it runs to the tank with the enemy behind it, out of reach of the others, and waits there")
    void itRunsToTheTank() {
        Companion healer = attackedHealer(QUICK_HEAL);
        run(8_000);
        Creature body = healer.worldBody();
        assertBesideTheTank(body);
        float x = body.x;
        float y = body.y;
        for (int i = 0; i < 100; i++) {
            run(100);
            assertEquals(0, Math.hypot(body.x - x, body.y - y), 0.1, "no running up and down");
        }
    }

    @Test
    @DisplayName("TP-SL34-1177: not to the nearest place when another enemy can strike there")
    void itStaysOutOfReachOfTheOthers() {
        Companion healer = attackedHealer(QUICK_HEAL);
        Creature archer = foe(0f);
        world.engage(archer, p);
        archer.threatManager.add(p, 10_000_000f);
        for (int i = 0; i < 80; i++) {
            archer.motion.moveIdle();
            archer.relocate(p.x - 14f, p.y, p.z, 0f);
            run(100);
        }
        Creature body = healer.worldBody();
        assertBesideTheTank(body);
        assertTrue(body.distance2d(archer) >= 9.5, "from the archer: " + body.distance2d(archer));
    }

    @Test
    @DisplayName("TP-SL34-1178: it stays out of burning ground, also when that comes later")
    void itAvoidsBurningGround() {
        Companion healer = attackedHealer(QUICK_HEAL);
        run(8_000);
        Creature body = healer.worldBody();
        float x = body.x;
        float y = body.y;
        int patch = 75_165;
        template(patch, SpellEngine.EFFECT_PERSISTENT_AREA_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 1, 100f, 0, 60_000, 0);
        world.spells.rules.ground.put(patch, new GroundAreas.Row(new float[] {6f, 0f, 0f}, true, false));
        boss.relocate(x, y, boss.z, 0f);
        CreatureCasts.area(world, map, boss, body, world.spells.catalog.info(patch), SpellCastTargets.unit(body.guid));
        boss.relocate(p.x + 3f, p.y, p.z, 0f);
        run(8_000);
        assertTrue(Math.hypot(body.x - x, body.y - y) > 6, "it left the patch");
        assertBesideTheTank(body);
    }

    @Test
    @DisplayName("TP-SL34-1179: without a tank it stays and heals, and runs at the brink of death")
    void withoutATankItIsAsBefore() {
        Companion healer = attackedHealer(BIG_HEAL);
        Creature body = healer.worldBody();
        p.setHealth(0);
        float x = body.x;
        run(3_000);
        assertEquals(x, body.x, 0.1f);
        body.setHealth(FULL / 10);
        run(200);
        assertTrue(Math.abs(body.x - x) > 5f, "it runs");
    }

    @Test
    @DisplayName("TP-SL34-1180: with a tank it does not run away from the group, not even at the brink of death")
    void withATankItStaysWithTheGroup() {
        Companion healer = attackedHealer(QUICK_HEAL);
        run(6_000);
        Creature body = healer.worldBody();
        body.setHealth(FULL / 10);
        run(500);
        assertBesideTheTank(body);
        run(6_000);
        assertTrue(body.health() > FULL / 10 + 1_000, "it heals itself: " + body.health());
        assertBesideTheTank(body);
    }

    @Test
    @DisplayName("TP-SL34-1181: with an enemy on it only quick heals, a big one when somebody is about to die")
    void onlyQuickHeals() {
        Companion big = attackedHealer(BIG_HEAL);
        hurt(p, FULL / 2);
        run(8_000);
        assertEquals(0, casts(big.worldBody(), BIG_HEAL));
        hurt(p, FULL / 4);
        run(12_000);
        assertTrue(casts(big.worldBody(), BIG_HEAL) > 0);
    }

    @Test
    @DisplayName("TP-SL34-1181: a quick heal goes on")
    void quickHealsGoOn() {
        Companion quick = attackedHealer(QUICK_HEAL);
        hurt(p, FULL / 2);
        run(8_000);
        assertTrue(casts(quick.worldBody(), QUICK_HEAL) > 0);
    }

    @Test
    @DisplayName("TP-SL34-1181: on the way it only stops for a friend who is about to die")
    void onTheWayItStopsForWhoIsDying() {
        Companion quick = attackedHealer(QUICK_HEAL);
        hurt(p, FULL / 2);
        run(1_000);
        assertEquals(0, casts(quick.worldBody(), QUICK_HEAL));
        assertTrue(quick.worldBody().distance2d(p) > 15f, "still on its way");
        hurt(p, FULL / 4);
        run(4_000);
        assertTrue(casts(quick.worldBody(), QUICK_HEAL) > 0);
    }

    @Test
    @DisplayName("TP-SL34-1182: the tank taunts the enemy off the healer, and then fights on")
    void theTankTaunts() {
        Companion healer = attackedHealer(QUICK_HEAL);
        Companion tank = summon("Helperb", TAUNT);
        tank.setRole(CompanionRole.TANK);
        run(6_000);
        assertTrue(casts(tank.worldBody(), TAUNT) > 0, "seen by the client");
        assertEquals(tank.worldBody().guid, hunter.victim);
        assertFalse(healer.worldBody().hasAura(FADE));
        run(3_000);
        assertEquals(boss.guid, tank.worldBody().victim);
    }

    @Test
    @DisplayName("TP-SL34-1182: it keeps the taunt for when it is needed")
    void theTauntIsKept() {
        boss = foe(20f);
        Companion tank = summon("Helperb", TAUNT);
        tank.setRole(CompanionRole.TANK);
        hit(boss);
        run(500);
        for (int i = 0; i < 40; i++) {
            boss.threatManager.add(tank.worldBody(), 1_000_000f);
            boss.victim = tank.worldBody().guid;
            run(100);
        }
        assertEquals(0, casts(tank.worldBody(), TAUNT));
    }

    @Test
    @DisplayName("TP-SL34-1183: a paladin uses Righteous Defense on the healer")
    void righteousDefense() {
        attackedHealer(QUICK_HEAL);
        Companion tank = summon("Helperb", RIGHTEOUS_DEFENSE);
        tank.setRole(CompanionRole.TANK);
        run(2_000);
        assertEquals(1, casts(tank.worldBody(), RIGHTEOUS_DEFENSE));
        assertEquals(tank.worldBody().guid, hunter.victim);
    }

    @Test
    @DisplayName("TP-SL34-1184: Stay goes first: it fades, but does not walk")
    void stayGoesFirst() {
        Companion healer = attackedHealer(FADE, QUICK_HEAL);
        healer.pet().commandState = 0;
        float x = healer.worldBody().x;
        run(4_000);
        assertEquals(1, casts(healer.worldBody(), FADE));
        assertEquals(x, healer.worldBody().x, 0.1f);
    }

    @Test
    @DisplayName("TP-SL34-1184: a passive healer does nothing of this, and neither does a passive tank")
    void passiveGoesFirst() {
        Companion healer = attackedHealer(FADE, QUICK_HEAL);
        Companion tank = summon("Helperb", TAUNT);
        tank.setRole(CompanionRole.TANK);
        healer.pet().reactState = 0;
        tank.pet().reactState = 0;
        run(4_000);
        assertEquals(0, casts(healer.worldBody(), FADE));
        assertEquals(0, casts(tank.worldBody(), TAUNT));
    }

    @Test
    @DisplayName("TP-SL34-1185: a companion with the role Tank is the tank, wherever the player stands")
    void theTankIsWhoHoldsTheEnemies() {
        boss = foe(60f);
        Companion healer = summon("Helpera", QUICK_HEAL);
        Creature tank = summon("Helperb").worldBody();
        p.companions[1].setRole(CompanionRole.TANK);
        hit(boss);
        tank.relocate(boss.x - 3f, boss.y, boss.z, 0f);
        run(300);
        hunt(healer);
        for (int i = 0; i < 100; i++) {
            boss.threatManager.add(tank, 1_000_000f);
            boss.victim = tank.guid;
            run(100);
        }
        double away = healer.worldBody().distance2d(tank);
        assertTrue(away > 7 && away < 21, "at " + away);
        assertTrue(healer.worldBody().distance2d(p) > 25);
    }

    private void assertBesideTheTank(Creature body) {
        double tank = body.distance2d(p);
        assertTrue(tank > 7 && tank < 16, "from the tank: " + tank);
        assertTrue(body.distance2d(boss) >= 9.5, "from the other enemy: " + body.distance2d(boss));
    }

    /** The player holds one enemy, and another one goes for the healer, 30 yards behind. */
    private Companion attackedHealer(int... spells) {
        boss = foe(3f);
        Companion healer = summon("Helpera", spells);
        hit(boss);
        world.engage(boss, p);
        boss.threatManager.add(p, 10_000_000f);
        run(300);
        healer.worldBody().motion.moveIdle();
        healer.worldBody().relocate(p.x - 30f, p.y, p.z, 0f);
        hunt(healer);
        hurt(p, FULL);
        client.clear();
        return healer;
    }

    private void hunt(Companion healer) {
        Creature body = healer.worldBody();
        hunter = foe(0f);
        hunter.relocate(body.x - 2f, body.y, body.z, 0f);
        world.engage(hunter, body);
        hunter.threatManager.add(body, HATE);
        hunter.victim = body.guid;
    }

    /** An enemy that hits softly and does not fall. */
    private Creature foe(float away) {
        Creature c = npc(MONSTER, away);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000_000);
        c.setHealth(1_000_000);
        return c;
    }

    private static void hurt(Unit unit, int now) {
        unit.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, FULL);
        unit.setHealth(now);
    }

    private Companion summon(String name, int... spells) {
        Player alt = world.characters.create(ACC.id(), name, 1, Player.CLASS_PRIEST, 0, 1, 1, 1, 1, 0, world.objectMgr);
        for (int i = 0; i < spells.length; i++) {
            alt.spells.add(spells[i]);
            alt.actionButtons[i] = spells[i];
        }
        world.characters.save(alt);
        int slot = (int) IntStream.range(0, p.companions.length).filter(i -> p.companions[i] != null).count();
        world.companions.summon(world, p, name);
        Companion c = p.companions[slot];
        c.setRole(CompanionRole.HEALER);
        for (Unit u : new Unit[] {c.worldBody(), c.snapshot()}) {
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, POWER);
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, POWER);
        }
        hurt(c.worldBody(), FULL);
        for (int i = 3; i < 7; i++) {
            int at = i - 3;
            c.pet().actionBar[i] = at < spells.length ? spells[at] | PetHandler.ACT_ENABLED << 24 : 0;
        }
        return c;
    }

    private void template(int id, int effect, int aura, int amount, float range, int castMs, int lastsMs, int recoveryMs) {
        world.spells.catalog.putTemplate(id, effect, aura, 2, 10, amount, amount, range, castMs, 0, recoveryMs, lastsMs, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0);
    }
}
