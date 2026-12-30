package org.tbc.world.content;

import java.util.Set;

/**
 * How high a skill can go: with the level (five a level), or fixed, as for a language (CMaNGOS GetSkillRangeType,
 * Unit::GetSkillMaxForLevel). SkillLine.dbc is not loaded, so the skills that go with the level are listed here:
 * weapons and defense, except fist weapons, and those of the classes.
 */
public final class SkillRange {
    /** SharedDefines.h SkillType. */
    public static final int SKILL_POISONS = 40;
    public static final int SKILL_FIST_WEAPONS = 473;
    public static final int SKILL_PLATE_MAIL = 293;
    public static final int SKILL_MAIL = 413;
    public static final int SKILL_LEATHER = 414;
    public static final int SKILL_CLOTH = 415;
    public static final int SKILL_SHIELD = 433;
    /** World.cpp CONFIG_UINT32_MAX_SKILL_VALUE default. */
    public static final int MAX_SKILL_VALUE = 375;

    private static final Set<Integer> LEVEL_RANGE = Set.of(
            WeaponSkills.SKILL_SWORDS, WeaponSkills.SKILL_AXES, WeaponSkills.SKILL_BOWS,
            WeaponSkills.SKILL_GUNS, WeaponSkills.SKILL_MACES, WeaponSkills.SKILL_2H_SWORDS,
            WeaponSkills.SKILL_DEFENSE, WeaponSkills.SKILL_STAVES, WeaponSkills.SKILL_2H_MACES,
            WeaponSkills.SKILL_UNARMED, WeaponSkills.SKILL_2H_AXES, WeaponSkills.SKILL_DAGGERS,
            WeaponSkills.SKILL_THROWN, WeaponSkills.SKILL_CROSSBOWS, WeaponSkills.SKILL_WANDS,
            WeaponSkills.SKILL_POLEARMS,
            SKILL_POISONS, Content.SKILL_LOCKPICKING);

    /** SKILL_RANGE_MONO (1/1 grey bar): armor lines and Fist Weapons. Class-category lines are not listed. */
    private static final Set<Integer> MONO_RANGE = Set.of(
            SKILL_CLOTH, SKILL_LEATHER, SKILL_MAIL, SKILL_PLATE_MAIL, SKILL_SHIELD, SKILL_FIST_WEAPONS);

    private SkillRange() {
    }

    /** GetSkillRangeType(...) == SKILL_RANGE_LEVEL. */
    public static boolean isLevelRange(int skillId) {
        return LEVEL_RANGE.contains(skillId & 0xFFFF);
    }

    /** GetSkillRangeType(...) == SKILL_RANGE_MONO. */
    public static boolean isMonoRange(int skillId) {
        return MONO_RANGE.contains(skillId & 0xFFFF);
    }

    /** min(GetSkillMaxForLevel(), GetConfigMaxSkillValue()). */
    public static int maxForLevel(int level) {
        return Math.min(Math.max(1, level) * 5, MAX_SKILL_VALUE);
    }
}
