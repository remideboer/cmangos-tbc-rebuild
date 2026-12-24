package org.tbc.world.content;

/**
 * Rating needed for one percent, or one point of skill or expertise. The rows of gtCombatRatings.dbc for level 1 to 70
 * follow from the cost at level 60 and one curve, so no client file is needed. Player::GetRatingMultiplier is 1 / ratio.
 */
public final class CombatRatings {
    /** Unit.h CombatRating. */
    public static final int CR_WEAPON_SKILL = 0;
    public static final int CR_DEFENSE_SKILL = 1;
    public static final int CR_DODGE = 2;
    public static final int CR_PARRY = 3;
    public static final int CR_BLOCK = 4;
    public static final int CR_HIT_MELEE = 5;
    public static final int CR_HIT_RANGED = 6;
    public static final int CR_HIT_SPELL = 7;
    public static final int CR_CRIT_MELEE = 8;
    public static final int CR_CRIT_RANGED = 9;
    public static final int CR_CRIT_SPELL = 10;
    public static final int CR_CRIT_TAKEN_MELEE = 14;
    public static final int CR_CRIT_TAKEN_RANGED = 15;
    public static final int CR_CRIT_TAKEN_SPELL = 16;
    public static final int CR_HASTE_MELEE = 17;
    public static final int CR_HASTE_RANGED = 18;
    public static final int CR_HASTE_SPELL = 19;
    public static final int CR_WEAPON_SKILL_MAINHAND = 20;
    public static final int CR_WEAPON_SKILL_OFFHAND = 21;
    public static final int CR_EXPERTISE = 23;

    private static final float[] AT_LEVEL_60 = {2.5f, 1.5f, 12f, 15f, 5f, 10f, 10f, 8f, 14f, 14f, 14f, 10f, 10f, 8f,
        25f, 25f, 25f, 10f, 10f, 10f, 2.5f, 2.5f, 2.5f, 2.5f};
    private static final int MIN_LEVEL = 10;
    /** Defense, dodge, parry and block cost the same below this level. */
    private static final int MIN_LEVEL_DEFENSIVE = 34;
    private static final int MAX_LEVEL = 70;

    private CombatRatings() {
    }

    public static float ratio(int rating, int level) {
        boolean defensive = rating >= CR_DEFENSE_SKILL && rating <= CR_BLOCK;
        int l = Math.min(Math.max(level, defensive ? MIN_LEVEL_DEFENSIVE : MIN_LEVEL), MAX_LEVEL);
        return AT_LEVEL_60[rating] * (l <= 60 ? (l - 8) / 52f : 82f / (262 - 3 * l));
    }

    /** Player::GetRatingBonusValue. */
    public static float bonusValue(int amount, int rating, int level) {
        return Math.max(0, amount) / ratio(rating, level);
    }
}
