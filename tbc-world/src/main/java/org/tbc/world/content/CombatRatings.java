package org.tbc.world.content;

import java.util.HashMap;
import java.util.Map;

/**
 * CMaNGOS gtCombatRatings.dbc — rating needed for 1 point of effect at level.
 * Index: cr * GT_MAX_LEVEL + level - 1. GetRatingMultiplier = 1 / ratio.
 */
public final class CombatRatings {
    public static final int GT_MAX_LEVEL = 100;
    /** Unit.h CombatRating CR_EXPERTISE. */
    public static final int CR_EXPERTISE = 23;

    /** TBC L60 / L70 rating per 1 expertise point (gtCombatRatings CR_EXPERTISE). */
    private static final float EXPERTISE_L60 = 2.34483f;
    private static final float EXPERTISE_L70 = 3.9423f;

    private final Map<Integer, Float> ratios = new HashMap<>();
    private static CombatRatings defaults;

    /** Shared seeded instance (in-memory worlds without DataDir DBC). */
    public static synchronized CombatRatings seeded() {
        if (defaults == null) {
            CombatRatings c = new CombatRatings();
            for (int level = 1; level <= 60; level++) {
                float t = (level - 1) / 59f;
                c.ratios.put(key(CR_EXPERTISE, level), lerp(1.0f, EXPERTISE_L60, t));
            }
            for (int level = 61; level <= 70; level++) {
                float t = (level - 60) / 10f;
                c.ratios.put(key(CR_EXPERTISE, level), lerp(EXPERTISE_L60, EXPERTISE_L70, t));
            }
            for (int level = 71; level <= GT_MAX_LEVEL; level++) {
                c.ratios.put(key(CR_EXPERTISE, level), EXPERTISE_L70);
            }
            defaults = c;
        }
        return defaults;
    }

    /** gtCombatRatings ratio (rating per 1 effect point); missing → 1.0f like CMaNGOS. */
    public float ratio(int combatRating, int level) {
        int lvl = Math.min(Math.max(level, 1), GT_MAX_LEVEL);
        Float r = ratios.get(key(combatRating, lvl));
        return r != null ? r : 1.0f;
    }

    /** CMaNGOS Player::GetRatingMultiplier. */
    public float multiplier(int combatRating, int level) {
        float r = ratio(combatRating, level);
        return r > 0f ? 1.0f / r : 1.0f;
    }

    /** CMaNGOS Player::GetRatingBonusValue. */
    public float bonusValue(int ratingAmount, int combatRating, int level) {
        return ratingAmount * multiplier(combatRating, level);
    }

    private static int key(int combatRating, int level) {
        return combatRating * GT_MAX_LEVEL + level - 1;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
