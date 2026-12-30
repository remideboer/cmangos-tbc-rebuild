package org.tbc.world.content;

import org.tbc.world.combat.XpFormulas;
import org.tbc.world.entity.Experience;

/** Flat quest XP by nameplate color. At max level the original RewMoneyMaxLevel is scaled by that color. */
public final class QuestXp {
    private static final int GRAY = 1;
    private static final int GREEN = 10;
    private static final int YELLOW = 25;
    private static final int ORANGE = 60;
    private static final int RED = 150;

    private QuestXp() {}

    public static int xpValue(int playerLevel, int questLevel, int rewMoneyMaxLevel) {
        return colorXp(playerLevel, questLevel);
    }

    /** Negative quest level is the player's own level, which is yellow. */
    public static int colorXp(int playerLevel, int questLevel) {
        int level = questLevel < 0 ? playerLevel : questLevel;
        return switch (XpFormulas.nameplateBand(playerLevel, level)) {
            case 4 -> RED;
            case 3 -> ORANGE;
            case 2 -> YELLOW;
            case 1 -> GREEN;
            default -> GRAY;
        };
    }

    /** Copper at level 70. Yellow keeps RewMoneyMaxLevel; other colors scale by colorXp / 25. */
    public static int moneyAtCap(int playerLevel, int questLevel, int rewMoneyMaxLevel) {
        if (rewMoneyMaxLevel <= 0) {
            return 0;
        }
        return (int) Math.round(rewMoneyMaxLevel * (colorXp(playerLevel, questLevel) / (double) YELLOW));
    }

    /**
     * Value for the query's RewMoneyMaxLevel field. Below 70 the client turns it back into color XP.
     * At 70 the client shows it as gold.
     */
    public static int queryRewMoneyMaxLevel(int playerLevel, int questLevel, int rewMoneyMaxLevel) {
        if (playerLevel >= Experience.MAX_LEVEL) {
            return moneyAtCap(playerLevel, questLevel, rewMoneyMaxLevel);
        }
        int level = questLevel < 0 ? playerLevel : questLevel;
        return (int) Math.ceil(colorXp(playerLevel, questLevel) * divisor(level));
    }

    /** Quest::XPValue divisors, inverted so the 8606 client displays the flat color XP. */
    private static double divisor(int questLevel) {
        if (questLevel >= 65) {
            return 6.0;
        }
        if (questLevel == 64) {
            return 4.8;
        }
        if (questLevel == 63) {
            return 3.6;
        }
        if (questLevel == 62) {
            return 2.4;
        }
        if (questLevel == 61) {
            return 1.2;
        }
        return 0.6;
    }
}
