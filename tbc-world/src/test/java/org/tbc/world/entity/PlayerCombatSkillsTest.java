package org.tbc.world.entity;

import org.tbc.world.content.WeaponSkills;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL12-002 — CMaNGOS UpdateSkill / UpdateCombatSkills / UpdateWeaponSkill.
 * White swing can raise weapon skill toward max; no gain at cap or missing skill.
 */
class PlayerCombatSkillsTest {
    @Test
    void updateSkillWhenBelowMaxShouldRaiseValue() {
        Player p = new Player();
        p.level = 1;
        p.skills.learnSkill(WeaponSkills.SKILL_SWORDS, 1, 5, 0);
        assertTrue(p.skills.updateSkill(WeaponSkills.SKILL_SWORDS, 1));
        assertEquals(2, p.skills.skillValue(WeaponSkills.SKILL_SWORDS));
        List<Integer> dirty = p.skills.takeDirtySkillFields();
        assertFalse(dirty.isEmpty());
        assertEquals(2, p.getInt(dirty.get(1)) & 0xFFFF);
    }

    @Test
    void updateSkillWhenAtMaxShouldNoOp() {
        Player p = new Player();
        p.skills.learnSkill(WeaponSkills.SKILL_SWORDS, 5, 5, 0);
        assertFalse(p.skills.updateSkill(WeaponSkills.SKILL_SWORDS, 1));
        assertEquals(5, p.skills.skillValue(WeaponSkills.SKILL_SWORDS));
    }

    @Test
    void updateSkillWhenMissingShouldNoOp() {
        Player p = new Player();
        assertFalse(p.skills.updateSkill(WeaponSkills.SKILL_SWORDS, 1));
    }

    @Test
    void updateCombatSkillsWhenChanceSucceedsShouldRaiseMainhandWeaponSkill() {
        Player p = new Player();
        p.level = 1;
        p.skills.learnSkill(WeaponSkills.SKILL_SWORDS, 1, 5, 0);
        Item sword = new Item(1, 25);
        sword.subClass = 7;
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        p.items.put(1, sword);

        assertTrue(p.skills.updateCombatSkills(false, Unit.BASE_ATTACK, () -> 0.0));
        assertEquals(2, p.skills.skillValue(WeaponSkills.SKILL_SWORDS));
    }

    @Test
    void updateCombatSkillsWhenUnarmedShouldRaiseUnarmedSkill() {
        Player p = new Player();
        p.level = 1;
        p.skills.learnSkill(WeaponSkills.SKILL_UNARMED, 1, 5, 0);
        assertTrue(p.skills.updateCombatSkills(false, Unit.BASE_ATTACK, () -> 0.0));
        assertEquals(2, p.skills.skillValue(WeaponSkills.SKILL_UNARMED));
    }

    @Test
    void updateCombatSkillsWhenDefenseShouldRaiseDefenseSkill() {
        Player p = new Player();
        p.level = 1;
        p.skills.learnSkill(WeaponSkills.SKILL_DEFENSE, 1, 5, 0);
        assertTrue(p.skills.updateCombatSkills(true, Unit.BASE_ATTACK, () -> 0.0));
        assertEquals(2, p.skills.skillValue(WeaponSkills.SKILL_DEFENSE));
    }

    @Test
    void updateCombatSkillsWhenAtCapShouldNoOp() {
        Player p = new Player();
        p.level = 1;
        p.skills.learnSkill(WeaponSkills.SKILL_SWORDS, 5, 5, 0);
        Item sword = new Item(1, 25);
        sword.subClass = 7;
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        p.items.put(1, sword);
        assertFalse(p.skills.updateCombatSkills(false, Unit.BASE_ATTACK, () -> 0.0));
        assertEquals(5, p.skills.skillValue(WeaponSkills.SKILL_SWORDS));
    }

    @Test
    void updateCombatSkillsWhenChanceMissesShouldLeaveSkill() {
        Player p = new Player();
        p.level = 1;
        p.skills.learnSkill(WeaponSkills.SKILL_SWORDS, 1, 5, 0);
        Item sword = new Item(1, 25);
        sword.subClass = 7;
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        p.items.put(1, sword);
        assertFalse(p.skills.updateCombatSkills(false, Unit.BASE_ATTACK, () -> 0.999));
        assertEquals(1, p.skills.skillValue(WeaponSkills.SKILL_SWORDS));
    }

    @Test
    void weaponSkillIdForAttackWhenMainhandSwordShouldBeSwords() {
        Player p = new Player();
        Item sword = new Item(1, 25);
        sword.subClass = 7;
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        p.items.put(1, sword);
        assertEquals(WeaponSkills.SKILL_SWORDS, p.skills.weaponSkillIdForAttack(Unit.BASE_ATTACK));
    }
}
