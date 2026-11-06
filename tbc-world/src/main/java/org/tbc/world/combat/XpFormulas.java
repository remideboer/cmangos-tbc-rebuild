package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;

/** Kill experience from the nameplate color (CMaNGOS GetColorCode / GetGrayLevel). */
public final class XpFormulas {
    private static final int GRAY = 0;
    private static final int GREEN = 1;
    private static final int YELLOW = 3;
    private static final int ORANGE = 5;
    private static final int RED = 8;

    private XpFormulas() {}

    /**
     * Formulas.h GetGrayLevel. Mobs at or below this level are gray.
     * Yellow still starts at player level − 2, so this only matters below that.
     */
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

    /** Formulas.h GetColorCode, mapped to gray 0, green 1, yellow 3, orange 5, red 8. */
    static int xpForLevels(int playerLevel, int mobLevel) {
        if (mobLevel >= playerLevel + 5) {
            return RED;
        }
        if (mobLevel >= playerLevel + 3) {
            return ORANGE;
        }
        if (mobLevel >= playerLevel - 2) {
            return YELLOW;
        }
        if (mobLevel > grayLevel(playerLevel)) {
            return GREEN;
        }
        return GRAY;
    }

    /** Color amount for this player. Pets and totems give nothing. Party size does not change it. */
    public static int gain(Player player, Creature target) {
        if (target.totem || target.pet) {
            return 0;
        }
        return xpForLevels(player.level, target.level);
    }
}
