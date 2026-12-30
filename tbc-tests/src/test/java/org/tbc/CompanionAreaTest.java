package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.GroundAreas;
import org.tbc.world.spell.SpellEngine;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-638 to 644: the area spells of a companion. */
class CompanionAreaTest extends NpcScriptFixture {
    private static final int BLAST = 75_001;
    private static final int STORM = 75_002;
    private static final int HAIL = 75_003;
    private static final int HOLY_GROUND = 75_004;
    private static final int PRAYER = 75_005;
    private static final int SHEEP = 75_006;
    /** Cleave, rank 1. */
    private static final int CLEAVE = 845;
    /** It attacks nobody, but can be attacked. */
    private static final int BYSTANDER = 98_001;
    private static final int DAMAGE = 40;
    private static final int HEAL = 300;
    private static final int COST = 50;
    private static final int POWER = 1_000;
    private static final int FOE = 6;
    private static final int AROUND = 22;
    private static final int THERE = 15;
    private static final int CHANNEL_DEST = 53;
    private static final int AT_DEST = 16;
    private static final int ON_PATCH = 28;
    private static final int GROUP = 20;
    private static final float RADIUS = 8f;

    private Creature near;
    private Creature beside;
    private Creature body;
    private Player snap;

    @BeforeEach
    void spells() {
        put(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE, 0f);
        area(BLAST, AROUND, THERE, 0);
        put(HAIL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE, 0f);
        area(HAIL, CHANNEL_DEST, AT_DEST, 0);
        aims(HAIL, CHANNEL_DEST);
        world.spells.catalog.putTemplate(STORM, SpellEngine.EFFECT_PERSISTENT_AREA_AURA, SpellEngine.SPELL_AURA_DUMMY, 16, COST,
                0, 0, 30f, 0, 0, 0, 4_000, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 0, 0, 0, 0, 0, 0, 0, HAIL, 0, 0, 0, 0, 1_000, 0);
        world.spells.rules.auraTargets.put(STORM, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_PERSISTENT_AREA_AURA, SpellEngine.EFFECT_APPLY_AURA, 0},
                new int[] {ON_PATCH, 1, 0}, new int[3]));
        world.spells.rules.ground.put(STORM, new GroundAreas.Row(new float[] {RADIUS, RADIUS, RADIUS}, false, false));
        world.spells.rules.noteChannel(STORM, 0x4);
        world.spells.catalog.putTemplate(HOLY_GROUND, SpellEngine.EFFECT_PERSISTENT_AREA_AURA,
                SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 2, COST, DAMAGE, DAMAGE, 0f, 0, 0, 0, 4_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000, 0, 0);
        world.spells.rules.ground.put(HOLY_GROUND, new GroundAreas.Row(new float[] {RADIUS, 0, 0}, true, false));
        put(PRAYER, SpellEngine.EFFECT_HEAL, 0, HEAL, 0f);
        area(PRAYER, GROUP, 0, 0);
        aims(PRAYER, GROUP);
        world.spells.catalog.putTemplate(CLEAVE, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 1, 0, DAMAGE, DAMAGE, 5f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        area(CLEAVE, FOE, 0, 2);
        spell(SHEEP, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CONFUSE, 0);
        world.spells.rules.breaks.putAlways(SHEEP);
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(BYSTANDER, BYSTANDER, 1),
                new FactionTemplate.GroupMasks(0, 0, 0),
                new FactionTemplate.FactionLists(new int[4], new int[4])));
        near = enemy(0);
        beside = enemy(3);
    }

    /** TP-SL34-638 */
    @Test
    void aBlastHitsEveryEnemyForTheThreatOfTheCompanionAndTheExperienceOfThePlayer() {
        summon(BLAST, false);
        world.engage(near, p);
        world.engage(beside, p);
        beside.setHealth(DAMAGE);
        int xp = p.getInt(UpdateFields.PLAYER_XP);
        order(BLAST, near.guid);
        fight(500);
        assertEquals(1, casts(body, BLAST));
        assertEquals(2, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertEquals(HEALTH - DAMAGE, near.health());
        assertTrue(near.threatManager.threatOf(body) > 0f);
        assertFalse(beside.alive());
        assertTrue(p.getInt(UpdateFields.PLAYER_XP) > xp, "for the one it was not aimed at too");
        assertEquals(POWER - COST, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_POWER1));
    }

    /** TP-SL34-639 */
    @Test
    void aStormKeepsFallingOnItsPatch() {
        summon(STORM, false);
        world.engage(near, p);
        world.engage(beside, p);
        order(STORM, near.guid);
        fight(1_500);
        assertEquals(HEALTH - DAMAGE, near.health());
        assertEquals(HEALTH - DAMAGE, beside.health());
        near.relocate(near.x + 4 * RADIUS, near.y, near.z, near.o);
        near.setInt(UpdateFields.UNIT_FIELD_FLAGS, near.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_STUNNED);
        fight(1_000);
        assertEquals(HEALTH - DAMAGE, near.health(), "out of the patch");
        assertEquals(HEALTH - 2 * DAMAGE, beside.health());
    }

    /** TP-SL34-640 */
    @Test
    void aCleaveHitsTheEnemyBesideTheTarget() {
        summon(CLEAVE, false);
        world.engage(near, p);
        world.engage(beside, p);
        body.meleeCooldownMs = 100;
        order(CLEAVE, near.guid);
        fight(2_500);
        assertEquals(1, casts(body, CLEAVE));
        assertTrue(near.health() < HEALTH);
        assertTrue(beside.health() < HEALTH);
        assertTrue(beside.threatManager.threatOf(body) > 0f);
    }

    /** TP-SL34-793 */
    @Test
    void theCombatLogNamesTheNeighbourThatACleaveCouldNotHurt() {
        summon(CLEAVE, false);
        world.engage(near, p);
        world.engage(beside, p);
        beside.immunities.applySchoolImmunity(0x7F, true);
        body.meleeCooldownMs = 100;
        order(CLEAVE, near.guid);
        fight(2_500);
        assertEquals(HEALTH, beside.health());
        assertEquals(SpellEngine.SPELL_MISS_IMMUNE, SpellGo.missed(client, CLEAVE, beside.guid));
    }

    /** TP-SL34-641 */
    @Test
    void aPrayerHealsTheWholeGroup() {
        summon(PRAYER, false);
        hurt(p);
        hurt(body);
        int mine = p.health();
        int its = body.health();
        order(PRAYER, p.guid);
        fight(200);
        assertEquals(mine + HEAL, p.health());
        assertEquals(its + HEAL, body.health());
        assertEquals(2, packets(Opcodes.SMSG_SPELLHEALLOG).size());
    }

    /** TP-SL34-642 */
    @Test
    void byItselfItWakesNobody() {
        summon(BLAST, true);
        beside.setFaction(BYSTANDER);
        world.engage(near, p);
        fight(2_000);
        assertEquals(0, casts(body, BLAST), "the other one does not fight");
        world.engage(beside, p);
        fight(300);
        assertEquals(1, casts(body, BLAST));
    }

    /** TP-SL34-643 */
    @Test
    void byItselfItLeavesASheepAlone() {
        summon(BLAST, true);
        world.engage(near, p);
        world.engage(beside, p);
        beside.auras.add(new Unit.Aura(SHEEP, 0, 1));
        fight(2_000);
        assertEquals(0, casts(body, BLAST));
        order(BLAST, near.guid);
        fight(300);
        assertEquals(1, casts(body, BLAST), "an order is an order");
    }

    /** TP-SL34-644 */
    @Test
    void aBlastByItselfIsForMoreThanOneEnemyExceptForATank() {
        map.remove(beside);
        summon(HOLY_GROUND, true);
        world.engage(near, p);
        fight(2_000);
        assertEquals(0, casts(body, HOLY_GROUND));
        p.companion.setRole(CompanionRole.TANK);
        fight(2_500);
        assertTrue(casts(body, HOLY_GROUND) > 0);
        assertTrue(near.health() < HEALTH);
    }

    private Creature enemy(float aside) {
        Creature c = npc(MONSTER, 6);
        c.relocate(c.x, c.y + aside, c.z, c.o);
        c.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        return c;
    }

    private static void hurt(Unit unit) {
        unit.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 2_000);
        unit.setHealth(1_000);
    }

    private void fight(int ms) {
        p.pet.victim = near.guid;
        for (int t = 0; t < ms; t += 100) {
            run(100);
            CompanionBehavior.tick(world, p, 100);
        }
    }

    private void order(int spell, long target) {
        client.clear();
        WowBuffer b = new WowBuffer(20);
        b.putU64(p.pet.guid);
        b.putU32(spell | 0x81 << 24);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    private void summon(int spell, boolean byItself) {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_WARRIOR, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        alt.spells.add(spell);
        alt.actionButtons[0] = spell;
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(near.x - 2, near.y, near.z, 0f);
        for (Unit u : new Unit[] {body, snap}) {
            IntStream.of(UpdateFields.UNIT_FIELD_POWER1, UpdateFields.UNIT_FIELD_MAXPOWER1,
                    UpdateFields.UNIT_FIELD_POWER1 + 1, UpdateFields.UNIT_FIELD_MAXPOWER1 + 1)
                    .forEach(f -> u.setInt(f, POWER));
        }
        body.meleeCooldownMs = 600_000;
        body.offhandCooldownMs = 600_000;
        for (int i = 3; i < 7; i++) {
            int known = p.pet.actionBar[i] & 0xFFFFFF;
            p.pet.actionBar[i] = known != spell ? 0 : known | (byItself ? PetHandler.ACT_ENABLED : 0x81) << 24;
        }
        client.clear();
    }

    private void put(int id, int effect, int aura, int amount, float range) {
        world.spells.catalog.putTemplate(id, effect, aura, 16, id == HAIL ? 0 : COST, amount, amount, range, 0, 0, 5_000, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private void area(int id, int a, int b, int chain) {
        world.spells.rules.area.put(id, new AreaTargets.Row(new int[] {a, 0, 0}, new int[] {b, 0, 0},
                new float[] {RADIUS, 0f, 0f}, new int[] {chain, 0, 0}, new float[] {1f, 1f, 1f}, 0, false,
                id == CLEAVE));
    }

    private void aims(int id, int a) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0,
                new int[] {world.spells.catalog.info(id).effect(), 0, 0}, new int[] {a, 0, 0}, new int[3]));
    }
}
