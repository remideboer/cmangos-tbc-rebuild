package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.CastPosture;
import org.tbc.world.spell.Forms;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1128 to 1137: what a druid form does for a companion. docs/features/companion-parity.md. */
class CompanionFormsTest extends NpcScriptFixture {
    private static final int BEAR_FORM = 5487;
    private static final int CAT_FORM = 768;
    private static final int DEFENSIVE = 71;
    private static final int BEAR_PASSIVE = 1178;
    private static final int DEFENSIVE_PASSIVE = 7376;
    private static final int GROWL = 75_301;
    private static final int HEAL = 75_302;
    private static final int WRATH = 75_303;
    private static final int FURY = 75_304;
    private static final int BEAR_MODEL = 2281;
    private static final int CAT_MODEL = 892;
    private static final int BEAR_ONLY = 1 << Unit.FORM_BEAR - 1;
    private static final int NOT_SHAPESHIFTED = 0x00010000;
    private static final int CLONED = 0x10;
    private static final int STAMINA = 2;
    private static final int ONLY_SHAPESHIFT = 0x59;
    private static final int FRENZIED = 22_842;
    private static final int FRENZIED_HEAL = 22_845;
    private static final int POWER = 1_000;

    private Companion c;
    private Creature body;
    private Player snap;
    private Creature foe;

    @BeforeEach
    void forms() {
        world.addSession(client.session());
        Forms forms = world.spells.rules.forms;
        forms.put(Unit.FORM_CAT, new Forms.Form(1_000, CAT_MODEL));
        forms.put(Unit.FORM_BEAR, new Forms.Form(2_500, BEAR_MODEL));
        forms.bind(FURY);
        form(BEAR_FORM, Unit.FORM_BEAR);
        form(CAT_FORM, Unit.FORM_CAT);
        form(DEFENSIVE, Unit.FORM_DEFENSIVESTANCE);
        passive(BEAR_PASSIVE, AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, 100, STAMINA);
        passive(DEFENSIVE_PASSIVE, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, -10, 127);
        world.spells.catalog.putTemplate(GROWL, SpellEngine.EFFECT_ATTACK_ME, AuraEngine.SPELL_AURA_MOD_TAUNT, 1, 0, 1, 1, 100f, 0, 0,
                0, 3_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(HEAL, SpellEngine.EFFECT_HEAL, 0, 8, 50, 500, 500, 40f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0);
        world.spells.catalog.putTemplate(WRATH, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 8, 50, 20, 20, 30f, 1_500, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0);
        aura(FURY, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 40, 0);
        world.spells.rules.posture.put(GROWL, new CastPosture.Row(0, 0, BEAR_ONLY, 0, false, false));
        world.spells.rules.posture.put(HEAL, new CastPosture.Row(NOT_SHAPESHIFTED, 0, 0, 0, false, false));
        world.spells.rules.posture.put(WRATH, new CastPosture.Row(NOT_SHAPESHIFTED, 0, 0, 0, false, false));
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        foe.setHealth(100_000);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        summon("Ursa", Player.CLASS_DRUID, BEAR_FORM, CAT_FORM, GROWL, HEAL);
    }

    @Test
    @DisplayName("TP-SL34-1128: the client sees a bear with rage, more health and claws, and the druid again after the second click")
    void aClickMakesItABear() {
        int look = body.getInt(UpdateFields.UNIT_FIELD_DISPLAYID);
        int health = body.maxHealth();
        int swing = body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        assertEquals(CLONED, body.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & CLONED);

        order(BEAR_FORM);
        assertEquals(BEAR_MODEL, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(0, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_FLAGS_2) & CLONED);
        assertEquals(Player.POWER_RAGE, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_BYTES_0) >>> 24);
        assertEquals(Player.POWER_RAGE_MAX, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_MAXPOWER2));
        assertEquals(2_500, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertTrue(client.valuesField(body.guid, UpdateFields.UNIT_FIELD_MAXHEALTH) > health);

        client.clear();
        order(BEAR_FORM);
        assertEquals(look, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(CLONED, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_FLAGS_2) & CLONED);
        assertEquals(Player.POWER_MANA, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_BYTES_0) >>> 24);
        assertEquals(0, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_MAXPOWER2));
        assertEquals(swing, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(health, body.maxHealth());
        assertFalse(body.hasAura(BEAR_FORM));
    }

    @Test
    @DisplayName("TP-SL34-1129: from bear to cat: energy, quick claws and no health of the bear left")
    void fromBearToCat() {
        int health = body.maxHealth();
        order(BEAR_FORM);
        fight(1_600);
        order(CAT_FORM);
        assertEquals(CAT_MODEL, body.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(1_000, body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(health, body.maxHealth());
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2));
        assertEquals(Player.POWER_ENERGY_MAX, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4));
        assertEquals(1, body.auras.stream().filter(a -> a.spellId() == BEAR_FORM || a.spellId() == CAT_FORM).count());
        fight(4_000);
        assertTrue(body.getInt(UpdateFields.UNIT_FIELD_POWER4) >= 20, "energy comes back");
    }

    @Test
    @DisplayName("TP-SL34-1130: a bear gets rage from the blows it takes and gives")
    void aBearGetsAngry() {
        order(BEAR_FORM);
        int calm = body.getInt(UpdateFields.UNIT_FIELD_POWER2);
        attack();
        body.meleeCooldownMs = 0;
        fight(300);
        int given = body.getInt(UpdateFields.UNIT_FIELD_POWER2);
        assertTrue(given > calm);
        world.creatureMeleeHit(foe, body);
        fight(100);
        assertTrue(body.getInt(UpdateFields.UNIT_FIELD_POWER2) > given);
    }

    @Test
    @DisplayName("TP-SL34-1131: a tank growls only as a bear, and does not become one by itself")
    void onlyABearGrowls() {
        c.setRole(CompanionRole.TANK);
        foe.threatManager.add(p, 500f);
        attack();
        fight(3_000);
        assertEquals(0, casts(GROWL));
        assertFalse(body.hasAura(BEAR_FORM));
        order(BEAR_FORM);
        fight(3_000);
        assertTrue(casts(GROWL) > 0);
        assertEquals(body.guid, foe.victim);
    }

    @Test
    @DisplayName("TP-SL34-1132: a bear does not heal by itself; an ordered heal ends the form first")
    void aBearHealsOnlyOnOrder() {
        order(BEAR_FORM);
        fight(1_600);
        p.setHealth(p.maxHealth() / 2);
        fight(2_000);
        assertEquals(0, casts(HEAL));
        assertTrue(body.hasAura(BEAR_FORM));
        order(HEAL, p.guid);
        assertEquals(1, casts(HEAL));
        assertFalse(body.hasAura(BEAR_FORM));
        assertEquals(Player.POWER_MANA, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_BYTES_0) >>> 24);
    }

    @Test
    @DisplayName("TP-SL34-1133: Growl out of the form is refused, with the reason a player gets")
    void growlNeedsABear() {
        order(GROWL, foe.guid);
        byte[] refused = packets(Opcodes.SMSG_PET_CAST_FAILED).getFirst();
        assertEquals(GROWL, WowClientDouble.u32le(refused, 0));
        assertEquals(ONLY_SHAPESHIFT, refused[4]);
        assertEquals(0, casts(GROWL));
    }

    @Test
    @DisplayName("TP-SL34-1134: a bear with Wrath on its bar walks up to its enemy")
    void aBearFightsUpClose() {
        world.companions.dismiss(world, p);
        summon("Polar", Player.CLASS_DRUID, BEAR_FORM, WRATH);
        order(BEAR_FORM);
        fight(3_000);
        assertTrue(body.hasAura(BEAR_FORM), "after the spell it was casting");
        client.clear();
        foe.setHealth(foe.maxHealth());
        foe.relocate(p.x + 20, p.y, p.z, 0);
        attack();
        fight(6_000);
        assertEquals(0, casts(WRATH));
        assertTrue(body.distance2d(foe) < 5);
        assertTrue(foe.health() < foe.maxHealth());
    }

    @Test
    @DisplayName("TP-SL34-1135: a bear that is dismissed and called back is still a bear, once")
    void theFormStaysThroughADismissal() {
        int health = body.maxHealth();
        order(BEAR_FORM);
        int asBear = body.maxHealth();
        assertNotEquals(health, asBear);
        world.companions.dismiss(world, p);
        world.companions.summon(world, p, "Ursa");
        take();
        fight(100);
        assertEquals(BEAR_MODEL, body.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(asBear, body.maxHealth());
        assertEquals(Player.POWER_RAGE_MAX, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2));
        order(BEAR_FORM);
        assertEquals(health, body.maxHealth());
    }

    @Test
    @DisplayName("TP-SL34-1136: a buff that belongs to the form ends with it")
    void aBuffOfTheFormEndsWithIt() {
        order(CAT_FORM);
        world.spells.apply(body, body, world.spells.catalog.info(FURY), world.nowMs());
        assertTrue(body.hasAura(FURY));
        order(CAT_FORM);
        assertFalse(body.hasAura(FURY));
    }

    @Test
    @DisplayName("TP-SL34-1137: Defensive Stance softens blows and costs a warrior its rage")
    void aStanceCounts() {
        world.companions.dismiss(world, p);
        summon("Shieldmaid", Player.CLASS_WARRIOR, DEFENSIVE);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, Player.POWER_RAGE_MAX);
        body.setInt(UpdateFields.UNIT_FIELD_POWER2, 500);
        fight(100);
        order(DEFENSIVE);
        assertEquals(0.9f, body.damageTaken.damageTakenPctMultiplier(1), 0.0001f);
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_POWER2));
        assertEquals(CLONED, body.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & CLONED);
    }

    @Test
    @DisplayName("TP-SL34-1130: Frenzied Regeneration turns ten rage a second into health, for a bear of either kind")
    void aBearHealsItselfWithItsRage() {
        world.spells.catalog.putTemplate(FRENZIED, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 1, 0, 10, 10,
                0f, 0, 0, 0, 10_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000, 0, 0);
        world.spells.catalog.putTemplate(FRENZIED_HEAL, SpellEngine.EFFECT_HEAL, 0, 1, 0, 1, 1, 0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0);
        order(BEAR_FORM);
        for (Unit bear : new Unit[] {body, p}) {
            foe.setHealth(0);
            bear.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
            bear.setHealth(500);
            bear.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, Player.POWER_RAGE_MAX);
            bear.setInt(UpdateFields.UNIT_FIELD_POWER2, 150);
            client.clear();
            world.spells.apply(bear, bear, world.spells.catalog.info(FRENZIED), world.nowMs());
            fight(1_200);
            assertTrue(client.saw(Opcodes.SMSG_SPELLHEALLOG));
            assertEquals(600, bear.health(), 10);
            assertTrue(bear.getInt(UpdateFields.UNIT_FIELD_POWER2) <= 50);
            fight(3_000);
            assertEquals(650, bear.health(), 30, "no more than its rage is worth");
        }
    }

    private long casts(int spell) {
        return casts(body, spell);
    }

    private void order(int spell) {
        order(spell, 0);
    }

    /** A click on the bar of the companion, after its global cooldown. */
    private void order(int spell, long target) {
        c.castCooldownMs = 0;
        WowBuffer b = new WowBuffer(20);
        b.putU64(body.guid);
        b.putU32(PetHandler.ACT_ENABLED << 24 | spell);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
        fight(200);
    }

    private void attack() {
        WowBuffer b = new WowBuffer(20);
        b.putU64(body.guid);
        b.putU32(PetHandler.ACT_COMMAND << 24 | PetHandler.COMMAND_ATTACK);
        b.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    private void fight(int ms) {
        for (int t = 0; t < ms; t += 100) {
            run(100);
        }
    }

    private void summon(String name, int clazz, int... spells) {
        Player alt = world.characters.create(client.session().account().id(), name, clazz == Player.CLASS_DRUID ? 4 : 1, clazz, 0,
                1, 1, 1, 1, 0, world.objectMgr);
        for (int i = 0; i < spells.length; i++) {
            alt.spells.add(spells[i]);
            alt.actionButtons[i] = spells[i];
        }
        world.characters.save(alt);
        world.companions.summon(world, p, name);
        take();
        for (int spell : new int[] {BEAR_FORM, CAT_FORM, DEFENSIVE}) {
            world.spells.rules.auraTargets.put(spell, new AuraTargets.Row(0, 0, 0,
                    new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {1, 0, 0}, new int[3]));
        }
        for (Unit u : new Unit[] {body, snap}) {
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, POWER);
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, POWER);
        }
        fight(100);
        client.clear();
    }

    private void take() {
        c = p.companions[0];
        body = c.worldBody();
        snap = c.snapshot();
    }

    private void form(int id, int form) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SHAPESHIFT, 1, 0, 1, 1,
                0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, form, 0, 0);
    }

    private void passive(int id, int aura, int amount, int misc) {
        aura(id, aura, amount, misc);
        world.spells.rules.passives.put(id, new Passives.Row("line " + id, 1, -1, 0, 0));
    }

    private void aura(int id, int aura, int amount, int misc) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, misc, 0, 0);
    }
}
