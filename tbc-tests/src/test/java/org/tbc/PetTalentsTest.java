package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellModifiers;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.PetCombat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-495 to 498: talents that make the pet stronger ("Tamed Pet Passive"). */
class PetTalentsTest extends NpcScriptFixture {
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int LEVEL = 20;
    private static final int SUMMON = 688;
    private static final int BEAST = 73_500;
    private static final int CAT = 2;
    private static final int HUNTER = 9;
    private static final int PASSIVE = 74_001;
    private static final int TALENT = 74_010;
    private static final int FRENZY = 20784;
    private static final int FRENZIED = 19615;
    private static final int INSPIRATION = 34457;
    private static final int INSPIRED = 34456;
    private static final int PHYSICAL = 1;
    private static final int SHADOW = 32;

    @BeforeEach
    void beast() {
        p.clazz = HUNTER;
        p.level = LEVEL;
        world.objectMgr.creatures.put(BEAST, new CreatureTemplate(BEAST, "Cat", 1, MONSTER, 40, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 0, 1, CAT, 0, 0, 1f, 1f, 0));
        world.spells.catalog.putTemplate(SUMMON, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, BEAST, 0, 0);
        world.spells.rules.pets.put(BEAST, LEVEL, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        p.spells.add(SUMMON);
    }

    /** TP-SL34-495: Unleashed Fury and Thick Hide are worth nothing until the owner has the talent. */
    @Test
    void aTalentOfTheOwnerMakesThePetStrongerUntilItIsUnlearned() {
        passive(PASSIVE, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 0, PHYSICAL, 0);
        Creature cat = summon();
        assertEquals(1f, cat.damageDone.damageDonePctMultiplier(PHYSICAL), 0.001f);
        float blow = cat.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);

        talent(PASSIVE, SpellModifiers.SPELLMOD_ALL_EFFECTS, 20);
        assertEquals(1.2f, cat.damageDone.damageDonePctMultiplier(PHYSICAL), 0.001f);
        assertEquals(blow, cat.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);

        forget();
        assertEquals(1f, cat.damageDone.damageDonePctMultiplier(PHYSICAL), 0.001f);
    }

    /** TP-SL34-496: Unholy Power has the same kind of aura twice, for blows and for shadow spells. */
    @Test
    void bothHalvesOfUnholyPowerCount() {
        passive(PASSIVE, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 0, PHYSICAL, SHADOW);
        Creature cat = summon();
        talent(PASSIVE, SpellModifiers.SPELLMOD_ALL_EFFECTS, 20);
        assertEquals(1.2f, cat.damageDone.damageDonePctMultiplier(PHYSICAL), 0.001f);
        assertEquals(1.2f, cat.damageDone.damageDonePctMultiplier(SHADOW), 0.001f);
    }

    /** TP-SL34-497: Endurance Training; a pet that was whole stays whole, and a new pet has it too. */
    @Test
    void moreHealthOfATalentGoesWithEveryPet() {
        passive(PASSIVE, AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH, 0, 0, 0);
        Creature cat = summon();
        int health = cat.maxHealth();
        talent(PASSIVE, SpellModifiers.SPELLMOD_ALL_EFFECTS, 100);
        assertEquals(health + 100, cat.maxHealth());
        assertEquals(cat.maxHealth(), cat.health());
        cat = summon();
        assertEquals(health + 100, cat.maxHealth());
    }

    /** TP-SL34-498: Frenzy and Ferocious Inspiration answer a critical blow of the pet, and nothing else does. */
    @Test
    void aCriticalBlowOfThePetDrivesItAndItsGroupOn() {
        passive(FRENZY, AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 1, 0, 0);
        passive(INSPIRATION, AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 1, 0, 0);
        put(FRENZIED, 30, 0, 0);
        put(INSPIRED, 3, PHYSICAL, 0);
        Creature cat = summon();
        Creature foe = npc(MONSTER, 2);
        cat.chances.adjustCritChance(500);
        criticalBlow(cat, foe);
        assertFalse(cat.hasAura(FRENZIED), "no talent");

        talent(FRENZY, SpellModifiers.SPELLMOD_CHANCE_OF_SUCCESS, 100);
        criticalBlow(cat, foe);
        assertTrue(cat.hasAura(FRENZIED));
        assertFalse(p.hasAura(INSPIRED));

        talent(INSPIRATION, SpellModifiers.SPELLMOD_CHANCE_OF_SUCCESS, 100);
        criticalBlow(cat, foe);
        assertTrue(p.hasAura(INSPIRED));
        assertEquals(1.03f, p.damageDone.damageDonePctMultiplier(PHYSICAL), 0.001f);
    }

    private void criticalBlow(Creature cat, Creature foe) {
        PetCombat.melee(world, p, p.pet, foe);
        foe.setHealth(HEALTH);
    }

    private Creature summon() {
        client.castSpell(world, SUMMON, 1, p.guid);
        run(200);
        return map.creatures.get(p.pet.guid);
    }

    private void passive(int id, int aura, int amount, int misc, int misc2) {
        world.spells.catalog.putTemplate(id, AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0, 0,
                misc2 == 0 ? 0 : AURA, misc2 == 0 ? 0 : aura, amount, amount, 0, 0, 0, 0, 0, 0, misc, misc2, 0);
        world.spells.rules.petPassives.put(CAT, id);
    }

    private void put(int id, int amount, int misc, int unused) {
        world.spells.catalog.putTemplate(id, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 1, 0, amount, amount, 0f, 0, 0,
                0, 10_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {AURA, 0, 0}, new int[] {1, 0, 0},
                new int[3]));
    }

    private void talent(int of, int operation, int amount) {
        int id = TALENT + of;
        long flag = 1L << of % 40;
        world.spells.catalog.putTemplate(id, AURA, SpellModifiers.SPELLMOD_FLAT, 1, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, operation, 0, 0);
        world.spells.rules.put(of, new SpellRules.Row(HUNTER, flag, 0, 1f, 0f, 0, 0));
        world.spells.rules.put(id, new SpellRules.Row(HUNTER, 0L, 0, 1f, 0f, 0, 0));
        world.spells.rules.mods.put(id, 0, flag);
        world.spells.rules.passives.put(id, new Passives.Row("talent " + of, 1, -1, 0, 0));
        p.spells.add(id);
        settle();
    }

    private void forget() {
        p.spells.removeIf(id -> id >= TALENT && id != SUMMON);
        settle();
    }

    private void settle() {
        world.spells.rules.passives.refresh(world.spells, p);
        run(200);
    }
}
