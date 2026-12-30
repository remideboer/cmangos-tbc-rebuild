package org.tbc.world.classless;

import org.tbc.world.content.LevelStats;

/**
 * The stat points that a Hero has earned and spent. A level gives as many as the races gain on average; what a
 * character starts with is not in it.
 *
 * <p>Changes when: a Hero has to earn or spend points in another way.
 * <p>Works with: {@link LevelStats} (what a level is worth), {@code HeroStatsPersist} (saves them),
 * {@link ClasslessPowerAddon} (shows and spends them).
 */
public final class HeroStatAllocation {
    public static final int STR = 0;
    public static final int AGI = 1;
    public static final int STA = 2;
    public static final int INTELLECT = 3;
    public static final int SPI = 4;

    private int unspent;
    private final int[] spent = new int[5];
    private int resetCount;

    public int unspent() {
        return unspent;
    }

    public int spent(int stat) {
        if (stat < 0 || stat > SPI) {
            return 0;
        }
        return spent[stat];
    }

    public int resetCount() {
        return resetCount;
    }

    public void setResetCount(int count) {
        resetCount = Math.max(0, count);
    }

    public int totalBudget() {
        int sum = unspent;
        for (int v : spent) {
            sum += v;
        }
        return sum;
    }

    /**
     * Set absolute spent totals; leftover budget becomes unspent. Refuses negatives,
     * wrong length, or sum over current budget.
     */
    public boolean applyAbsolute(int[] nextSpent) {
        if (nextSpent == null || nextSpent.length != 5) {
            return false;
        }
        int sum = 0;
        for (int v : nextSpent) {
            if (v < 0) {
                return false;
            }
            sum += v;
        }
        int budget = totalBudget();
        if (sum > budget) {
            return false;
        }
        System.arraycopy(nextSpent, 0, spent, 0, 5);
        unspent = budget - sum;
        return true;
    }

    /** Move every spent point back to unspent. Does not change {@link #resetCount}. */
    public void resetSpent() {
        for (int i = 0; i < 5; i++) {
            unspent += spent[i];
            spent[i] = 0;
        }
    }

    public static int pointsForGain(LevelStats ls, int race, int fromLevel, int toLevel) {
        if (ls == null || toLevel <= fromLevel) {
            return 0;
        }
        int pts = 0;
        for (int lvl = fromLevel; lvl < toLevel; lvl++) {
            LevelStats.Stats a = ls.averageStats(race, lvl);
            LevelStats.Stats b = ls.averageStats(race, lvl + 1);
            for (int i = 0; i < 5; i++) {
                pts += Math.max(0, b.stat(i) - a.stat(i));
            }
        }
        return pts;
    }

    public void awardGain(LevelStats ls, int race, int fromLevel, int toLevel) {
        unspent += pointsForGain(ls, race, fromLevel, toLevel);
    }

    /**
     * Missing persist row: give the Hero the unspent budget they would have earned
     * reaching {@code level}, with nothing spent yet.
     */
    public void backfillUnspent(LevelStats ls, int race, int level) {
        unspent = 0;
        for (int i = 0; i < 5; i++) {
            spent[i] = 0;
        }
        if (level > 1) {
            awardGain(ls, race, 1, level);
        }
    }

    public boolean spend(int stat, int amount) {
        if (stat < STR || stat > SPI || amount < 1 || amount > unspent) {
            return false;
        }
        unspent -= amount;
        spent[stat] += amount;
        return true;
    }

    public void copyFrom(HeroStatAllocation src) {
        unspent = src.unspent;
        System.arraycopy(src.spent, 0, spent, 0, 5);
        resetCount = src.resetCount;
    }

    public void load(int unspentPts, int str, int agi, int sta, int inte, int spi) {
        load(unspentPts, str, agi, sta, inte, spi, 0);
    }

    public void load(int unspentPts, int str, int agi, int sta, int inte, int spi, int resets) {
        this.unspent = Math.max(0, unspentPts);
        spent[STR] = Math.max(0, str);
        spent[AGI] = Math.max(0, agi);
        spent[STA] = Math.max(0, sta);
        spent[INTELLECT] = Math.max(0, inte);
        spent[SPI] = Math.max(0, spi);
        this.resetCount = Math.max(0, resets);
    }
}
