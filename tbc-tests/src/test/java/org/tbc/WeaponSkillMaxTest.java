package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.content.SkillRange;
import org.tbc.world.content.SpellTrainedSkills;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.effects.LearningEffects;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Weapon / Defense skill max follows level (context pack: .context/features/weapon-skill-max.md).
 * Oracle: CMaNGOS Player::GiveLevel / InitStatsForLevel -> UpdateSkillsForLevel, Player::_LoadSkills
 * (SKILL_RANGE_LEVEL max = GetSkillMaxForLevel() = level x 5). Current value never rises on its own.
 */
class WeaponSkillMaxTest {
    private static final Account ACC =
            new Account(1, "SKILLMAX", new byte[40], 3, 1, "Win", "x86");
    private static final int RACE_HUMAN = 1;
    private static final int CLASS_WARRIOR = 1;
    /** Spell.dbc Crossbows / Mail (weapon master and class trainer rows). */
    private static final int SPELL_CROSSBOWS = 5011;
    private static final int SPELL_MAIL = 8737;

    @Test
    void levelUpFromOneToTenRaisesWeaponAndDefenseMaxToFiftyAndSendsSkillValues() {
        WowClientDouble client = new WowClientDouble();
        Player p = loginFresh(World.inMemory(), client, "Dinger");
        p.skills.learnSkill(WeaponSkills.SKILL_SWORDS, 3, 5, 0);
        p.skills.learnSkill(WeaponSkills.SKILL_DEFENSE, 1, 5, 0);
        int swordsField = skillValueField(p, WeaponSkills.SKILL_SWORDS);

        boolean swordsSent = false;
        while (p.level < 10) {
            int before = p.level;
            int[] changed = p.experience.giveXp(xpToNextLevel(p), null);
            assertTrue(p.level > before, "giveXp must ding");
            swordsSent |= Arrays.stream(changed).anyMatch(f -> f == swordsField);
        }

        assertEquals(50, p.skills.skillMax(WeaponSkills.SKILL_SWORDS));
        assertEquals(50, p.skills.skillMax(WeaponSkills.SKILL_DEFENSE));
        assertEquals(3, p.skills.skillValue(WeaponSkills.SKILL_SWORDS), "current value does not rise on ding");
        assertEquals(1, p.skills.skillValue(WeaponSkills.SKILL_DEFENSE), "current value does not rise on ding");
        assertTrue(swordsSent, "level-up VALUES must carry the PLAYER_SKILL_INFO value word");
    }

    @Test
    void loginRecomputesStaleStoredMaxForLevelThirtyCharacter() {
        World world = World.inMemory();
        Player created = world.characters.create(ACC.id(), "Veteran", RACE_HUMAN, CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        created.level = 30;
        created.skills.learnSkill(WeaponSkills.SKILL_MACES, 7, 5, 0);
        created.skills.learnSkill(WeaponSkills.SKILL_DEFENSE, 4, 5, 0);
        world.characters.save(created);
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);

        client.login(world, created.guid);
        Player p = client.session().player();
        Map<Integer, Integer> self = client.selfCreateValues();

        int macesWord = self.get(skillValueField(p, WeaponSkills.SKILL_MACES));
        int defenseWord = self.get(skillValueField(p, WeaponSkills.SKILL_DEFENSE));
        assertEquals(150, macesWord >>> 16, "create-self max = level x 5");
        assertEquals(7, macesWord & 0xFFFF, "stored current value kept");
        assertEquals(150, defenseWord >>> 16);
        assertEquals(4, defenseWord & 0xFFFF);
    }

    @Test
    void skillLearnedAtLevelTwentyStartsAtOneOfHundredAndFollowsNextLevel() {
        WowClientDouble client = new WowClientDouble();
        Player p = loginFresh(World.inMemory(), client, "Learner");
        while (p.level < 20) {
            p.experience.giveXp(xpToNextLevel(p), null);
        }

        p.skills.learnSkill(WeaponSkills.SKILL_DAGGERS, 1, SkillRange.maxForLevel(p.level), 0);
        assertEquals(1, p.skills.skillValue(WeaponSkills.SKILL_DAGGERS));
        assertEquals(100, p.skills.skillMax(WeaponSkills.SKILL_DAGGERS));

        p.experience.giveXp(xpToNextLevel(p), null);
        assertEquals(105, p.skills.skillMax(WeaponSkills.SKILL_DAGGERS));
        assertEquals(1, p.skills.skillValue(WeaponSkills.SKILL_DAGGERS));
    }

    @Test
    void armorAndProfessionLinesAreNotLevelRange() {
        // GetSkillRangeType: armor = SKILL_RANGE_MONO, professions = SKILL_RANGE_RANK, Fist Weapons = MONO.
        assertTrue(SkillRange.isLevelRange(WeaponSkills.SKILL_DEFENSE));
        assertTrue(SkillRange.isLevelRange(WeaponSkills.SKILL_UNARMED));
        assertEquals(false, SkillRange.isLevelRange(SkillRange.SKILL_FIST_WEAPONS));
        assertEquals(false, SkillRange.isLevelRange(WeaponSkills.SKILL_FISHING));
        assertTrue(SkillRange.isMonoRange(SkillRange.SKILL_CLOTH));
        assertTrue(SkillRange.isMonoRange(SkillRange.SKILL_FIST_WEAPONS));
        assertEquals(350, SkillRange.maxForLevel(70));
    }

    @Test
    void trainerWeaponSpellAtLevelTwentyAddsSkillAtOneOfHundredAndSendsValues() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = loginFresh(world, client, "Weaponbuyer");
        while (p.level < 20) {
            p.experience.giveXp(xpToNextLevel(p), null);
        }
        // SkillLineAbility.dbc row: Crossbows spell 5011 -> skill 226, learnOnGetSkill = RACE_OR_CLASS.
        world.objectMgr.skillLineAbilities.put(SPELL_CROSSBOWS, WeaponSkills.SKILL_CROSSBOWS, 0, 0, 0, 0,
                SpellTrainedSkills.LEARN_ON_GET_RACE_OR_CLASS);
        client.clear();

        LearningEffects.learnSpell(world.spells, p, SPELL_CROSSBOWS);

        int word = client.valuesField(p.guid, skillValueField(p, WeaponSkills.SKILL_CROSSBOWS));
        assertEquals(1, word & 0xFFFF);
        assertEquals(100, word >>> 16);
    }

    @Test
    void armorSpellAddsGreyOneOfOneSkill() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = loginFresh(world, client, "Mailbuyer");
        world.objectMgr.skillLineAbilities.put(SPELL_MAIL, SkillRange.SKILL_MAIL, 0, 0, 0, 0,
                SpellTrainedSkills.LEARN_ON_GET_RACE_OR_CLASS);

        LearningEffects.learnSpell(world.spells, p, SPELL_MAIL);

        assertEquals(1, p.skills.skillValue(SkillRange.SKILL_MAIL));
        assertEquals(1, p.skills.skillMax(SkillRange.SKILL_MAIL));
    }

    @Test
    void spellWithoutLearnOnGetFlagAddsNoSkill() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = loginFresh(world, client, "Plainspell");
        world.objectMgr.skillLineAbilities.put(SPELL_CROSSBOWS, WeaponSkills.SKILL_CROSSBOWS, 0, 0, 0, 0, 0);

        LearningEffects.learnSpell(world.spells, p, SPELL_CROSSBOWS);

        assertFalse(p.skills.hasSkill(WeaponSkills.SKILL_CROSSBOWS));
    }

    @Test
    void loginShowsStoredArmorSkillAsOneOfOne() {
        World world = World.inMemory();
        Player created = world.characters.create(ACC.id(), "Leatherman", RACE_HUMAN, CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        created.level = 30;
        created.skills.learnSkill(SkillRange.SKILL_LEATHER, 1, 5, 0);
        world.characters.save(created);
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);

        client.login(world, created.guid);
        Player p = client.session().player();

        int word = client.selfCreateValues().get(skillValueField(p, SkillRange.SKILL_LEATHER));
        assertEquals(1, word & 0xFFFF);
        assertEquals(1, word >>> 16, "SKILL_RANGE_MONO stays 1/1 whatever the level");
    }

    private static Player loginFresh(World world, WowClientDouble client, String name) {
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), name, RACE_HUMAN, CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        client.login(world, created.guid);
        return client.session().player();
    }

    private static int xpToNextLevel(Player p) {
        return Math.max(1, p.getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP) - p.experience.xp);
    }

    private static int skillValueField(Player p, int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((p.getInt(base) & 0xFFFF) == want) {
                return base + 1;
            }
        }
        throw new AssertionError("skill " + skillId + " not learned");
    }
}
