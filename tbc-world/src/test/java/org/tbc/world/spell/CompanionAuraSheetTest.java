package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.classless.HeroClassUnlock;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-COMP-023 — auras on a companion body change the same combat numbers they change on a player:
 * attack power feeds weapon damage, stamina feeds max health, spell-cost mods feed the snapshot.
 */
class CompanionAuraSheetTest {
    /** misc = SPELLMOD_COST (14), amount −10. Same shape as the player flat-modifier test. */
    private static final SpellEngine.SpellInfo FLAT_COST = new SpellEngine.SpellInfo(
            999210, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_ADD_FLAT_MODIFIER, 0, 0, -10, -10, 0f, SpellModifiers.SPELLMOD_COST);

    private static final SpellEngine.SpellInfo PAID_SPELL = new SpellEngine.SpellInfo(
            999211, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 60, 10, 10, 30f);

    /** Flat +35 all-magic, EquippedItemClass −1. */
    private static final SpellEngine.SpellInfo FLAT_MAGIC = new SpellEngine.SpellInfo(
            999013, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, 0, 0, 35, 35, 0f, 126, -1);

    @Test
    void blessingOfMightOnCompanionShouldRaiseAttackPowerAndWeaponDamage() {
        SpellEngine eng = new SpellEngine();
        Creature body = petBody();
        body.applyCombatStats(10f, 20f, 2000, 1.5f);
        Creature mob = new Creature();
        mob.applyCombatStats(10f, 20f, 2000, 1.5f);
        SpellEngine.SpellInfo might = eng.info(HeroClassUnlock.SPELL_BLESSING_OF_MIGHT);

        eng.apply(new Player(), body, might, 1_000L);
        eng.apply(new Player(), mob, might, 1_000L);

        float extra = 20f / 14f * 2f;
        assertEquals(20, body.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(10f + extra, body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.001f);
        assertEquals(20f + extra, body.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE), 0.001f);
        assertEquals(20, mob.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(10f, mob.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.001f);

        AuraRemoval.unapply(eng, body, might.id());
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(10f, body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.001f);
        assertEquals(20f, body.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE), 0.001f);
    }

    @Test
    void fortitudeOnCompanionShouldRaiseBodyHealthWithoutSavingSnapshotStamina() {
        SpellEngine eng = new SpellEngine();
        Player snap = new Player();
        snap.applyClasslessCreateStats(100, 80, 10, 10, 30, 20, 10);
        int savedSta = snap.getInt(UpdateFields.UNIT_FIELD_STAT2);
        int savedMax = snap.maxHealth();
        Creature body = petBody();
        body.representedCharacter = snap;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, savedMax);
        body.setHealth(savedMax / 2);

        eng.apply(snap, body, eng.info(SpellEngine.POWER_WORD_FORTITUDE), 1_000L);

        assertEquals(savedSta, snap.getInt(UpdateFields.UNIT_FIELD_STAT2));
        assertEquals(savedMax, snap.maxHealth());
        assertEquals(3, body.getInt(UpdateFields.UNIT_FIELD_STAT2));
        // create 100 + bonus(sta 33): first 20 at 1, then 10. 20 + 13*10 = 150 → 250.
        assertEquals(250, body.maxHealth());
        assertEquals(125, body.health());

        AuraRemoval.unapply(eng, body, SpellEngine.POWER_WORD_FORTITUDE);
        assertEquals(savedMax, body.maxHealth());
        assertEquals(savedSta, snap.getInt(UpdateFields.UNIT_FIELD_STAT2));
    }

    @Test
    void arcaneIntellectOnCompanionShouldRaiseBodyManaWithoutSavingSnapshotIntellect() {
        SpellEngine eng = new SpellEngine();
        Player snap = new Player();
        snap.applyClasslessCreateStats(100, 80, 10, 10, 30, 20, 10);
        int savedInt = snap.getInt(UpdateFields.UNIT_FIELD_STAT3);
        int savedMax = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        Creature body = petBody();
        body.representedCharacter = snap;
        body.applyMana(savedMax);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, savedMax / 2);

        eng.apply(snap, body, eng.info(HeroClassUnlock.SPELL_ARCANE_INTELLECT), 1_000L);

        assertEquals(savedInt, snap.getInt(UpdateFields.UNIT_FIELD_STAT3));
        assertEquals(savedMax, snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        assertEquals(2, body.getInt(UpdateFields.UNIT_FIELD_STAT3));
        // create mana 80 + bonus(inte 22): first 20 at 1, then 15. 20 + 2*15 = 50 → 130.
        assertEquals(130, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        assertEquals(65, body.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    @Test
    void flatCostModifierOnCompanionShouldReduceSnapshotPowerSpend() {
        SpellEngine eng = new SpellEngine();
        Player snap = new Player();
        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        Creature body = petBody();
        body.representedCharacter = snap;

        eng.apply(snap, body, FLAT_COST, 1_000L);
        assertTrue(snap.spellMods().has(SpellModifiers.SPELLMOD_COST, FLAT_COST.id()));
        SpellPowerCost.takePower(snap, PAID_SPELL, null);
        assertEquals(50, snap.getInt(UpdateFields.UNIT_FIELD_POWER1));

        eng.auras().unapply(body, FLAT_COST);
        assertFalse(snap.spellMods().has(SpellModifiers.SPELLMOD_COST, FLAT_COST.id()));
    }

    @Test
    void flatSpellDamageOnCompanionShouldFeedSpellBonus() {
        SpellEngine eng = new SpellEngine();
        Creature body = petBody();
        Creature mob = new Creature();
        eng.apply(new Player(), body, FLAT_MAGIC, 1_000L);
        eng.apply(new Player(), mob, FLAT_MAGIC, 1_000L);

        assertEquals(35, body.spellBaseDamageBonusDone(126));
        assertEquals(35, mob.spellBaseDamageBonusDone(126), "an enemy as well");

        eng.auras().unapply(body, FLAT_MAGIC);
        assertEquals(0, body.spellBaseDamageBonusDone(126));
    }

    private static Creature petBody() {
        Creature body = new Creature();
        body.playerControlledPet = true;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        return body;
    }
}
