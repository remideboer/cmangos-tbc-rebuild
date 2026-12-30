package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.entity.WornKinds;
import org.tbc.world.training.FreeEquipment;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.content.CombatRatings;
import org.tbc.world.content.WeaponSkills;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeleeTableTest {
    @Test
    void tpSl12MeleeTableOneRoll() {
        Player a = new Player();
        a.level = 1;
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(MeleeTable.Outcome.MISS, table(0.01).rollOne(a, v, 1, 3).outcome());
        assertEquals(MeleeTable.Outcome.DODGE, table(0.06).rollOne(a, v, 1, 3).outcome());
        assertEquals(MeleeTable.Outcome.PARRY, table(0.11).rollOne(a, v, 1, 3).outcome());
        assertEquals(MeleeTable.Outcome.BLOCK, table(0.16).rollOne(a, v, 1, 3).outcome());
        assertEquals(MeleeTable.Outcome.HIT, table(0.50).rollOne(a, v, 2, 2).outcome());
        a.level = 11;
        v.level = 11;
        assertEquals(MeleeTable.Outcome.GLANCE, table(0.22).rollOne(a, v, 1, 3).outcome());
        assertEquals(MeleeTable.Outcome.HIT, table(0.50).rollOne(a, v, 1, 3).outcome());
        assertEquals(MeleeTable.Outcome.HIT, MeleeTable.alwaysHit().rollOne(a, v, 4, 9).outcome());
        assertEquals(4, MeleeTable.alwaysHit().rollOne(a, v, 4, 9).damage());
        boolean wide = false;
        boolean flat = false;
        for (int i = 0; i < 64; i++) {
            if (MeleeTable.roll(a, v, 4, 9).damage() > 0) {
                wide = true;
            }
            if (MeleeTable.roll(a, v, 2, 2).damage() > 0) {
                flat = true;
            }
            if (wide && flat) {
                break;
            }
        }
        assertTrue(wide && flat);
    }

    @Test
    void rollOneWhenNpcDefenseExceedsWeaponSkillShouldRaiseMissChance() {
        Player a = new Player();
        a.level = 1;
        Creature v = new Creature();
        v.level = 4;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 4);
        assertEquals(MeleeTable.Outcome.MISS, table(0.06).rollOne(a, v, 2, 2).outcome());
        assertEquals(MeleeTable.Outcome.DODGE, table(0.10).rollOne(a, v, 2, 2).outcome());
        v.level = 2;
        assertEquals(MeleeTable.Outcome.MISS, table(0.054).rollOne(a, v, 2, 2).outcome());
        a.level = 20;
        v.level = 11;
        assertEquals(MeleeTable.Outcome.DODGE, table(0.06).rollOne(a, v, 2, 2).outcome());
        v.level = 60;
        a.level = 1;
        assertEquals(MeleeTable.Outcome.MISS, table(0.99).rollOne(a, v, 2, 2).outcome());
        a.level = 60;
        v.level = 1;
        assertEquals(MeleeTable.Outcome.CRIT, table(0.01).rollOne(a, v, 2, 2).outcome());
        a.level = 1;
        v.level = 3;
        assertEquals(MeleeTable.Outcome.HIT, table(0.50).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenAttackerHasWeaponHitChanceShouldReduceMiss() {
        Player a = new Player();
        a.level = 1;
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        // Same-level NPC miss 5%; roll 0.045 is miss without hit.
        assertEquals(MeleeTable.Outcome.MISS, table(0.045).rollOne(a, v, 2, 2).outcome());
        a.chances.adjustWeaponHitChance(Unit.BASE_ATTACK, 1f);
        // +1% hit → miss 4%; same roll is dodge (next band).
        assertEquals(MeleeTable.Outcome.DODGE, table(0.045).rollOne(a, v, 2, 2).outcome());
        a.chances.adjustWeaponHitChance(Unit.OFF_ATTACK, 1f);
        assertEquals(MeleeTable.Outcome.DODGE, table(0.045).rollOne(a, v, 2, 2, true).outcome());
    }

    @Test
    void rollOneWhenPlayerHasOffhandWeaponShouldAddNineteenPercentMiss() {
        Player a = new Player();
        a.level = 1;
        Item off = new Item(1, 25);
        off.slot = Player.EQUIPMENT_SLOT_OFFHAND;
        off.itemClass = Player.ITEM_CLASS_WEAPON;
        a.items.put(1, off);
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(MeleeTable.Outcome.MISS, table(0.06).rollOne(a, v, 2, 2).outcome());
        assertEquals(MeleeTable.Outcome.DODGE, table(0.26).rollOne(a, v, 2, 2).outcome());
    }

    /** TP-SL34-498: Ferocity and Catlike Reflexes give a pet more than the five percent of every creature. */
    @Test
    void rollOneWhenACreatureHasMoreCritOrDodgeShouldUseIt() {
        Creature pet = new Creature();
        pet.level = 1;
        pet.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(MeleeTable.Outcome.CRIT, table(0.22).rollOne(pet, pet(), 2, 2).outcome());
        assertEquals(MeleeTable.Outcome.HIT, table(0.27).rollOne(pet, pet(), 2, 2).outcome());
        pet.chances.adjustCritChance(10);
        assertEquals(MeleeTable.Outcome.CRIT, table(0.27).rollOne(pet, pet(), 2, 2).outcome());
        Creature quick = pet();
        quick.chances.adjustDodge(9);
        assertEquals(MeleeTable.Outcome.DODGE, table(0.18).rollOne(pet, quick, 2, 2).outcome());
    }

    private static Creature pet() {
        Creature c = new Creature();
        c.level = 1;
        c.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        return c;
    }

    @Test
    void rollOneWhenNextMeleeSwingQueuedShouldSkipDualWieldMissPenalty() {
        Player a = new Player();
        a.level = 1;
        Item off = new Item(1, 25);
        off.slot = Player.EQUIPMENT_SLOT_OFFHAND;
        off.itemClass = Player.ITEM_CLASS_WEAPON;
        a.items.put(1, off);
        a.nextSwing.queueNextMeleeSwing();
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(MeleeTable.Outcome.DODGE, table(0.06).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenAttackerHasExpertiseShouldReduceDodgeAndParryNotBlock() {
        Player a = new Player();
        a.level = 1;
        a.setInt(UpdateFields.PLAYER_EXPERTISE, 20);
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(MeleeTable.Outcome.BLOCK, table(0.06).rollOne(a, v, 2, 2).outcome());
        assertEquals(MeleeTable.Outcome.HIT, table(0.11).rollOne(a, v, 2, 2).outcome());
        a.setInt(UpdateFields.PLAYER_EXPERTISE, 40);
        assertEquals(MeleeTable.Outcome.BLOCK, table(0.06).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenOffhandShouldSubtractOffhandExpertiseFromDodgeAndParry() {
        Player a = new Player();
        a.level = 1;
        a.setInt(UpdateFields.PLAYER_EXPERTISE, 20);
        a.setInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE, 0);
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(MeleeTable.Outcome.DODGE, table(0.06).rollOne(a, v, 2, 2, true).outcome());
        a.setInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE, 20);
        assertEquals(MeleeTable.Outcome.BLOCK, table(0.06).rollOne(a, v, 2, 2, true).outcome());
    }

    @Test
    void rollOneWhenNpcDefenseExceedsSkillShouldRaiseDodgeAtPointOnePerPoint() {
        Player a = new Player();
        a.level = 1;
        Creature v = new Creature();
        v.level = 4;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 4);
        assertEquals(MeleeTable.Outcome.DODGE, table(0.14).rollOne(a, v, 2, 2).outcome());
        assertEquals(MeleeTable.Outcome.PARRY, table(0.22).rollOne(a, v, 2, 2).outcome());
        v.level = 2;
        assertEquals(MeleeTable.Outcome.DODGE, table(0.08).rollOne(a, v, 2, 2).outcome());
        a.level = 20;
        v.level = 11;
        assertEquals(MeleeTable.Outcome.PARRY, table(0.07).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenAttackerSkillBeatsNpcDefenseShouldNotAddBlockBonus() {
        Player a = new Player();
        a.level = 60;
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(MeleeTable.Outcome.CRIT, table(0.01).rollOne(a, v, 2, 2).outcome());
        a.level = 1;
        v.level = 4;
        assertEquals(MeleeTable.Outcome.BLOCK, table(0.32).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenPlayerDefenseExceedsWeaponSkillShouldRaiseMissAtFourHundredths() {
        Creature a = new Creature();
        a.level = 1;
        a.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        Player v = new Player();
        v.level = 11;
        v.setHealth(100);
        assertEquals(MeleeTable.Outcome.MISS, table(0.06).rollOne(a, v, 2, 2).outcome());
        a.level = 4;
        v.level = 1;
        assertEquals(MeleeTable.Outcome.CRIT, table(0.048).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenPlayerHasFivePercentCritShouldCritAndDoubleDamage() {
        Player a = new Player();
        a.level = 1;
        a.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_CRIT_PERCENTAGE, 5f);
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        MeleeTable.Result r = table(0.22).rollOne(a, v, 2, 2);
        assertEquals(MeleeTable.Outcome.CRIT, r.outcome());
        assertEquals(4, r.damage());
        assertEquals(4, r.threat());
        assertEquals(MeleeTable.Outcome.HIT, table(0.50).rollOne(a, v, 2, 2).outcome());
        a.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_CRIT_PERCENTAGE, 200f);
        assertEquals(MeleeTable.Outcome.CRIT, table(0.22).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenOffhandShouldUseOffhandCritPercentage() {
        Player a = new Player();
        a.level = 1;
        a.setFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE, 5f);
        a.setFloat(UpdateFields.PLAYER_OFFHAND_CRIT_PERCENTAGE, 0f);
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(MeleeTable.Outcome.HIT, table(0.22).rollOne(a, v, 2, 2, true).outcome());
        a.setFloat(UpdateFields.PLAYER_OFFHAND_CRIT_PERCENTAGE, 5f);
        assertEquals(MeleeTable.Outcome.CRIT, table(0.22).rollOne(a, v, 2, 2, true).outcome());
    }

    /** TP-SL34-856: D-63, a tiger of level 30 never hit a totem of level 45. */
    @Test
    void aTotemIsAlwaysHit() {
        Creature tiger = new Creature();
        tiger.level = 30;
        Creature totem = new Creature();
        totem.level = 45;
        totem.totem = true;
        assertEquals(MeleeTable.Outcome.HIT, table(0.06).rollOne(tiger, totem, 2, 2).outcome());
        assertEquals(0, MeleeTable.missChance(tiger, totem) + MeleeTable.dodgeChance(tiger, totem, false)
                + MeleeTable.parryChance(tiger, totem, false) + MeleeTable.blockChance(tiger, totem));
        totem.totem = false;
        assertEquals(MeleeTable.Outcome.MISS, table(0.06).rollOne(tiger, totem, 2, 2).outcome());
    }

    /** TP-SL34-857: a pet gains 0.04% for each point of defense like a player, not the bonus of an enemy. */
    @Test
    void aPetAvoidsBlowsLikeAPlayer() {
        Creature tiger = new Creature();
        tiger.level = 30;
        Creature pet = new Creature();
        pet.level = 40;
        double enemyMisses = MeleeTable.missChance(tiger, pet);
        double enemyParries = MeleeTable.parryChance(tiger, pet, false);
        pet.playerControlledPet = true;
        assertEquals(0.05 + 50 * 0.0004, MeleeTable.missChance(tiger, pet), 0.0001);
        assertEquals(0.05 + 50 * 0.0004, MeleeTable.dodgeChance(tiger, pet, false), 0.0001);
        assertEquals(0.05 + 50 * 0.0004, MeleeTable.parryChance(tiger, pet, false), 0.0001);
        pet.playerControlledPet = false;
        pet.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        assertEquals(0.05 + 50 * 0.0004, MeleeTable.missChance(tiger, pet), 0.0001);
        assertTrue(enemyMisses > 0.29 && enemyParries > 0.34, enemyMisses + " " + enemyParries);
    }

    /** TP-SL34-862: 20% from level 30, less below it, more from a higher enemy, at most 40%. */
    @Test
    void theChanceToBeDazedGrowsWithTheLevel() {
        assertEquals(0.20, dazeChance(30, 30), 0.0001);
        assertEquals(0.20, dazeChance(70, 70), 0.0001);
        assertEquals(0.07, dazeChance(10, 10), 0.0001);
        assertEquals(0.224, dazeChance(33, 30), 0.0001);
        assertEquals(0.40, dazeChance(70, 30), 0.0001);
        assertEquals(0, dazeChance(1, 40), 0.0001);
        assertTrue(table(0.19).dazes(leveled(30), leveled(30)));
        assertFalse(table(0.21).dazes(leveled(30), leveled(30)));
    }

    private static double dazeChance(int attacker, int victim) {
        return MeleeTable.dazeChance(leveled(attacker), leveled(victim));
    }

    private static Creature leveled(int level) {
        Creature c = new Creature();
        c.level = level;
        return c;
    }

    /** TP-SL34-867: a companion has the chances of its character, with the buffs of the body on top. */
    @Test
    void aCompanionAvoidsBlowsLikeItsCharacter() {
        Creature foe = leveled(10);
        Creature body = leveled(10);
        body.playerControlledPet = true;
        body.representedCharacter = new Player();
        body.chances.adjustDodge(3f);
        body.chances.adjustParry(3f);
        assertEquals(0.03, MeleeTable.dodgeChance(foe, body, false), 0.0001);
        assertEquals(0, MeleeTable.parryChance(foe, body, false), 0.0001);
        body.representedCharacter.setFloat(UpdateFields.PLAYER_PARRY_PERCENTAGE, 5f);
        assertEquals(0.08, MeleeTable.parryChance(foe, body, false), 0.0001);
        body.representedCharacter.setFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE, 12f);
        body.chances.adjustCritChance(4f);
        assertEquals(0.16, MeleeTable.critChance(body, foe, false), 0.0001);
        assertEquals(0.04, MeleeTable.critChance(body, foe, true), 0.0001);
    }

    /** creature_template.ExtraFlags 0x4 and 0x10. */
    @Test
    void aCreatureThatCannotParryOrBlockDoesNot() {
        Creature a = new Creature();
        Creature v = new Creature();
        a.level = 10;
        v.level = 10;
        v.extraFlags = 0x14;
        assertEquals(0, MeleeTable.parryChance(a, v, false) + MeleeTable.blockChance(a, v));
        assertEquals(0.05, MeleeTable.dodgeChance(a, v, false), 0.0001);
    }

    @Test
    void rollOneWhenPlayerVsNpcAboveLevel10ShouldGlanceAtTenPlusDefenseMinusSkill() {
        Player a = new Player();
        a.level = 1;
        Creature v = new Creature();
        v.level = 11;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 11);
        assertEquals(MeleeTable.Outcome.MISS, table(0.22).rollOne(a, v, 2, 2).outcome());
        assertEquals(MeleeTable.Outcome.PARRY, table(0.50).rollOne(a, v, 2, 2).outcome());
        assertEquals(MeleeTable.Outcome.GLANCE, table(0.81).rollOne(a, v, 2, 2).outcome());
        v.level = 20;
        assertEquals(MeleeTable.Outcome.PARRY, table(0.99).rollOne(a, v, 2, 2).outcome());
        assertEquals(1.0, MeleeTable.glanceChance(a, v), 1e-9);
        a.level = 20;
        v.level = 11;
        assertEquals(MeleeTable.Outcome.HIT, table(0.50).rollOne(a, v, 2, 2).outcome());
        Creature npc = new Creature();
        npc.level = 1;
        Player defender = new Player();
        defender.level = 11;
        assertEquals(MeleeTable.Outcome.CRIT, table(0.08).rollOne(npc, defender, 2, 2).outcome());
        Player other = new Player();
        other.level = 11;
        assertEquals(MeleeTable.Outcome.HIT, table(0.22).rollOne(a, other, 2, 2).outcome());
    }

    /** TP-SL34-1065 */
    @Test
    void companionsAndPetsGlanceAndAreCrushedAsPlayers() {
        Creature enemy = new Creature();
        enemy.level = 73;
        Creature pet = new Creature();
        pet.level = 70;
        pet.playerControlledPet = true;
        assertEquals(0.25, MeleeTable.glanceChance(pet, enemy), 0.0001);
        assertEquals(0.15, MeleeTable.crushChance(enemy, pet), 0.0001);
        assertEquals(0, MeleeTable.crushChance(pet, enemy));
        assertEquals(0, MeleeTable.glanceChance(enemy, pet));
        Creature other = new Creature();
        other.level = 60;
        assertEquals(0, MeleeTable.crushChance(enemy, other), "enemies among each other");
        assertEquals(0, MeleeTable.glanceChance(other, enemy));
        Creature mage = new Creature();
        mage.level = 29;
        mage.playerControlledPet = true;
        mage.representedCharacter = new Player();
        mage.representedCharacter.level = 29;
        mage.representedCharacter.clazz = Player.CLASS_MAGE;
        enemy.level = 29;
        assertEquals(0.29, MeleeTable.glanceChance(mage, enemy), 0.0001);
    }

    /** Unit::CalculateEffectiveGlanceChance caps the skill at that of the level. */
    @Test
    void weaponSkillAboveTheLevelDoesNotStopGlancingBlows() {
        Player a = seventy();
        Creature boss = new Creature();
        boss.level = 73;
        rating(a, CombatRatings.CR_WEAPON_SKILL_MAINHAND, 40);
        assertEquals(0.25, MeleeTable.glanceChance(a, boss), 0.0001);
    }

    @Test
    void rollOneWhenWandUserBelow30ShouldGlanceAtLevelPlusDefenseMinusSkill() {
        Creature v = new Creature();
        v.level = 29;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 29);
        Player mage = new Player();
        mage.level = 29;
        mage.clazz = Player.CLASS_MAGE;
        assertEquals(MeleeTable.Outcome.GLANCE, table(0.35).rollOne(mage, v, 2, 2).outcome());
        Player priest = new Player();
        priest.level = 29;
        priest.clazz = Player.CLASS_PRIEST;
        assertEquals(MeleeTable.Outcome.GLANCE, table(0.35).rollOne(priest, v, 2, 2).outcome());
        Player warlock = new Player();
        warlock.level = 29;
        warlock.clazz = Player.CLASS_WARLOCK;
        assertEquals(MeleeTable.Outcome.GLANCE, table(0.35).rollOne(warlock, v, 2, 2).outcome());
        Player warrior = new Player();
        warrior.level = 29;
        warrior.clazz = 1;
        assertEquals(MeleeTable.Outcome.HIT, table(0.35).rollOne(warrior, v, 2, 2).outcome());
        mage.level = 30;
        Creature v30 = new Creature();
        v30.level = 30;
        v30.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 30);
        assertEquals(MeleeTable.Outcome.HIT, table(0.35).rollOne(mage, v30, 2, 2).outcome());
    }

    @Test
    void rollOneWhenGlanceShouldScaleDamageBetweenLowAndHighEnds() {
        Player a = new Player();
        a.level = 11;
        Creature v = new Creature();
        v.level = 11;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 11);
        MeleeTable.Result same = table(0.22).rollOne(a, v, 100, 100);
        assertEquals(MeleeTable.Outcome.GLANCE, same.outcome());
        assertEquals(91, same.damage());
        assertEquals(91, same.threat());
        a.level = 12;
        MeleeTable.Result skillAhead = table(0.22).rollOne(a, v, 100, 100);
        assertEquals(MeleeTable.Outcome.GLANCE, skillAhead.outcome());
        assertEquals(100, skillAhead.damage());
        a.level = 1;
        MeleeTable.Result yellow = table(0.85).rollOne(a, v, 100, 100);
        assertEquals(MeleeTable.Outcome.GLANCE, yellow.outcome());
        assertEquals(1, yellow.damage());
        Player mage = new Player();
        mage.level = 11;
        mage.clazz = Player.CLASS_MAGE;
        MeleeTable.Result caster = table(0.22).rollOne(mage, v, 100, 100);
        assertEquals(MeleeTable.Outcome.GLANCE, caster.outcome());
        assertEquals(60, caster.damage());
        assertEquals(60, caster.threat());
    }

    @Test
    void rollOneWhenPlayerVictimHasNoAvoidRatingShouldSkipDodgeParryBlock() {
        Creature a = new Creature();
        a.level = 1;
        a.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        Player v = new Player();
        v.level = 1;
        v.setHealth(100);
        assertEquals(MeleeTable.Outcome.CRIT, table(0.06).rollOne(a, v, 2, 2).outcome());
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_DODGE_PERCENTAGE, 5f);
        assertEquals(MeleeTable.Outcome.DODGE, table(0.06).rollOne(a, v, 2, 2).outcome());
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_DODGE_PERCENTAGE, 0f);
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_PARRY_PERCENTAGE, 5f);
        assertEquals(MeleeTable.Outcome.PARRY, table(0.06).rollOne(a, v, 2, 2).outcome());
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_PARRY_PERCENTAGE, 0f);
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_BLOCK_PERCENTAGE, 5f);
        assertEquals(MeleeTable.Outcome.BLOCK, table(0.06).rollOne(a, v, 2, 2).outcome());
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_DODGE_PERCENTAGE, 200f);
        assertEquals(MeleeTable.Outcome.DODGE, table(0.06).rollOne(a, v, 2, 2).outcome());
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_DODGE_PERCENTAGE, 0f);
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_BLOCK_PERCENTAGE, 200f);
        assertEquals(MeleeTable.Outcome.BLOCK, table(0.06).rollOne(a, v, 2, 2).outcome());
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_BLOCK_PERCENTAGE, 0f);
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_DODGE_PERCENTAGE, 0.004f);
        assertEquals(MeleeTable.Outcome.CRIT, table(0.06).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenBlockShouldSubtractShieldBlockValue() {
        Creature a = new Creature();
        a.level = 1;
        a.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        Player v = new Player();
        v.level = 1;
        v.setFloat(UpdateFields.PLAYER_BLOCK_PERCENTAGE, 5f);
        v.setInt(UpdateFields.PLAYER_SHIELD_BLOCK, 4);
        MeleeTable.Result partial = table(0.06).rollOne(a, v, 10, 10);
        assertEquals(MeleeTable.Outcome.BLOCK, partial.outcome());
        assertEquals(6, partial.damage());
        assertEquals(6, partial.threat());
        assertEquals(4, partial.blocked());
        v.setInt(UpdateFields.PLAYER_SHIELD_BLOCK, 20);
        MeleeTable.Result full = table(0.06).rollOne(a, v, 10, 10);
        assertEquals(MeleeTable.Outcome.BLOCK, full.outcome());
        assertEquals(0, full.damage());
        assertEquals(0, full.threat());
        assertEquals(10, full.blocked());
    }

    /** TP-SL34-609: Shield Block and Nimble Reflexes of an enemy. */
    @Test
    void rollOneWhenCreatureHasBlockOrParryAuraShouldBlockOrParry() {
        Player a = new Player();
        a.level = 60;
        Creature v = new Creature();
        v.level = 60;
        v.setInt(UpdateFields.UNIT_FIELD_STAT0, 100);
        double parry = MeleeTable.parryChance(a, v, false);
        double block = MeleeTable.blockChance(a, v);
        v.chances.adjustParry(50);
        assertEquals(parry + 0.5, MeleeTable.parryChance(a, v, false), 0.0001);
        v.chances.adjustParry(-50);
        v.chances.adjustBlock(75);
        assertEquals(parry, MeleeTable.parryChance(a, v, false), 0.0001);
        assertEquals(block + 0.75, MeleeTable.blockChance(a, v), 0.0001);
        MeleeTable.Result r = table(0.7).rollOne(a, v, 100, 100);
        assertEquals(MeleeTable.Outcome.BLOCK, r.outcome());
        assertEquals(35, r.blocked(), "half its level, and a twentieth of its strength");
        assertEquals(65, r.damage());
    }

    @Test
    void rollOneWhenSittingPlayerShouldForceRemainingTableToCrit() {
        Creature a = new Creature();
        a.level = 1;
        a.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        Player v = new Player();
        v.level = 1;
        v.setHealth(100);
        v.posture.sit();
        assertEquals(MeleeTable.Outcome.MISS, table(0.01).rollOne(a, v, 2, 2).outcome());
        MeleeTable.Result r = table(0.06).rollOne(a, v, 2, 2);
        assertEquals(MeleeTable.Outcome.CRIT, r.outcome());
        assertEquals(4, r.damage());
        v.posture.stand();
        v.setFloat(org.tbc.world.net.wow8606.UpdateFields.PLAYER_DODGE_PERCENTAGE, 5f);
        assertEquals(MeleeTable.Outcome.DODGE, table(0.06).rollOne(a, v, 2, 2).outcome());
    }

    @Test
    void rollOneWhenCreatureShouldUseFivePercentBaseCrit() {
        Creature a = new Creature();
        a.level = 1;
        a.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        Player v = new Player();
        v.level = 1;
        v.setHealth(100);
        MeleeTable.Result r = table(0.06).rollOne(a, v, 2, 2);
        assertEquals(MeleeTable.Outcome.CRIT, r.outcome());
        assertEquals(4, r.damage());
    }

    @Test
    void rollOneWhenNpcSkillDeficitAtLeast15ShouldCrushAt150Percent() {
        Creature a = new Creature();
        a.level = 4;
        a.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 4);
        Player v = new Player();
        v.level = 1;
        MeleeTable.Result r = table(0.22).rollOne(a, v, 2, 2);
        assertEquals(MeleeTable.Outcome.CRUSH, r.outcome());
        assertEquals(3, r.damage());
        assertEquals(3, r.threat());
        assertEquals(MeleeTable.Outcome.HIT, table(0.50).rollOne(a, v, 2, 2).outcome());
        a.level = 1;
        assertEquals(MeleeTable.Outcome.HIT, table(0.30).rollOne(a, v, 2, 2).outcome());
        Creature other = new Creature();
        other.level = 4;
        a.level = 4;
        assertEquals(MeleeTable.Outcome.HIT, table(0.30).rollOne(a, other, 2, 2).outcome());
    }

    @Test
    void rollOneWhenVictimIsEvadingShouldReturnEvade() {
        Player a = new Player();
        a.level = 1;
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        v.evading = true;
        MeleeTable.Result r = table(0.99).rollOne(a, v, 2, 2);
        assertEquals(MeleeTable.Outcome.EVADE, r.outcome());
        v.evading = false;
        v.evadeTimerMs = Combat.EVADE_TIMER_MS;
        r = table(0.99).rollOne(a, v, 2, 2);
        assertEquals(MeleeTable.Outcome.EVADE, r.outcome());
        assertEquals(0, r.damage());
        assertEquals(0, r.threat());
    }

    /**
     * TP-SL12-003 — player weapon/defense skillValue feeds the hit table (not only level×5).
     * Unarmed skill 1 vs L1 NPC: defense−skill = 4 → +0.4% miss (5.4%); roll 0.052 is miss.
     * At skill 5 (cap): miss stays 5%; same roll is dodge.
     */
    @Test
    void tpSl12WeaponSkillValueShouldAffectMissVsNpc() {
        Player a = new Player();
        a.level = 1;
        a.skills.learnSkill(WeaponSkills.SKILL_UNARMED, 1, 5, 0);
        Creature v = new Creature();
        v.level = 1;
        v.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        assertEquals(4, MeleeTable.defenseSkill(v, a) - MeleeTable.weaponSkill(a, v, false));
        assertEquals(MeleeTable.Outcome.MISS, table(0.052).rollOne(a, v, 2, 2).outcome());
        a.skills.learnSkill(WeaponSkills.SKILL_UNARMED, 5, 5, 0);
        assertEquals(0, MeleeTable.defenseSkill(v, a) - MeleeTable.weaponSkill(a, v, false));
        assertEquals(MeleeTable.Outcome.DODGE, table(0.052).rollOne(a, v, 2, 2).outcome());
    }

    /** TP-SL12-003 — player defense skill below cap raises creature miss vs that player. */
    @Test
    void tpSl12DefenseSkillValueShouldAffectMissFromCreature() {
        Creature a = new Creature();
        a.level = 1;
        a.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        Player v = new Player();
        v.level = 1;
        v.setHealth(100);
        v.skills.learnSkill(WeaponSkills.SKILL_DEFENSE, 1, 5, 0);
        // defense 1 − creature skill 5 = −4 → miss 5 − 0.16 = 4.84%; roll 0.048 is miss
        assertEquals(MeleeTable.Outcome.MISS, table(0.048).rollOne(a, v, 2, 2).outcome());
        v.skills.learnSkill(WeaponSkills.SKILL_DEFENSE, 5, 5, 0);
        // At cap: miss 5%; roll 0.051 clears miss → creature 5% crit
        assertEquals(MeleeTable.Outcome.CRIT, table(0.051).rollOne(a, v, 2, 2).outcome());
    }

    /** Unlearned combat skills still use level×5 so create-time defaults match prior table. */
    @Test
    void weaponSkillWhenUnlearnedShouldFallBackToLevelTimesFive() {
        Player a = new Player();
        a.level = 11;
        Creature v = new Creature();
        v.level = 11;
        assertEquals(55, MeleeTable.weaponSkill(a, v, false));
        assertEquals(55, MeleeTable.defenseSkill(a, v));
    }

    /** The claws of a druid need no practice: the staff in the hands does not count. */
    @Test
    void clawsShouldAlwaysBeFullySkilled() {
        Player a = new Player();
        a.level = 40;
        a.skills.setSkill(0, org.tbc.world.content.WeaponSkills.SKILL_UNARMED, 1, 200);
        Creature v = new Creature();
        assertEquals(1, MeleeTable.weaponSkill(a, v, false));
        a.attackTimes.form(2_500);
        assertEquals(200, MeleeTable.weaponSkill(a, v, false));
    }

    @Test
    void aBlowTouchesItsVictimAlsoThroughAShield() {
        MeleeTable.Result hit = new MeleeTable.Result(MeleeTable.Outcome.HIT, 10, 10, 0);
        assertTrue(hit.struck());
        assertTrue(hit.after(0, 10).struck());
        assertFalse(hit.after(0, 0).struck());
    }

    /** PvP uses max(skill, skillMax) for both weapon and defense. */
    @Test
    void weaponSkillWhenVsPlayerShouldUseSkillMax() {
        Player a = new Player();
        a.level = 1;
        a.skills.learnSkill(WeaponSkills.SKILL_UNARMED, 1, 5, 0);
        Player v = new Player();
        v.level = 1;
        v.skills.learnSkill(WeaponSkills.SKILL_DEFENSE, 2, 5, 0);
        assertEquals(5, MeleeTable.weaponSkill(a, v, false));
        assertEquals(5, MeleeTable.defenseSkill(v, a));
    }

    @Test
    void missChanceWhenClasslessUntrainedWeaponShouldAddConfiguredPenalty() {
        org.tbc.world.classless.ClasslessConfig.reset();
        Player a = new Player();
        a.clazz = org.tbc.world.classless.ClasslessConfig.CLASS_CLASSLESS;
        a.level = 1;
        Item sword = new Item(1, 25);
        sword.itemClass = Player.ITEM_CLASS_WEAPON;
        sword.subClass = 7;
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        a.items.put(1, sword);
        Creature v = new Creature();
        v.level = 1;
        double untrained = MeleeTable.missChance(a, v, false);
        a.addWeaponProficiency(1 << 7);
        double trained = MeleeTable.missChance(a, v, false);
        assertTrue(untrained >= trained + 0.049);
        org.tbc.world.classless.ClasslessConfig.reset();
    }

    /** TP-SL26-333 — attacker SPELL_AURA_MOD_ENEMY_DODGE adjusts dodge chance. */
    @Test
    void dodgeWhenEnemyDodgeAuraShouldShiftChance() {
        Player a = new Player();
        a.level = 1;
        Creature v = new Creature();
        v.level = 1;
        double base = MeleeTable.dodgeChance(a, v, false);
        a.chances.applyEnemyDodgeMod(-2, true);
        assertEquals(base - 0.02, MeleeTable.dodgeChance(a, v, false), 0.0001);
    }

    /** TP-SL34-181 — hit, weapon skill and defense rating at level 70 against a boss of 73. */
    @Test
    void ratingsShouldMoveTheHitTable() {
        Player a = seventy();
        Creature boss = new Creature();
        boss.level = 73;
        double miss = MeleeTable.missChance(a, boss);
        rating(a, CombatRatings.CR_HIT_MELEE, 47);
        assertEquals(miss - 0.0298, MeleeTable.missChance(a, boss), 0.0001);
        rating(a, CombatRatings.CR_WEAPON_SKILL_MAINHAND, 20);
        assertEquals(355, MeleeTable.weaponSkill(a, boss, false));
        assertEquals(350, MeleeTable.weaponSkill(a, boss, true));

        Player tank = seventy();
        tank.setFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE, 10f);
        assertEquals(0.15, MeleeTable.crushChance(boss, tank), 0.0001);
        double struck = MeleeTable.missChance(boss, tank);
        double crit = MeleeTable.critChance(boss, tank, false);
        double dodge = MeleeTable.dodgeChance(boss, tank, false);
        rating(tank, CombatRatings.CR_DEFENSE_SKILL, 332);
        assertEquals(490, MeleeTable.defenseSkill(tank, boss));
        assertEquals(struck + 0.056, MeleeTable.missChance(boss, tank), 0.0001);
        assertEquals(crit - 0.056, MeleeTable.critChance(boss, tank, false), 0.0001, "490 defense stops the crits");
        assertEquals(0, MeleeTable.critChance(boss, tank, false), 0.0001);
        assertEquals(0.15, MeleeTable.crushChance(boss, tank), 0.0001, "defense does not stop crushing blows");
        assertEquals(dodge + 0.056, MeleeTable.dodgeChance(boss, tank, false), 0.0001);
        tank.defenseShown = 5.6f;
        tank.setFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE, 15.6f);
        assertEquals(dodge + 0.056, MeleeTable.dodgeChance(boss, tank, false), 0.0001, "and is not counted twice");
    }

    /** TP-SL34-181 — ten percent of resilience: ten percent fewer crits that do a fifth less. */
    @Test
    void resilienceShouldMakeCritsRarerAndWeaker() {
        Player a = seventy();
        a.setFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE, 30f);
        Player victim = seventy();
        assertEquals(0.30, MeleeTable.critChance(a, victim, false), 0.0001);
        assertEquals(200, CritRules.damage(a, victim, 100, 2f, CritRules.Blow.MELEE, 1));
        rating(victim, CombatRatings.CR_CRIT_TAKEN_MELEE, 394);
        assertEquals(0.2, MeleeTable.critChance(a, victim, false), 0.0005);
        assertEquals(160, CritRules.damage(a, victim, 100, 2f, CritRules.Blow.MELEE, 1));
        rating(victim, CombatRatings.CR_CRIT_TAKEN_MELEE, 3_940);
        assertEquals(150, CritRules.damage(a, victim, 100, 2f, CritRules.Blow.MELEE, 1), "never more than a quarter off");
        assertEquals(200, CritRules.damage(a, victim, 100, 2f, CritRules.Blow.RANGED, 1));
        victim.chances.applyAttackerSpellCritChanceMod(4, 10, true);
        assertEquals(10f, CritRules.chance(victim, CritRules.Blow.SPELL, 4));
        assertEquals(0f, CritRules.chance(victim, CritRules.Blow.SPELL, 2));
    }

    private static Player seventy() {
        Player p = new Player();
        p.level = 70;
        return p;
    }

    private static void rating(Player p, int rating, int amount) {
        p.setInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + rating, amount);
    }

    /** TP-SL26-331 — attacker SPELL_AURA_MOD_COMBAT_RESULT_CHANCE adjusts avoid chances. */
    @Test
    void dodgeParryBlockWhenCombatResultAuraShouldShiftChance() {
        Player a = new Player();
        a.level = 1;
        Creature v = new Creature();
        v.level = 1;
        double dodgeBase = MeleeTable.dodgeChance(a, v, false);
        double parryBase = MeleeTable.parryChance(a, v, false);
        double blockBase = MeleeTable.blockChance(a, v);
        a.chances.applyCombatResultChanceMod(Unit.VICTIMSTATE_DODGE, -2, true);
        a.chances.applyCombatResultChanceMod(Unit.VICTIMSTATE_PARRY, -2, true);
        a.chances.applyCombatResultChanceMod(Unit.VICTIMSTATE_BLOCKS, 3, true);
        assertEquals(dodgeBase - 0.02, MeleeTable.dodgeChance(a, v, false), 0.0001);
        assertEquals(parryBase - 0.02, MeleeTable.parryChance(a, v, false), 0.0001);
        assertEquals(blockBase + 0.03, MeleeTable.blockChance(a, v), 0.0001);
        a.chances.applyCombatResultChanceMod(Unit.VICTIMSTATE_BLOCKS, 3, false);
        a.chances.applyCombatResultChanceMod(Unit.VICTIMSTATE_BLOCKS, -100, true);
        assertEquals(0, MeleeTable.blockChance(a, v), 0.0001);
        a.chances.applyCombatResultChanceMod(Unit.VICTIMSTATE_BLOCKS, -100, false);
        a.chances.applyCombatResultChanceMod(Unit.VICTIMSTATE_BLOCKS, 200, true);
        assertEquals(1, MeleeTable.blockChance(a, v), 0.0001);
    }

    /** TP-SL34-624 */
    @Test
    void missChanceWhenACompanionHoldsTwoWeaponsShouldRiseAsForAPlayer() {
        Player character = new Player();
        Creature body = new Creature();
        body.level = 1;
        Creature v = new Creature();
        v.level = 1;
        double plain = MeleeTable.missChance(body, v, false);
        body.representedCharacter = character;
        assertEquals(plain, MeleeTable.missChance(body, v, false), 0.0001);
        Item off = new Item(1, 25);
        off.itemClass = Player.ITEM_CLASS_WEAPON;
        off.slot = Player.EQUIPMENT_SLOT_OFFHAND;
        character.items.put(1, off);
        assertEquals(plain + 0.19, MeleeTable.missChance(body, v, false), 0.0001);
        assertEquals(plain + 0.19, MeleeTable.missChance(body, v, true), 0.0001);
        character.nextSwing.queueNextMeleeSwing();
        assertEquals(plain, MeleeTable.missChance(body, v, false), 0.0001);
        character.nextSwing.consumeNextMeleeSwing();
        body.totem = true;
        assertEquals(plain, MeleeTable.missChance(body, v, false), 0.0001);
    }

    /** TP-SL34-785 */
    @Test
    void anUntrainedWeaponMissesMoreNeverCritsAndGlancesAsAlways() {
        FreeEquipment.setEnabled(true);
        try {
            Player a = new Player();
            a.level = 20;
            a.addWeaponProficiency(1 << 7);
            a.setFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE, 40f);
            a.setFloat(UpdateFields.PLAYER_OFFHAND_CRIT_PERCENTAGE, 40f);
            Creature v = new Creature();
            v.level = 20;
            double glance = MeleeTable.glanceChance(a, v);
            a.worn = new WornKinds(0, false, 4, 4, WornKinds.EMPTY);
            assertEquals(0.15, MeleeTable.missChance(a, v, false), 0.0001);
            assertEquals(0, MeleeTable.critChance(a, v, false));
            assertEquals(0, MeleeTable.critChance(a, v, true));
            assertEquals(glance, MeleeTable.glanceChance(a, v), 0.0001);

            Player sitting = new Player();
            sitting.level = 20;
            sitting.posture.sit();
            assertEquals(MeleeTable.Outcome.HIT, table(0.99).rollOne(a, sitting, 2, 2, false).outcome());
            assertEquals(MeleeTable.Outcome.HIT, table(0.99).rollOne(a, sitting, 2, 2, true).outcome());

            Creature body = new Creature();
            body.level = 20;
            body.representedCharacter = a;
            assertEquals(0.15, MeleeTable.missChance(body, v, false), 0.0001, "a companion too");
            assertEquals(0, MeleeTable.critChance(body, v, false));
        } finally {
            FreeEquipment.setEnabled(false);
        }
    }

    /** TP-SL34-1138: a companion that never trained misses more, but not so much that it is useless. */
    @Test
    void theSkillOfACompanionCountsWithinLimits() {
        Player character = new Player();
        character.level = 20;
        character.skills.setSkill(0, WeaponSkills.SKILL_UNARMED, 100, 100);
        character.skills.setSkill(1, WeaponSkills.SKILL_DEFENSE, 100, 100);
        Creature body = leveled(20);
        body.representedCharacter = character;
        Creature v = leveled(20);
        double trained = MeleeTable.missChance(body, v, false);
        character.skills.setSkill(0, WeaponSkills.SKILL_UNARMED, 90, 100);
        double less = MeleeTable.missChance(body, v, false);
        assertTrue(less > trained);
        character.skills.setSkill(0, WeaponSkills.SKILL_UNARMED, 1, 100);
        double least = MeleeTable.missChance(body, v, false);
        assertTrue(least > less);
        character.skills.setSkill(0, WeaponSkills.SKILL_UNARMED, 75, 100);
        assertEquals(least, MeleeTable.missChance(body, v, false), 0.0001);
        character.attackTimes.form(2_500);
        assertEquals(trained, MeleeTable.missChance(body, v, false), 0.0001, "claws need no training");
        character.skills.setSkill(1, WeaponSkills.SKILL_DEFENSE, 1, 100);
        assertEquals(90, MeleeTable.defenseSkill(body, v));
        assertEquals(100, MeleeTable.defenseSkill(body, new Player()));
        assertEquals(1, MeleeTable.defenseSkill(character, v), "a player has no such limit");
    }

    private static MeleeTable table(double r) {
        return new MeleeTable(() -> r, (min, max) -> min >= max ? min : min);
    }
}
