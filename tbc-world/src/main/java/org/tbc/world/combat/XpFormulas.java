package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;

/**
 * Kill experience from the nameplate color (CMaNGOS GetColorCode / GetGrayLevel), more for a skull,
 * a rare and an elite. Custom rule: docs/features/kill-xp-by-rank.md.
 */
public final class XpFormulas {
    private static final int GRAY = 0;
    private static final int GREEN = 1;
    private static final int YELLOW = 3;
    private static final int ORANGE = 5;
    private static final int RED = 8;
    private static final int SKULL = 2 * RED;

    /** From this many levels above the player the client draws a skull instead of the level. */
    private static final int SKULL_LEVELS = 10;

    // creature_template.Rank (SharedDefines.h CreatureEliteType).
    private static final int RANK_ELITE = 1;
    private static final int RANK_RARE_ELITE = 2;
    private static final int RANK_WORLD_BOSS = 3;
    private static final int RANK_RARE = 4;
    private static final int RARE_FACTOR = 2;
    private static final int ELITE_FACTOR = 3;

    private XpFormulas() {}

    /**
     * Formulas.h GetGrayLevel. Mobs at or below this level are gray.
     * Yellow still starts at player level − 2, so this only matters below that.
     */
    /** Player::isHonorOrXPTarget: a kill that is not gray. */
    public static boolean worth(int playerLevel, int victimLevel) {
        return victimLevel > grayLevel(playerLevel);
    }

    static int grayLevel(int playerLevel) {
        if (playerLevel <= 5) {
            return 0;
        }
        if (playerLevel <= 39) {
            return playerLevel - 5 - playerLevel / 10;
        }
        if (playerLevel <= 59) {
            return playerLevel - 1 - playerLevel / 5;
        }
        return playerLevel - 9;
    }

    /** Formulas.h GetColorCode. 0 gray, 1 green, 2 yellow, 3 orange, 4 red. */
    public static int nameplateBand(int playerLevel, int otherLevel) {
        if (otherLevel >= playerLevel + 5) {
            return 4;
        }
        if (otherLevel >= playerLevel + 3) {
            return 3;
        }
        if (otherLevel >= playerLevel - 2) {
            return 2;
        }
        if (otherLevel > grayLevel(playerLevel)) {
            return 1;
        }
        return 0;
    }

    /** Formulas.h GetColorCode, mapped to gray 0, green 1, yellow 3, orange 5, red 8. */
    static int xpForLevels(int playerLevel, int mobLevel) {
        return switch (nameplateBand(playerLevel, mobLevel)) {
            case 4 -> RED;
            case 3 -> ORANGE;
            case 2 -> YELLOW;
            case 1 -> GREEN;
            default -> GRAY;
        };
    }

    /** Rare double, elite triple, rare elite both. */
    static int rankFactor(int rank) {
        return switch (rank) {
            case RANK_ELITE, RANK_WORLD_BOSS -> ELITE_FACTOR;
            case RANK_RARE_ELITE -> RARE_FACTOR * ELITE_FACTOR;
            case RANK_RARE -> RARE_FACTOR;
            default -> 1;
        };
    }

    private static boolean showsSkull(int playerLevel, Creature target) {
        return target.rank == RANK_WORLD_BOSS || target.level >= playerLevel + SKULL_LEVELS;
    }

    /**
     * Color amount for this player times the rank factor. Gray stays 0 for every rank.
     * Pets and totems give nothing. Party size does not change it.
     */
    public static int gain(Player player, Creature target) {
        return gain(player.level, target);
    }

    /** The same rule for a beast, by its own level. */
    public static int gain(int level, Creature target) {
        if (target.totem || target.pet) {
            return 0;
        }
        int amount = xpForLevels(level, target.level);
        if (amount > GRAY && showsSkull(level, target)) {
            amount = SKULL;
        }
        return amount * rankFactor(target.rank);
    }
}
