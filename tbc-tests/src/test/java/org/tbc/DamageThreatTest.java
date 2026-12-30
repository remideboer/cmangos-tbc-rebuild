package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.SpellThreats;
import org.tbc.world.spell.ThreatModifiers;
import org.tbc.world.world.Account;
import org.tbc.world.world.MeleeHitService;
import org.tbc.world.world.ThreatPullService;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-110: stance, buffs, talents and the spell itself set how much threat damage is worth. */
class DamageThreatTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account FRIEND = new Account(2, "FRIEND", new byte[40], 3, 1, "Win", "x86");
    private static final int BATTLE_STANCE = 2457;
    private static final int DEFENSIVE_STANCE = 71;
    private static final int RIGHTEOUS_FURY = 25780;
    private static final int SUNDER_ARMOR = 25225;
    private static final int HEROIC_STRIKE = 78;
    private static final int DEFIANCE = 12789;
    private static final int SMITE = 99_071;
    private static final int PAIN = 99_072;
    private static final int SHOUT = 99_073;
    private static final int TALENT = 99_074;
    private static final int PHYSICAL = 1;
    private static final int HOLY = 2;
    private static final int ALL = 127;

    private World world;
    private WowClientDouble client;
    private Player player;
    private Creature foe;

    @BeforeEach
    void setUp() {
        world = World.inMemory();
        aura(DEFENSIVE_STANCE, AuraEngine.SPELL_AURA_MOD_SHAPESHIFT, PHYSICAL, 0, 0, 18);
        world.spells.rules.noteDuration(DEFENSIVE_STANCE, 21);
        aura(RIGHTEOUS_FURY, AuraEngine.SPELL_AURA_MOD_THREAT, HOLY, 60, 1_800_000, HOLY);
        aura(SUNDER_ARMOR, AuraEngine.SPELL_AURA_MOD_RESISTANCE, PHYSICAL, -520, 30_000, 1);
        aura(SHOUT, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, PHYSICAL, 100, 120_000, 0);
        world.spells.catalog.putTemplate(SMITE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, HOLY, 0, 100, 100, 40f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(PAIN, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, HOLY, 0,
                50, 50, 40f, 0, 0, 0, 9_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0, 0);
    }

    @Test
    void theStanceOfAWarriorSetsTheThreatOfItsSwings() {
        enter(Player.CLASS_WARRIOR);
        assertEquals(0.8f, threatPerSwing(), 0.001f, "Battle Stance after login");
        cast(DEFENSIVE_STANCE, player);
        assertEquals(1.3f, threatPerSwing(), 0.001f, "Defensive Stance");
        cast(BATTLE_STANCE, player);
        assertEquals(BATTLE_STANCE, client.valuesField(player.guid, UpdateFields.UNIT_FIELD_AURA));
        assertEquals(0.8f, threatPerSwing(), 0.001f);
    }

    /** A second stance icon would stay, and the character would come back in the wrong stance. */
    @Test
    void aNewStanceReplacesTheOldOne() {
        enter(Player.CLASS_WARRIOR);
        client.clear();
        cast(DEFENSIVE_STANCE, player);
        assertEquals(List.of(DEFENSIVE_STANCE), player.auras.stream().map(Unit.Aura::spellId).toList());
        assertEquals(DEFENSIVE_STANCE, client.valuesField(player.guid, UpdateFields.UNIT_FIELD_AURA), "one icon");
        assertEquals(18, client.valuesField(player.guid, UpdateFields.UNIT_FIELD_BYTES_2) >>> 24,
                "the client draws the stance and its action bar from this byte");
        run(35_000);
        assertEquals(18, player.shapeshiftForm(), "it does not run out");
        client.logout(world);
        client.connect(ACC);
        client.login(world, player.guid);
        player = client.session().player();
        assertEquals(18, player.shapeshiftForm());
    }

    /** What the player sees: with equal damage the enemy leaves the warrior in Battle Stance, not the one in Defensive. */
    @Test
    void theEnemyLeavesATankInTheWrongStance() {
        enter(Player.CLASS_WARRIOR);
        Player rival = other(Player.CLASS_PALADIN);
        cast(DEFENSIVE_STANCE, player);
        smite(player);
        rivalHits(rival);
        assertEquals(player.guid, foe.victim, "130 against 100");
        cast(BATTLE_STANCE, player);
        foe.threatManager.reset();
        smite(player);
        rivalHits(rival);
        assertEquals(rival.guid, foe.victim, "80 against 100");
    }

    @Test
    void righteousFuryCountsForHolyDamageOnly() {
        enter(Player.CLASS_PALADIN);
        assertEquals(1f, threatPerSwing(), 0.001f);
        cast(RIGHTEOUS_FURY, player);
        assertEquals(1f, threatPerSwing(), 0.001f, "a swing is physical");
        assertEquals(160f, raisedBy(() -> smite(player)), 0.01f);
        cast(PAIN, foe);
        assertEquals(80f, raisedBy(() -> run(3_100)), 0.01f, "a tick of 50");
    }

    @Test
    void sunderArmorRaisesThreatWithoutDamageAndStartsTheFight() {
        enter(Player.CLASS_WARRIOR);
        cast(DEFENSIVE_STANCE, player);
        world.spells.rules.threats.put(SUNDER_ARMOR, new SpellThreats.Row(300, 1f, 0f));
        int health = foe.health();
        assertFalse(foe.inCombat);
        cast(SUNDER_ARMOR, foe);
        assertEquals(health, foe.health());
        assertEquals(390f, foe.threatManager.threatOf(player), 0.01f);
        assertTrue(foe.inCombat);
        assertEquals(player.guid, foe.victim);
    }

    @Test
    void heroicStrikeAddsItsOwnThreatToTheSwing() {
        enter(Player.CLASS_WARRIOR);
        cast(DEFENSIVE_STANCE, player);
        world.spells.rules.threats.put(HEROIC_STRIKE, new SpellThreats.Row(100, 1f, 0f));
        player.setInt(UpdateFields.UNIT_FIELD_POWER2, 1_000);
        player.nextSwing.queueNextMeleeSpell(HEROIC_STRIKE, 0, 0);
        int before = foe.health();
        float raised = raisedBy(() -> MeleeHitService.applyPlayerVsCreature(world, player, foe, false));
        assertEquals((before - foe.health() + 100) * 1.3f, raised, 0.05f);
        assertEquals(1.3f, threatPerSwing(), 0.001f, "the next swing is a plain one");
    }

    /** TP-SL34-308: a plain swing gives rage, Heroic Strike does not. */
    @Test
    void heroicStrikeGivesNoRageOfItsOwn() {
        enter(Player.CLASS_WARRIOR);
        player.setInt(UpdateFields.UNIT_FIELD_POWER2, 500);
        MeleeHitService.applyPlayerVsCreature(world, player, foe, false);
        assertTrue(player.power() > 500);

        player.setInt(UpdateFields.UNIT_FIELD_POWER2, 500);
        player.nextSwing.queueNextMeleeSpell(HEROIC_STRIKE, 0, 0);
        MeleeHitService.applyPlayerVsCreature(world, player, foe, false);
        assertTrue(player.power() <= 500, "at most its cost");
    }

    @Test
    void theSpellSetsItsOwnShare() {
        enter(Player.CLASS_PALADIN);
        world.spells.rules.threats.put(SMITE, new SpellThreats.Row(0, 2f, 0f));
        assertEquals(200f, raisedBy(() -> smite(player)), 0.01f, "Searing Pain and the like");
        world.spells.rules.threats.put(SMITE, new SpellThreats.Row(10, 1f, 0f));
        assertEquals(110f, raisedBy(() -> smite(player)), 0.01f);
        world.spells.rules.threats.putHarmless(SMITE);
        assertEquals(0f, raisedBy(() -> smite(player)), 0.01f, "SPELL_ATTR_EX_NO_THREAT");
    }

    @Test
    void aKnownTalentCountsForTheSpellsItNames() {
        enter(Player.CLASS_PALADIN);
        int priest = 6;
        world.spells.rules.put(SMITE, new SpellRules.Row(priest, 0x80L, 0, 1f, 0f, 1, 0));
        world.spells.rules.threatModifiers.putPassive(TALENT,
                List.of(ThreatModifiers.Effect.spellPercent(-20, priest, 0x80L)));
        assertEquals(100f, raisedBy(() -> smite(player)), 0.01f, "not learned");
        player.spells.add(TALENT);
        assertEquals(80f, raisedBy(() -> smite(player)), 0.01f);
        assertEquals(1f, threatPerSwing(), 0.001f, "not for a swing");
        world.spells.rules.threatModifiers.putPassive(TALENT,
                List.of(ThreatModifiers.Effect.spellPercent(-20, priest, 0x100L)));
        assertEquals(100f, raisedBy(() -> smite(player)), 0.01f, "another spell of the priest");
        world.spells.rules.threatModifiers.putPassive(TALENT, List.of(ThreatModifiers.Effect.percent(-10, HOLY)));
        assertEquals(90f, raisedBy(() -> smite(player)), 0.01f);
        assertEquals(1f, threatPerSwing(), 0.001f);
    }

    @Test
    void battleShoutIsSharedByTheEnemiesThatHateTheWarrior() {
        enter(Player.CLASS_WARRIOR);
        world.spells.rules.threats.put(SHOUT, new SpellThreats.Row(70, 1f, 0f));
        cast(SHOUT, player);
        assertFalse(foe.threatManager.contains(player.guid), "outside a fight it raises nothing");
        smite(player);
        assertEquals(56f, raisedBy(() -> cast(SHOUT, player)), 0.01f, "70 in Battle Stance");
    }

    /** The body fights as a creature, but with the stance and the talents of the character it stands for. */
    @Test
    void aTankCompanionKeepsTheStanceItLoggedOutWith() {
        enter(Player.CLASS_PALADIN);
        Player alt = world.characters.create(ACC.id(), "Bulwark", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        world.spells.apply(alt, alt, world.spells.catalog.info(DEFENSIVE_STANCE), 0L);
        world.characters.save(alt);
        Creature body = summon("Bulwark");
        assertEquals(1.3f, threatPerSwing(body), 0.001f);

        world.spells.rules.threatModifiers.putPassive(DEFIANCE, List.of(ThreatModifiers.Effect.percent(15, ALL)));
        body.representedCharacter.spells.add(DEFIANCE);
        assertEquals(1.3f * 1.15f, threatPerSwing(body), 0.001f, "Defiance");
        world.spells.apply(body, body, world.spells.catalog.info(BATTLE_STANCE), 0L);
        body.representedCharacter.spells.remove((Integer) DEFIANCE);
        assertEquals(0.8f, threatPerSwing(body), 0.001f);
    }

    @Test
    void aPaladinCompanionKeepsRighteousFuryForItsSpells() {
        enter(Player.CLASS_WARRIOR);
        Player alt = world.characters.create(ACC.id(), "Fury", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SMITE);
        alt.actionButtons[0] = SMITE;
        world.spells.apply(alt, alt, world.spells.catalog.info(RIGHTEOUS_FURY), world.nowMs());
        world.characters.save(alt);
        Creature body = summon("Fury");
        assertEquals(1f, threatPerSwing(body), 0.001f);
        player.pet.victim = foe.guid;
        int before = foe.health();
        float raised = raisedBy(body, () -> {
            for (int i = 0; i < 40 && foe.health() == before; i++) {
                CompanionBehavior.tick(world, player, 50);
            }
        });
        assertEquals(100, before - foe.health(), "the spell, not a swing");
        assertEquals(160f, raised, 0.01f);
    }

    private Creature summon(String name) {
        world.companions.summon(world, player, name);
        world.companions.setRole(player, 0, CompanionRole.TANK);
        Creature body = player.companion.worldBody();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        return body;
    }

    /** Threat per point of damage of one swing. */
    private float threatPerSwing() {
        int before = foe.health();
        float raised = raisedBy(() -> MeleeHitService.applyPlayerVsCreature(world, player, foe, false));
        return raised / (before - foe.health());
    }

    private float threatPerSwing(Creature body) {
        body.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 50f);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 50f);
        body.meleeCooldownMs = 0;
        int before = foe.health();
        float raised = raisedBy(body, () -> ThreatPullService.companionAssistMelee(world, player, body, foe));
        assertTrue(foe.health() < before, "hit");
        return raised / (before - foe.health());
    }

    private float raisedBy(Runnable action) {
        return raisedBy(player, action);
    }

    private float raisedBy(Unit dealer, Runnable action) {
        float before = foe.threatManager.threatOf(dealer);
        action.run();
        return foe.threatManager.threatOf(dealer) - before;
    }

    private void smite(Player by) {
        by.spells.add(SMITE);
        cast(SMITE, foe);
    }

    private void rivalHits(Player rival) {
        world.combat.setInCombatWith(rival, foe);
        world.onCreatureAttackedBySpell(rival, foe, 100, 0);
    }

    private void cast(int spell, Unit target) {
        if (!player.spells.contains(spell)) {
            player.spells.add(spell);
        }
        player.cooldowns.resetGcd(133);
        client.castSpell(world, spell, 1, target.guid);
    }

    private void aura(int id, int aura, int school, int amount, int durationMs, int misc) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, school, 0, amount, amount, 5f, 0, 0, 0,
                durationMs, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    private void enter(int clazz) {
        client = new WowClientDouble();
        player = login(client, ACC, "Tank", clazz);
        foe = new Creature();
        foe.guid = 0xF130_0000_0000_4242L;
        foe.applyTemplate(474, "Rogue Wizard", 1, 14, 50_000, 5);
        foe.relocate(player.x + 2, player.y, player.z, 0f);
        world.mapOf(player).add(foe);
    }

    private Player other(int clazz) {
        return login(new WowClientDouble(), FRIEND, "Rival", clazz);
    }

    private Player login(WowClientDouble c, Account account, String name, int clazz) {
        c.connect(account);
        c.login(world, world.characters.create(account.id(), name, 1, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        Player p = c.session().player();
        float x = p.x;
        p.relocate(x + 2_000, p.y, p.z, 0f);
        world.mapOf(p).reindex(p, x, p.y);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5_000);
        p.setHealth(5_000);
        return p;
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
        }
    }
}
