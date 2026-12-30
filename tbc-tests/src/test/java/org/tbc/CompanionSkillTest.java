package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1139 to 1141: a companion learns to fight by fighting. docs/features/companion-parity.md. In this world every chance to learn succeeds. */
class CompanionSkillTest extends NpcScriptFixture {
    private static final int LEVEL = 10;

    private Creature body;
    private Player snap;
    private Creature foe;

    @BeforeEach
    void untrained() {
        world.addSession(client.session());
        Player alt = world.characters.create(client.session().account().id(), "Rookie", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1,
                1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Rookie");
        take();
        snap.skills.learnSkill(WeaponSkills.SKILL_UNARMED, 1, LEVEL * 5, 0);
        snap.skills.learnSkill(WeaponSkills.SKILL_DEFENSE, 1, LEVEL * 5, 0);
        snap.level = LEVEL;
        body.level = LEVEL;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5_000);
        body.setHealth(5_000);
        foe = npc(MONSTER, 3);
        foe.level = LEVEL;
    }

    @Test
    @DisplayName("TP-SL34-1139: a blow teaches the weapon, a blow of the enemy teaches defense")
    void blowsTeach() {
        int weapon = weapon();
        world.companionAssistMelee(p, body, foe);
        assertEquals(weapon + 1, weapon());
        assertEquals(1, defense());
        world.creatureMeleeHit(foe, body);
        assertEquals(weapon + 1, weapon());
        assertEquals(2, defense());
    }

    @Test
    @DisplayName("TP-SL34-1140: a critter teaches nothing, and what was learned stays after a dismissal")
    void theLessonStays() {
        foe.creatureType = Creature.CREATURE_TYPE_CRITTER;
        int weapon = weapon();
        world.companionAssistMelee(p, body, foe);
        assertEquals(weapon, weapon());
        foe.creatureType = 7;
        body.meleeCooldownMs = 0;
        world.companionAssistMelee(p, body, foe);
        assertEquals(weapon + 1, weapon());
        assertTrue(snap.companionSavePending);
        world.companions.dismiss(world, p);
        world.companions.summon(world, p, "Rookie");
        take();
        assertEquals(weapon + 1, weapon());
    }

    @Test
    @DisplayName("TP-SL34-1141: nothing goes above the maximum of the level")
    void theLevelIsTheLimit() {
        for (int i = 0; i < LEVEL * 6; i++) {
            body.setHealth(5_000);
            world.creatureMeleeHit(foe, body);
        }
        assertEquals(LEVEL * 5, defense());
    }

    private int weapon() {
        return snap.skills.skillValue(snap.skills.weaponSkillIdForAttack(0));
    }

    private int defense() {
        return snap.skills.skillValue(WeaponSkills.SKILL_DEFENSE);
    }

    private void take() {
        body = p.companions[0].worldBody();
        snap = p.companions[0].snapshot();
    }
}
