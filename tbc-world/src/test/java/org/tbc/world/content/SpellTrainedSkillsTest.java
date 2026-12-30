package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CMaNGOS Player::UpdateSpellTrainedSkills (apply) - SkillLineAbility branch. */
class SpellTrainedSkillsTest {
    private static final int SPELL_CROSSBOWS = 5011;
    private static final int SPELL_MAIL = 8737;
    private static final int SPELL_POISONS = 2842;
    private static final int RACE_OR_CLASS = SpellTrainedSkills.LEARN_ON_GET_RACE_OR_CLASS;

    @Test
    void weaponSpellAddsLevelRangeSkillAtOneOfLevelTimesFive() {
        Player p = player(20);
        SkillLineAbility sla = sla(SPELL_CROSSBOWS, WeaponSkills.SKILL_CROSSBOWS, 0, 0, RACE_OR_CLASS);

        List<Integer> fields = SpellTrainedSkills.applyAndSend(p, sla, SPELL_CROSSBOWS);

        assertEquals(2, fields.size(), "id word + value word");
        assertEquals(1, p.skills.skillValue(WeaponSkills.SKILL_CROSSBOWS));
        assertEquals(100, p.skills.skillMax(WeaponSkills.SKILL_CROSSBOWS));
    }

    @Test
    void armorSpellAddsMonoSkillAtOneOfOne() {
        Player p = player(40);
        SpellTrainedSkills.apply(p, sla(SPELL_MAIL, SkillRange.SKILL_MAIL, 0, 0, RACE_OR_CLASS), SPELL_MAIL);

        assertEquals(1, p.skills.skillValue(SkillRange.SKILL_MAIL));
        assertEquals(1, p.skills.skillMax(SkillRange.SKILL_MAIL));
    }

    @Test
    void languageSpellAddsThreeHundred() {
        Player p = player(1);
        int lang = ChrStatic.languageSkills(1)[0];
        SpellTrainedSkills.apply(p, sla(1, lang, 0, 0, RACE_OR_CLASS), 1);

        assertEquals(300, p.skills.skillMax(lang));
    }

    @Test
    void spellWithoutRaceOrClassLearnFlagAddsNothing() {
        Player p = player(10);
        List<Integer> fields = SpellTrainedSkills.applyAndSend(p,
                sla(SPELL_CROSSBOWS, WeaponSkills.SKILL_CROSSBOWS, 0, 0, 0), SPELL_CROSSBOWS);

        assertTrue(fields.isEmpty());
        assertFalse(p.skills.hasSkill(WeaponSkills.SKILL_CROSSBOWS));
    }

    @Test
    void poisonsRowWithMaxValueIsSkippedAndWithoutMaxValueLearns() {
        Player p = player(20);
        SpellTrainedSkills.apply(p, sla(SPELL_POISONS, SkillRange.SKILL_POISONS, 0, 300, 0), SPELL_POISONS);
        assertFalse(p.skills.hasSkill(SkillRange.SKILL_POISONS));

        SpellTrainedSkills.apply(p, sla(SPELL_POISONS, SkillRange.SKILL_POISONS, 0, 0, 0), SPELL_POISONS);
        assertEquals(100, p.skills.skillMax(SkillRange.SKILL_POISONS));
    }

    @Test
    void knownSkillIsNotReset() {
        Player p = player(20);
        p.skills.learnSkill(WeaponSkills.SKILL_CROSSBOWS, 42, 100, 0);

        SpellTrainedSkills.apply(p, sla(SPELL_CROSSBOWS, WeaponSkills.SKILL_CROSSBOWS, 0, 0, RACE_OR_CLASS),
                SPELL_CROSSBOWS);

        assertEquals(42, p.skills.skillValue(WeaponSkills.SKILL_CROSSBOWS));
    }

    @Test
    void rowForOtherRaceOrClassIsNotObtainable() {
        Player p = player(20);
        p.race = 1;
        p.clazz = 1;
        SkillLineAbility sla = new SkillLineAbility();
        sla.put(SPELL_CROSSBOWS, WeaponSkills.SKILL_CROSSBOWS, 0, 0, 0, 1 << 1, RACE_OR_CLASS);
        sla.put(SPELL_MAIL, SkillRange.SKILL_MAIL, 0, 0, 1 << 2, 0, RACE_OR_CLASS);

        SpellTrainedSkills.apply(p, sla, SPELL_CROSSBOWS);
        SpellTrainedSkills.apply(p, sla, SPELL_MAIL);

        assertFalse(p.skills.hasSkill(WeaponSkills.SKILL_CROSSBOWS));
        assertFalse(p.skills.hasSkill(SkillRange.SKILL_MAIL));
    }

    @Test
    void unknownRangeOrMissingInputAddsNothing() {
        Player p = player(20);
        assertTrue(SpellTrainedSkills.apply(p, sla(1, Content.SKILL_MINING, 0, 0, RACE_OR_CLASS), 1).isEmpty());
        assertTrue(SpellTrainedSkills.apply(null, new SkillLineAbility(), 1).isEmpty());
        assertTrue(SpellTrainedSkills.apply(p, null, 1).isEmpty());
        assertTrue(SpellTrainedSkills.apply(p, new SkillLineAbility(), 0).isEmpty());
    }

    private static Player player(int level) {
        Player p = new Player();
        p.level = level;
        return p;
    }

    private static SkillLineAbility sla(int spell, int skill, int min, int max, int learnOnGet) {
        SkillLineAbility s = new SkillLineAbility();
        s.put(spell, skill, min, max, 0, 0, learnOnGet);
        return s;
    }
}
