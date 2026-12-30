package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellThreats;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-109: a heal raises threat on the enemies that hate the healed unit, for half of what it really gained. */
class HealThreatTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account FRIEND = new Account(2, "FRIEND", new byte[40], 3, 1, "Win", "x86");
    private static final int HEAL = 99_061;
    private static final int RENEW = 99_062;
    private static final int MAX = 2_000;

    private World world;
    private WowClientDouble client;
    private Player healer;
    private Player tank;
    private Creature near;
    private Creature other;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        healer = enter(client, ACC, "Healer");
        tank = enter(new WowClientDouble(), FRIEND, "Tank");
        near = foe(0x4242L, 3);
        other = foe(0x4243L, 4);
        world.spells.catalog.putTemplate(HEAL, SpellEngine.EFFECT_HEAL, 0, 2, 0, 400, 400, 40f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(RENEW, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 2, 0,
                100, 100, 40f, 0, 0, 0, 9_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 3_000, 0, 0);
    }

    @Test
    void theEnemiesOfTheHealedShareHalfOfTheHeal() {
        hates(near, tank, 1_000);
        hates(other, tank, 1_000);
        tank.setHealth(500);
        heal(HEAL, tank);
        assertEquals(100f, near.threatManager.threatOf(healer), 0.01f);
        assertEquals(100f, other.threatManager.threatOf(healer), 0.01f);
        assertEquals(tank.guid, near.victim, "the tank keeps it");
        assertTrue(healer.inCombat);
    }

    @Test
    void onlyHealthThatWasReallyGainedCounts() {
        hates(near, tank, 1_000);
        tank.setHealth(MAX - 40);
        heal(HEAL, tank);
        assertEquals(20f, near.threatManager.threatOf(healer), 0.01f);
        heal(HEAL, tank);
        assertEquals(20f, near.threatManager.threatOf(healer), 0.01f, "overhealing is free");
    }

    @Test
    void anEnemyWithoutAGrudgeAgainstTheHealedStaysOut() {
        hates(near, tank, 1_000);
        tank.setHealth(500);
        heal(HEAL, tank);
        assertFalse(other.threatManager.contains(healer.guid));
        assertFalse(other.inCombat);
        assertEquals(200f, near.threatManager.threatOf(healer), 0.01f);
    }

    @Test
    void outsideAFightAHealRaisesNothing() {
        tank.setHealth(500);
        heal(HEAL, tank);
        assertFalse(healer.inCombat);
        assertFalse(near.threatManager.contains(healer.guid));
    }

    /** Heal aggro: the enemy walked up to the tank, but nobody has hit it yet. */
    @Test
    void healingTheTankTooEarlyTurnsTheEnemyToTheHealer() {
        world.engage(near, tank);
        run(200);
        tank.setHealth(500);
        client.clear();
        heal(HEAL, tank);
        assertEquals(healer.guid, near.victim);
        assertTrue(near.threatManager.contains(tank.guid));
        run(300);
        assertEquals((int) healer.guid, client.valuesField(near.guid, UpdateFields.UNIT_FIELD_TARGET));
        near.threatManager.add(tank, 1_000f);
        assertEquals(tank.guid, near.threatManager.nextVictim(near, tank), "the tank can take it back");
    }

    @Test
    void theSpellAndTheHealerSetHowMuchThreatAHealIsWorth() {
        hates(near, tank, 5_000);
        world.spells.rules.threats.put(HEAL, new SpellThreats.Row(0, 0.5f, 0f));
        tank.setHealth(500);
        heal(HEAL, tank);
        assertEquals(100f, near.threatManager.threatOf(healer), 0.01f, "spell_threat: paladin heals count half");
        healer.threatMods.applyThreatPercentMod(1, -20, true);
        heal(HEAL, tank);
        assertEquals(180f, near.threatManager.threatOf(healer), 0.01f, "Blessing of Salvation and the like");
        world.spells.rules.healThreat.putSilent(HEAL);
        heal(HEAL, tank);
        assertEquals(180f, near.threatManager.threatOf(healer), 0.01f, "SPELL_ATTR_EX_NO_THREAT");
    }

    @Test
    void aStunnedEnemyDoesNotNoticeTheHeal() {
        hates(near, tank, 1_000);
        near.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                near.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_STUNNED);
        tank.setHealth(500);
        heal(HEAL, tank);
        assertFalse(near.threatManager.contains(healer.guid));
    }

    @Test
    void everyTickOfAHealOverTimeCountsWhileTheHealerFights() {
        hates(near, tank, 5_000);
        tank.setHealth(500);
        heal(RENEW, tank);
        run(3_200);
        assertEquals(0f, near.threatManager.threatOf(healer), 0.01f, "the healer is not in the fight");
        hates(near, healer, 1);
        run(3_000);
        assertEquals(51f, near.threatManager.threatOf(healer), 0.01f);
    }

    @Test
    void healingYourselfCountsToo() {
        hates(near, healer, 10);
        healer.setHealth(500);
        heal(HEAL, healer);
        assertEquals(210f, near.threatManager.threatOf(healer), 0.01f);
    }

    /** The body of the companion hates and is hated, as with its damage; the owner only joins the list. */
    @Test
    void aHealingCompanionGetsTheThreatItself() {
        Player owner = companion();
        Creature body = owner.companion.worldBody();
        hates(near, owner, 1_000);
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.health() > 40, "healed");
        float gained = owner.health() - 40;
        assertEquals(gained / 2, near.threatManager.threatOf(body), 0.01f);
        assertEquals(1_000f, near.threatManager.threatOf(owner), 0.01f);
        assertEquals(owner.guid, near.victim);
    }

    @Test
    void aSettingKeepsHealingCompanionsUnnoticed(@TempDir Path dir) throws Exception {
        Path file = Files.writeString(dir.resolve("mangosd.conf"), "Companion.HealThreat = 0\n");
        world = new World(Conf.load(file, null), null, null, null);
        client = new WowClientDouble();
        healer = enter(client, ACC, "Healer");
        near = foe(0x4242L, 3);
        Player owner = companion();
        hates(near, owner, 1_000);
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.health() > 40, "healed");
        assertFalse(near.threatManager.contains(owner.companion.worldBody().guid));
        owner.setHealth(100);
        world.spells.catalog.putTemplate(HEAL, SpellEngine.EFFECT_HEAL, 0, 2, 0, 50, 50, 40f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        heal(HEAL, owner);
        assertEquals(1_025f, near.threatManager.threatOf(owner), 0.01f, "the player still raises threat");
    }

    @Test
    void healingACompanionCountsForThePlayer() {
        Player owner = companion();
        Creature body = owner.companion.worldBody();
        near.threatManager.add(body, 1_000f, owner);
        near.inCombat = true;
        near.victim = body.guid;
        body.setHealth(50);
        heal(HEAL, body);
        assertEquals(75f, near.threatManager.threatOf(owner), 0.01f);
        assertEquals(body.guid, near.victim);
    }

    /** {@code healer} with a second character of the account as a healing companion. */
    private Player companion() {
        SpellInfo hl = world.spells.catalog.info(SpellEngine.HOLY_LIGHT);
        world.spells.catalog.putTemplate(SpellEngine.HOLY_LIGHT, hl.effect(), hl.aura(), hl.school(), hl.mana(),
                hl.minDmg(), hl.maxDmg(), hl.maxRange(), 0, hl.gcdMs(), 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Player alt = world.characters.create(ACC.id(), "Helper", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2_000);
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2_000);
        world.characters.save(alt);
        world.companions.summon(world, healer, "Helper");
        world.companions.setRole(healer, 0, CompanionRole.HEALER);
        for (Unit u : new Unit[] {healer.companion.worldBody(), healer.companion.snapshot()}) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
            u.setHealth(200);
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2_000);
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, 2_000);
        }
        healer.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        healer.setHealth(40);
        return healer;
    }

    private Player enter(WowClientDouble c, Account account, String name) {
        c.connect(account);
        c.login(world, world.characters.create(account.id(), name, 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        Player p = c.session().player();
        float x = p.x;
        p.relocate(x + 2_000, p.y, p.z, p.o);
        world.mapOf(p).reindex(p, x, p.y);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, MAX);
        p.setHealth(MAX);
        return p;
    }

    private Creature foe(long id, float distance) {
        Creature c = new Creature();
        c.guid = 0xF130_0000_0000_0000L | id;
        c.applyTemplate(474, "Rogue Wizard", 1, 14, 5_000, 5);
        c.relocate(healer.x + distance, healer.y, healer.z, 0f);
        world.mapOf(healer).add(c);
        return c;
    }

    private void hates(Creature c, Player p, float threat) {
        if (!c.inCombat) {
            world.engage(c, p);
        }
        world.combat.setInCombatWith(p, c);
        c.threatManager.add(p, threat);
    }

    private void heal(int spell, Unit target) {
        healer.spells.add(spell);
        healer.cooldowns.resetGcd(133);
        client.castSpell(world, spell, 1, target.guid);
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
            client.session().tick(world, 100);
        }
    }
}
