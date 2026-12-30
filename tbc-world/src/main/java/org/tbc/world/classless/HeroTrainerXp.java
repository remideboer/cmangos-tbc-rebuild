package org.tbc.world.classless;

import org.tbc.common.Conf;
import org.tbc.world.entity.Experience;
import org.tbc.world.entity.Player;

/**
 * Custom: a Hero pays class trainers with XP of the current level instead of copper, and opens each trainer
 * list in tiers of ten levels. Off unless mangosd.conf turns it on. docs/features/hero-trainer-xp-and-tiers.md
 */
public final class HeroTrainerXp {
    public static final String ENABLE = "Hero.TrainerXp.Enable";
    public static final String PER_LEVEL = "Hero.TrainerXp.PerLevel";
    public static final String TIER_PRICE = "Hero.TrainerXp.TierPrice";
    /** 1-9, 10-19, ... 50-59 and 60-70. */
    public static final int TIERS = 7;
    private static final int TIER_LEVELS = 10;
    private static final int MIN_SPELL_PRICE = 10;
    /** At the level cap there is no XP: 1 gold for every 10 XP of a tier price. */
    private static final int COPPER_PER_XP = 1_000;

    private record Rules(boolean enabled, int perLevel, int tierPrice) {}

    private static final Rules OFF = new Rules(false, 2, 100);
    private static volatile Rules rules = OFF;

    private HeroTrainerXp() {}

    public static void configure(Conf conf) {
        rules = new Rules(conf.getBool(ENABLE, OFF.enabled), Math.max(0, conf.getInt(PER_LEVEL, OFF.perLevel)),
                Math.max(0, conf.getInt(TIER_PRICE, OFF.tierPrice)));
    }

    /** Default prices, on or off. */
    public static void setEnabled(boolean on) {
        rules = new Rules(on, OFF.perLevel, OFF.tierPrice);
    }

    public static boolean active(Player p) {
        return rules.enabled && ClasslessCharacterPolicy.isClassless(p);
    }

    /** False at the level cap: the XP bar is gone there, so a Hero pays copper. */
    public static boolean paysXp(Player p) {
        return active(p) && p.level < Experience.MAX_LEVEL;
    }

    public static int perLevel() {
        return rules.perLevel;
    }

    public static int spellPrice(int requiredLevel) {
        return Math.max(MIN_SPELL_PRICE, rules.perLevel * requiredLevel);
    }

    public static int tierOf(int requiredLevel) {
        return Math.min(TIERS, Math.max(0, requiredLevel) / TIER_LEVELS + 1);
    }

    public static int firstLevel(int tier) {
        return Math.max(1, (tier - 1) * TIER_LEVELS);
    }

    public static int lastLevel(int tier) {
        return tier >= TIERS ? Experience.MAX_LEVEL : tier * TIER_LEVELS - 1;
    }

    /** The first tier comes with the class quest. */
    public static int tierPrice(int tier) {
        return (tier - 1) * rules.tierPrice;
    }

    public static int tierPriceCopper(int tier) {
        return tierPrice(tier) * COPPER_PER_XP;
    }
}
