package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.SheetAttackPower;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.Forms;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellGrowth;
import org.tbc.world.spell.SpellImmunity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-255 to 262: what a druid form and a warrior stance change besides the action bar. */
class FormsTest extends NpcScriptFixture {
    private static final int CAT_FORM = 768;
    private static final int BEAR_FORM = 5487;
    private static final int GHOST_WOLF = 2645;
    private static final int LEADER_AURA = 24932;
    private static final int CAT_PASSIVE = 3025;
    private static final int BEAR_PASSIVE = 1178;
    private static final int BATTLE = 2457;
    private static final int DEFENSIVE = 71;
    private static final int DEFENSIVE_PASSIVE = 7376;
    private static final int CAT_MODEL = 892;
    private static final int HORDE_CAT_MODEL = 8571;
    private static final int BEAR_MODEL = 2281;
    private static final int STAMINA = 2;
    private static final int ALL = -1;

    @BeforeEach
    void forms() {
        Forms forms = world.spells.rules.forms;
        forms.put(Unit.FORM_CAT, new Forms.Form(1_000, CAT_MODEL));
        forms.put(Unit.FORM_BEAR, new Forms.Form(2_500, BEAR_MODEL));
        forms.put(Unit.FORM_GHOSTWOLF, new Forms.Form(0, 4_613));
        forms.putRacial(CAT_MODEL, 690, HORDE_CAT_MODEL);
        form(CAT_FORM, Unit.FORM_CAT);
        form(BEAR_FORM, Unit.FORM_BEAR);
        form(GHOST_WOLF, Unit.FORM_GHOSTWOLF);
        form(BATTLE, Unit.FORM_BATTLESTANCE);
        form(DEFENSIVE, Unit.FORM_DEFENSIVESTANCE);
        passive(CAT_PASSIVE, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 40, 0);
        passive(BEAR_PASSIVE, AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, 25, STAMINA);
        passive(DEFENSIVE_PASSIVE, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, -10, 127);
        become(Player.CLASS_DRUID, 4);
    }

    private void become(int clazz, int race) {
        long guid = world.characters.create(ACC.id(), "Shifter" + (clazz == Player.CLASS_DRUID ? race : clazz), race, clazz, 0, 1, 1, 1, 1, 0,
                world.objectMgr).guid;
        client.session().logout(world, true);
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, guid);
        p = client.session().player();
        p.level = 20;
        run(100);
        client.clear();
    }

    private void form(int id, int form) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SHAPESHIFT, 1, 0, 1, 1,
                0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, form, 0, 0);
    }

    private void passive(int id, int aura, int amount, int misc) {
        aura(id, aura, amount, misc);
        world.spells.rules.passives.put(id, new Passives.Row("line " + id, 1, ALL, 0, 0));
    }

    private void aura(int id, int aura, int amount, int misc) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    private void cast(int spell) {
        p.spells.add(spell);
        world.spells.apply(p, p, world.spells.catalog.info(spell), world.nowMs());
        run(100);
    }

    private void end(int spell) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(spell);
        client.handle(world, Opcodes.CMSG_CANCEL_AURA, b.array());
        run(100);
    }

    private int field(int index) {
        return p.getInt(index);
    }

    private int powerType() {
        return field(UpdateFields.UNIT_FIELD_BYTES_0) >>> 24;
    }

    @Test
    void theClientShouldSeeTheCatAndThenTheElfAgain() {
        int elf = field(UpdateFields.UNIT_FIELD_DISPLAYID);
        cast(CAT_FORM);
        assertEquals(CAT_MODEL, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(Player.POWER_ENERGY, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_BYTES_0) >>> 24);
        client.clear();
        end(CAT_FORM);
        assertEquals(elf, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(Player.POWER_MANA, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_BYTES_0) >>> 24);
    }

    @Test
    void aTaurenShouldBeACatOfTheHorde() {
        become(Player.CLASS_DRUID, 6);
        cast(CAT_FORM);
        assertEquals(HORDE_CAT_MODEL, field(UpdateFields.UNIT_FIELD_DISPLAYID));
    }

    @Test
    void aTransformThatEndsShouldLeaveTheCat() {
        cast(CAT_FORM);
        p.looks.applyTransform(1234, true);
        assertEquals(1234, field(UpdateFields.UNIT_FIELD_DISPLAYID));
        p.looks.applyTransform(1234, false);
        assertEquals(CAT_MODEL, field(UpdateFields.UNIT_FIELD_DISPLAYID));
    }

    @Test
    void manaShouldGrowUnderTheEnergyOfTheCat() {
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 10);
        int most = field(UpdateFields.UNIT_FIELD_MAXPOWER1);
        cast(CAT_FORM);
        assertEquals(100, field(UpdateFields.UNIT_FIELD_MAXPOWER4));
        assertTrue(p.power() < 100, "the bar starts empty");
        run(12_000);
        assertEquals(100, p.power());
        assertTrue(field(UpdateFields.UNIT_FIELD_POWER1) > 10);
        assertTrue(field(UpdateFields.UNIT_FIELD_POWER1) <= most);
        end(CAT_FORM);
        assertEquals(field(UpdateFields.UNIT_FIELD_POWER1), p.power());
    }

    @Test
    void furorShouldFillTheBarOfTheForm() {
        int furor = 17061;
        spell(furor, SpellEngine.EFFECT_APPLY_AURA, 4, 100);
        spell(17099, 30, 0, 40);
        spell(17057, 30, 0, 100);
        p.spells.add(furor);
        world.spells.apply(p, p, world.spells.catalog.info(BEAR_FORM), world.nowMs());
        assertEquals(100, p.rageGains.rage(), "10 rage");
        world.spells.apply(p, p, world.spells.catalog.info(CAT_FORM), world.nowMs());
        assertEquals(40, p.power());
        assertEquals(0, p.rageGains.rage());
        assertEquals(2, packets(Opcodes.SMSG_SPELLENERGIZELOG).size());
    }

    @Test
    void clawsShouldReplaceTheWeapon() {
        SheetAttackPower.refresh(p, null);
        float weapon = p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        int speed = field(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        cast(CAT_FORM);
        assertEquals(1_000, field(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        float power = p.totalAttackPowerValue() / 14f;
        assertEquals(20 * 0.85f + power, p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);
        assertEquals(20 * 1.25f + power, p.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE), 0.01f);
        assertFalse(p.skills.updateWeaponSkill(Unit.BASE_ATTACK), "no practice with the staff");
        end(CAT_FORM);
        assertEquals(speed, field(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(weapon, p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);
    }

    @Test
    void aBearShouldHaveMoreHealthOnlyAsABear() {
        int stamina = field(UpdateFields.UNIT_FIELD_STAT0 + STAMINA);
        int health = p.maxHealth();
        cast(BEAR_FORM);
        assertEquals(Player.POWER_RAGE, powerType());
        assertEquals(stamina * 5 / 4, field(UpdateFields.UNIT_FIELD_STAT0 + STAMINA));
        assertTrue(p.maxHealth() > health);
        end(BEAR_FORM);
        assertEquals(stamina, field(UpdateFields.UNIT_FIELD_STAT0 + STAMINA));
        assertEquals(health, p.maxHealth());
    }

    @Test
    void attackPowerOfTheCatShouldGrowWithTheLevel() {
        world.spells.rules.growth.put(CAT_PASSIVE, new SpellGrowth.Row(20, 20, 0, false, 2f));
        cast(CAT_FORM);
        int atTwenty = field(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        p.level = 30;
        run(100);
        assertEquals(atTwenty + 20, field(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    /** TP-SL34-465: Predatory Strikes. */
    @Test
    void predatoryStrikesShouldAddHalfOfTheLevelToTheAttackPowerOfTheCat() {
        cast(CAT_FORM);
        int without = field(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        end(CAT_FORM);
        aura(16975, 4, 50, 0);
        p.spells.add(16975);
        cast(CAT_FORM);
        assertEquals(without + 10, field(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    @Test
    void heartOfTheWildShouldGiveTheBearStamina() {
        passive(24899, AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, 0, STAMINA);
        passive(24900, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER_PCT, 0, 0);
        spell(24894, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, 20);
        p.spells.add(24894);
        int stamina = field(UpdateFields.UNIT_FIELD_STAT0 + STAMINA);
        cast(BEAR_FORM);
        assertEquals((int) (stamina * 1.25 * 1.2), field(UpdateFields.UNIT_FIELD_STAT0 + STAMINA), 1);
        cast(CAT_FORM);
        assertEquals(stamina, field(UpdateFields.UNIT_FIELD_STAT0 + STAMINA));
        assertEquals(0.1f, p.getFloat(UpdateFields.UNIT_FIELD_ATTACK_POWER_MULTIPLIER), 0.001f);
    }

    @Test
    void anAnimalShouldSlipOutOfRootsAndSnaresButNotOutOfADaze() {
        int root = 339;
        int snare = 1715;
        int daze = 1604;
        aura(root, AuraEngine.SPELL_AURA_MOD_ROOT, 0, 0);
        aura(snare, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50, 0);
        aura(daze, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50, 0);
        world.spells.rules.immunity.putSpell(snare, false, 11, new SpellImmunity.Effect[0]);
        world.spells.rules.immunity.putSpell(daze, false, 27, new SpellImmunity.Effect[0]);
        cast(root);
        cast(snare);
        cast(daze);
        cast(GHOST_WOLF);
        assertTrue(p.hasAura(root) && p.hasAura(snare), "a ghost wolf stays caught");
        cast(CAT_FORM);
        assertFalse(p.hasAura(root));
        assertFalse(p.hasAura(snare));
        assertTrue(p.hasAura(daze));
    }

    @Test
    void tigersFuryShouldEndWithTheCat() {
        int tigersFury = 5217;
        aura(tigersFury, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 40, 0);
        world.spells.rules.forms.bind(tigersFury);
        cast(CAT_FORM);
        cast(tigersFury);
        cast(BUFF);
        end(CAT_FORM);
        assertFalse(p.hasAura(tigersFury));
        assertTrue(p.hasAura(BUFF));
    }

    @Test
    void theCatShouldStillBeACatAfterLoggingInAgain() {
        cast(CAT_FORM);
        int power = field(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        long guid = p.guid;
        client.session().logout(world, true);
        client.login(world, guid);
        p = client.session().player();
        run(100);
        assertEquals(CAT_MODEL, field(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(Player.POWER_ENERGY, powerType());
        assertEquals(1_000, field(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(power, field(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    @Test
    void aWarriorShouldLoseRageToAnotherStanceUnlessTrained() {
        become(Player.CLASS_WARRIOR, 1);
        cast(BATTLE);
        p.inCombat = true;
        p.rageGains.setRage(800);
        world.spells.apply(p, p, world.spells.catalog.info(DEFENSIVE), world.nowMs());
        assertEquals(0, p.rageGains.rage());
        spell(12677, SpellEngine.EFFECT_APPLY_AURA, 4, 15);
        p.spells.add(12677);
        p.rageGains.setRage(800);
        world.spells.apply(p, p, world.spells.catalog.info(BATTLE), world.nowMs());
        assertEquals(150, p.rageGains.rage());
        assertEquals(Player.POWER_RAGE, powerType());
    }

    @Test
    void defensiveStanceShouldTakeLessDamage() {
        become(Player.CLASS_WARRIOR, 1);
        cast(DEFENSIVE);
        assertEquals(0.9f, p.damageTaken.damageTakenPctMultiplier(1), 0.001f);
        cast(BATTLE);
        assertEquals(1f, p.damageTaken.damageTakenPctMultiplier(1), 0.001f);
    }

    @Test
    void aHeroShouldKeepManaInCatForm() {
        become(Player.CLASS_CLASSLESS, 1);
        p.rageGains.setRage(500);
        cast(CAT_FORM);
        assertEquals(Player.POWER_MANA, powerType());
        assertEquals(CAT_MODEL, field(UpdateFields.UNIT_FIELD_DISPLAYID));
        cast(DEFENSIVE);
        assertTrue(p.rageGains.rage() > 400);
    }

    /** TP-SL34-356 (D-40) */
    @Test
    void leaderOfThePackShouldKeepItsIconFromBearToCat() {
        world.spells.catalog.putTemplate(LEADER_AURA, SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY, AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT,
                1, 0, 5, 5, 0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.forms.bind(LEADER_AURA);
        p.spells.add(17007);
        for (int form : new int[] {CAT_FORM, BEAR_FORM, CAT_FORM, BEAR_FORM}) {
            p.spells.add(form);
            client.castSpell(world, form, 1, p.guid);
            run(200);
            assertTrue(p.hasAura(LEADER_AURA));
            assertEquals(1, icons(LEADER_AURA), "Leader of the Pack in form " + form);
            assertEquals(1, icons(form));
            assertEquals(0, icons(form == CAT_FORM ? BEAR_FORM : CAT_FORM));
        }
    }

    /** On how many places of the buff bar the client shows this spell. */
    private int icons(int spell) {
        int n = 0;
        for (int slot = 0; slot < 56; slot++) {
            try {
                n += client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA + slot) == spell ? 1 : 0;
            } catch (AssertionError neverSent) {
                continue;
            }
        }
        return n;
    }
}
