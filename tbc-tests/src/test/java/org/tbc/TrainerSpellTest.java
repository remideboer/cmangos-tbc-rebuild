package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.TalentAuras;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** TP-SL34-529 to 532: Aspect of the Viper, Ardent Defender, Touch of Weakness and Shadowguard. */
class TrainerSpellTest extends NpcScriptFixture {
    private static final int VIPER_MANA = 34075;
    private static final int VIPER_SET = 38390;
    private static final int EFFECT_ENERGIZE = 30;
    private static final int ARDENT = 31854;
    private static final int TOUCH = 25461;
    private static final int TOUCH_HURTS = 25460;
    private static final int GUARD = 25477;
    private static final int GUARD_HURTS = 28385;
    private static final int NOTHING = 28598;
    private static final int DUMMY = 4;
    private static final int SELF = 1;
    private static final int FOE = 6;
    private static final int MANA = 1_000;

    private void put(int id, int effect, int aura, int amount, int misc, int target) {
        world.spells.catalog.putTemplate(id, effect, aura, 32, 0, amount, amount, 100f, 0, 0, 0, 600_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
        world.spells.rules.put(id, new SpellRules.Row(0, 0L, 0, 1f, 0f, 0, 0));
        p.spells.add(id);
    }

    private int mana() {
        return p.getInt(UpdateFields.UNIT_FIELD_POWER1);
    }

    /** Five seconds of the aspect, without what the player regenerates. */
    private int viper(int from) {
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, from);
        world.advanceMs(5_000);
        world.spells.rules.talentAuras.tick(world.spells, map, p, world.nowMs());
        return mana() - from;
    }

    /** TP-SL34-529 */
    @Test
    void theViperGivesMoreManaTheLessTheHunterHas() {
        p.level = 60;
        p.powerType = 0;
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, MANA);
        p.setInt(UpdateFields.UNIT_FIELD_STAT0 + 3, 200);
        put(VIPER_MANA, EFFECT_ENERGIZE, 0, 1, 0, SELF);
        put(TalentAuras.VIPER, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_DUMMY, 0, 0, SELF);
        assertEquals(0, viper(100), "no aspect");
        client.castSpell(world, TalentAuras.VIPER, 1, p.guid);
        world.spells.rules.talentAuras.tick(world.spells, map, p, world.nowMs());
        assertEquals((200 * 55 + 60 * 35) / 100, viper(0));
        assertEquals((200 * 32 + 60 * 35) / 100, viper(MANA / 2));
        assertEquals(0, viper(MANA), "nothing to give");
        p.gear.spells.add(VIPER_SET);
        assertEquals((200 * 37 + 60 * 35) / 100, viper(MANA / 2));
    }

    /** TP-SL34-530 */
    @Test
    void theArdentDefenderIsHarderToHurtBelow35Percent() {
        world.spells.catalog.putTemplate(ARDENT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, 1, 0,
                -30, -30, 0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 127, 0, 0);
        world.spells.rules.passives.put(ARDENT, new Passives.Row("Ardent Defender:10", 5, -1, 0, 0, 0, 0, 0));
        world.spells.rules.passives.putWhenLow(ARDENT);
        p.spells.add(ARDENT);
        assertEquals(100, struckAt(500), "a spell of 100 at half health");
        assertEquals(70, struckAt(349));
        assertEquals(100, struckAt(350), "healed again");
    }

    private int struckAt(int health) {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, MANA);
        p.setHealth(health);
        world.spells.rules.passives.refresh(world.spells, p);
        int maximum = p.maxHealth();
        assertEquals(MANA, maximum);
        world.spells.catalog.putTemplate(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 32, 0, 100, 100, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.apply(npc(MONSTER, 50), p, world.spells.catalog.info(BOLT), world.nowMs());
        return health - p.health();
    }

    /** TP-SL34-531 */
    @Test
    void whoHitsThePriestIsWeakenedOnce() {
        answers(TOUCH, 1, 0);
        put(TOUCH_HURTS, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 80, 0, FOE);
        client.castSpell(world, TOUCH, 1, p.guid);
        Creature foe = npc(MONSTER, 30);
        struckBy(foe);
        assertEquals(HEALTH - 80, foe.health());
        run(1_100);
        assertFalse(p.hasAura(TOUCH), "it has one charge");
        struckBy(foe);
        assertEquals(HEALTH - 80, foe.health());
    }

    /** TP-SL34-532 */
    @Test
    void theShadowguardAnswersOnceInThreeSeconds() {
        answers(GUARD, 3, 3_000);
        put(GUARD_HURTS, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 130, 0, FOE);
        client.castSpell(world, GUARD, 1, p.guid);
        Creature foe = npc(MONSTER, 30);
        struckBy(foe);
        struckBy(foe);
        assertEquals(HEALTH - 130, foe.health());
        world.advanceMs(3_100);
        struckBy(foe);
        assertEquals(HEALTH - 260, foe.health());
    }

    private void answers(int spell, int charges, int cooldownMs) {
        put(spell, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 0, 0, SELF);
        put(NOTHING, 0, DUMMY, 0, 0, SELF);
        ProcRules.Rule rule = new ProcRules.Rule(spell, "Shield:6", 7, false, ProcRules.TAKE_SWING, 100, charges,
                0, -1, 0, List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, NOTHING, 0, 0L)),
                new ProcRules.Event(0, 0, new long[3], 0, 0, 0f, 0f, cooldownMs));
        world.spells.rules.procRules.put(rule);
        world.spells.rules.procRules.putSpent(rule);
    }

    private void struckBy(Creature foe) {
        world.spells.rules.procs.fire(world.spells, map, new Procs.Blow(foe, p, null, 0, ProcRules.TAKE_SWING,
                ProcRules.HIT, 10, 0, Unit.BASE_ATTACK, false), world.nowMs());
    }
}
