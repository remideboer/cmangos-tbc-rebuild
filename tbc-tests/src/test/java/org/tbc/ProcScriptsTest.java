package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-666 to 668, 749 and 750: talents, trinkets and sets whose second spell gets its worth from a script. */
class ProcScriptsTest extends NpcScriptFixture {
    private static final int FOE = 6;
    private static final int SELF = 1;
    private static final int FRIEND = 21;
    private static final int DUMMY = 18_350;
    private static final int SHAMANISTIC_RAGE = 30_823;
    private static final int SHAMANISTIC_MANA = 30_824;
    private static final int CAPACITOR = 37_657;
    private static final int CHARGE = 37_658;
    private static final int DISCHARGE = 37_661;
    private static final int EARTHFURY = 23_572;
    private static final int EARTHFURY_MANA = 23_571;
    private static final int TEN_STORMS = 23_551;
    private static final int TEN_STORMS_SHIELD = 23_552;
    private static final int TEN_STORMS_DAMAGE = 27_635;
    private static final int CHEAT_DEATH = 28_845;
    private static final int CHEAT_DEATH_HEALING = 28_846;
    private static final int VIOLET_EYE = 29_601;
    private static final int ENLIGHTENMENT = 35_095;
    private static final int EYE_OF_GRUUL = 37_705;
    private static final int HEAL_REFUND = 37_594;
    private static final int HEAL_REFUND_MANA = 37_595;
    private static final int SKYSHATTER = 38_443;
    private static final int TOTEMIC_MASTERY = 38_437;
    private static final int EARTHSHATTERER = 28_820;
    private static final int SHIELD = 99_842;
    private static final int SHAMAN = 11;
    private static final int SPELL = 99_840;
    private static final int HEAL = 99_841;
    private static final int COST = 40;
    private static final int MANA = UpdateFields.UNIT_FIELD_POWER1;

    private Creature foe;

    @BeforeEach
    void enemy() {
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        p.usePower(Player.POWER_MANA);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        p.setInt(MANA, 100);
        spell(SPELL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 10, FOE, COST);
        spell(HEAL, SpellEngine.EFFECT_HEAL, 0, 10, FRIEND, COST);
        p.spells.add(SPELL);
        p.spells.add(HEAL);
    }

    /** TP-SL34-666 */
    @Test
    void shamanisticRageGivesManaForAttackPower() {
        spell(SHAMANISTIC_MANA, SpellEngine.EFFECT_ENERGIZE, 0, 0, SELF, 0);
        answers(SHAMANISTIC_RAGE, ProcRules.DEAL_SWING, SHAMANISTIC_MANA, 30);
        p.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 500);
        p.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS, 0);
        world.meleeHit(p, foe);
        assertEquals(100 + 150, client.valuesField(p.guid, MANA));
        assertTrue(client.saw(Opcodes.SMSG_SPELLENERGIZELOG));
        p.setInt(MANA, 100);
        p.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 0);
        world.meleeHit(p, foe);
        assertEquals(100, p.getInt(MANA));
    }

    /** TP-SL34-667 */
    @Test
    void theLightningCapacitorGoesOffAtTheThirdCharge() {
        spell(CHARGE, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1, SELF, 0);
        spell(DISCHARGE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 700, FOE, 0);
        world.spells.rules.enchants.putStackLimit(CHARGE, 5);
        answers(CAPACITOR, ProcRules.DEAL_HARMFUL_SPELL, DUMMY, 3);
        p.setInt(MANA, 1_000);
        int before = foe.health();
        cast(SPELL, foe.guid);
        assertEquals(1, charges());
        cast(SPELL, foe.guid);
        assertEquals(2, charges());
        assertEquals(before - 20, foe.health());
        cast(SPELL, foe.guid);
        assertEquals(0, charges());
        assertEquals(before - 30 - 700, foe.health());
        cast(SPELL, foe.guid);
        assertEquals(1, charges());
    }

    /** TP-SL34-668 */
    @Test
    void theSetsOfTheShamanAnswerAHeal() {
        spell(EARTHFURY_MANA, SpellEngine.EFFECT_ENERGIZE, 0, 0, SELF, 0);
        answers(EARTHFURY, ProcRules.DEAL_HELPFUL_SPELL, DUMMY, 0);
        spell(TEN_STORMS_SHIELD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 50, FRIEND, 0);
        spell(TEN_STORMS_DAMAGE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 50, FOE, 0);
        answers(TEN_STORMS, ProcRules.DEAL_HELPFUL_SPELL, DUMMY, 5);
        rule(TEN_STORMS_SHIELD, ProcRules.TAKE_SWING, 26_545, 50, false);
        cast(HEAL, p.guid);
        assertEquals(100 - COST + COST * 35 / 100, p.getInt(MANA));
        assertTrue(p.hasAura(TEN_STORMS_SHIELD));
        int before = foe.health();
        world.creatureMeleeHit(foe, p);
        assertEquals(before - 50, foe.health());
    }

    /** TP-SL34-668 */
    @Test
    void cheatDeathHelpsOnlyWhenABlowBringsTheHealthBelowAFifth() {
        spell(CHEAT_DEATH_HEALING, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 160, SELF, 0);
        answers(CHEAT_DEATH, ProcRules.TAKE_SWING, CHEAT_DEATH_HEALING, 100);
        struckAt(p.maxHealth());
        assertFalse(p.hasAura(CHEAT_DEATH_HEALING));
        struckAt(p.maxHealth() / 10);
        assertFalse(p.hasAura(CHEAT_DEATH_HEALING), "it was that low already");
        struckAt(p.maxHealth() / 5);
        assertTrue(p.hasAura(CHEAT_DEATH_HEALING));
    }

    /** TP-SL34-668 */
    @Test
    void theVioletEyeCountsOnlySpellsThatCostMana() {
        spell(ENLIGHTENMENT, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 21, SELF, 0);
        answers(VIOLET_EYE, ProcRules.DEAL_HARMFUL_SPELL, ENLIGHTENMENT, 0);
        spell(SPELL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 10, FOE, 0);
        cast(SPELL, foe.guid);
        assertFalse(p.hasAura(ENLIGHTENMENT));
        spell(SPELL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 10, FOE, COST);
        cast(SPELL, foe.guid);
        assertTrue(p.hasAura(ENLIGHTENMENT));
    }

    /** TP-SL34-749 */
    @Test
    void theEyeOfGruulMakesTheNextHealOfEachClassCheaper() {
        Map<Integer, Integer> trances = Map.of(Player.CLASS_PALADIN, 37_723, Player.CLASS_PRIEST, 37_706,
                Player.CLASS_SHAMAN, 37_722, Player.CLASS_DRUID, 37_721);
        trances.values().forEach(t -> spell(t, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 450, SELF, 0));
        answers(EYE_OF_GRUUL, ProcRules.DEAL_HELPFUL_SPELL, DUMMY, 20);
        trances.forEach((clazz, trance) -> {
            p.clazz = clazz;
            p.setInt(MANA, 1_000);
            cast(HEAL, p.guid);
            assertTrue(p.hasAura(trance), "class " + clazz);
        });
        p.auras.clear();
        p.clazz = Player.CLASS_WARRIOR;
        cast(HEAL, p.guid);
        assertTrue(trances.values().stream().noneMatch(p::hasAura));
    }

    /** TP-SL34-749 */
    @Test
    void aHealThatLeavesNobodyHurtGivesManaBack() {
        spell(HEAL_REFUND_MANA, SpellEngine.EFFECT_ENERGIZE, 0, 100, SELF, 0);
        answers(HEAL_REFUND, ProcRules.DEAL_HELPFUL_SPELL, DUMMY, 100);
        p.setInt(MANA, 500);
        p.setHealth(p.maxHealth() - 5_000);
        cast(HEAL, p.guid);
        assertEquals(500 - COST, p.getInt(MANA));
        p.setHealth(p.maxHealth() - 5);
        cast(HEAL, p.guid);
        assertEquals(500 - 2 * COST + 100, p.getInt(MANA));
    }

    /** TP-SL34-750 */
    @Test
    void theSkyshatterSetWaitsForATotemOfEachElement() {
        spell(TOTEMIC_MASTERY, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 15, SELF, 0);
        Arrays.fill(p.totems, 1L);
        step();
        assertFalse(p.hasAura(TOTEMIC_MASTERY), "without the set");
        p.gear.spells.add(SKYSHATTER);
        p.totems[2] = 0;
        step();
        assertFalse(p.hasAura(TOTEMIC_MASTERY), "three totems");
        p.totems[2] = 1;
        step();
        assertTrue(p.hasAura(TOTEMIC_MASTERY));
        p.totems[0] = 0;
        step();
        assertFalse(p.hasAura(TOTEMIC_MASTERY));
    }

    /** TP-SL34-750 */
    @Test
    void theEarthshattererEndsWithTheLightningShield() {
        world.spells.rules.put(SHIELD, new SpellRules.Row(SHAMAN, 0x400L, 0, 1f, 0f, 0, 0));
        for (int id : new int[] {SHIELD, EARTHSHATTERER}) {
            spell(id, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 15, SELF, 0);
            p.spells.add(id);
            cast(id, p.guid);
        }
        step();
        assertTrue(p.hasAura(EARTHSHATTERER));
        p.auras.removeIf(a -> a.spellId() == SHIELD);
        step();
        assertFalse(p.hasAura(EARTHSHATTERER));
    }

    private void step() {
        world.spells.rules.talentAuras.tick(world.spells, map, p, world.nowMs());
    }

    private void struckAt(int health) {
        p.setHealth(health);
        world.creatureMeleeHit(foe, p);
    }

    private void cast(int spell, long target) {
        world.advanceMs(2_000);
        client.castSpell(world, spell, 1, target);
    }

    private int charges() {
        return p.auras.stream().filter(a -> a.spellId() == CHARGE).mapToInt(Unit.Aura::stacks).sum();
    }

    /** A talent or worn item that always answers. */
    private void answers(int id, int flags, int casts, int amount) {
        rule(id, flags, casts, amount, true);
        p.spells.add(id);
    }

    private void rule(int id, int flags, int casts, int amount, boolean passive) {
        world.spells.rules.procRules.put(new ProcRules.Rule(id, "line " + id, 1, passive, flags, 100, 0, 0, -1, 0,
                List.of(new ProcRules.Effect(AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL, casts, amount, 0L)),
                ProcRules.Event.NONE));
    }

    private void spell(int id, int effect, int aura, int amount, int target, int mana) {
        world.spells.catalog.putTemplate(id, effect, aura, 8, mana, amount, amount, 100f, 0, 0, 0,
                effect == SpellEngine.EFFECT_APPLY_AURA ? 10_000 : 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }
}
