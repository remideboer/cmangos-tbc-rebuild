package org.tbc.world.entity;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * The stat points that a Hero has spent, and the tiers that its trainer has opened.
 *
 * <p>Changes when: a Hero can spend its points in another way. See docs/features for what a Hero is.
 */
public final class HeroStats {
    private final Player player;
    /** Hero ability-point wallet; empty for ordinary classes. */
    public final org.tbc.world.classless.HeroStatAllocation heroStats =
            new org.tbc.world.classless.HeroStatAllocation();
    /** Trainer tiers a Hero bought; empty for ordinary classes. */
    public final org.tbc.world.classless.HeroTrainerTiers heroTrainerTiers =
            new org.tbc.world.classless.HeroTrainerTiers();

    HeroStats(Player player) {
        this.player = player;
    }

    /**
     * Spend Hero unspent points into a base stat (0=str .. 4=spi). Refuses ordinary classes
     * and invalid amounts. Preserves current HP and mana percentages.
     */
    public boolean spendHeroStat(int stat, int amount) {
        if (!ClasslessCharacterPolicy.isClassless(player)) {
            return false;
        }
        int oldHp = player.health();
        int oldMaxHp = player.maxHealth();
        int oldMana = player.getInt(UpdateFields.UNIT_FIELD_POWER1);
        int oldMaxMana = player.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (!heroStats.spend(stat, amount)) {
            return false;
        }
        ClasslessCharacterPolicy.applyStartingStats(player, player.levelStats);
        player.pools.restoreResourcePercent(oldHp, oldMaxHp, oldMana, oldMaxMana);
        return true;
    }

    /**
     * Commit absolute Hero spent totals from a draft Apply. Refuses ordinary classes
     * and over-budget allocations. Preserves current HP and mana percentages.
     */
    public boolean applyHeroStats(int[] spent) {
        if (!ClasslessCharacterPolicy.isClassless(player)) {
            return false;
        }
        int oldHp = player.health();
        int oldMaxHp = player.maxHealth();
        int oldMana = player.getInt(UpdateFields.UNIT_FIELD_POWER1);
        int oldMaxMana = player.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (!heroStats.applyAbsolute(spent)) {
            return false;
        }
        ClasslessCharacterPolicy.applyStartingStats(player, player.levelStats);
        player.pools.restoreResourcePercent(oldHp, oldMaxHp, oldMana, oldMaxMana);
        return true;
    }

    /**
     * Refund all committed spent points to unspent. First reset is free; later resets
     * cost {@link org.tbc.world.classless.HeroStatResetCost#nextCopperCost(int)}.
     */
    public boolean resetHeroStats() {
        if (!ClasslessCharacterPolicy.isClassless(player)) {
            return false;
        }
        if (heroStats.totalBudget() - heroStats.unspent() <= 0) {
            return false;
        }
        int cost = org.tbc.world.classless.HeroStatResetCost.nextCopperCost(heroStats.resetCount());
        if (cost > player.money) {
            return false;
        }
        int oldHp = player.health();
        int oldMaxHp = player.maxHealth();
        int oldMana = player.getInt(UpdateFields.UNIT_FIELD_POWER1);
        int oldMaxMana = player.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (cost > 0) {
            player.setMoney(player.money - cost);
        }
        heroStats.resetSpent();
        heroStats.setResetCount(heroStats.resetCount() + 1);
        ClasslessCharacterPolicy.applyStartingStats(player, player.levelStats);
        player.pools.restoreResourcePercent(oldHp, oldMaxHp, oldMana, oldMaxMana);
        return true;
    }
}
