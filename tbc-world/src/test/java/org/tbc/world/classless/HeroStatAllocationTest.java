package org.tbc.world.classless;

import org.tbc.world.content.LevelStats;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeroStatAllocationTest {
    @AfterEach
    void reset() {
        ClasslessConfig.reset();
    }

    /** TP-SL35-026 — human 1→2 budget is the five-stat race-average delta (seeded L2). */
    @Test
    void pointsForGainWhenHumanOneToTwoShouldSumAverageDeltas() {
        LevelStats ls = LevelStats.defaults();
        int pts = HeroStatAllocation.pointsForGain(ls, 1, 1, 2);
        assertEquals(4, pts);
        assertEquals(0, HeroStatAllocation.pointsForGain(ls, 1, 1, 1));
        assertEquals(0, HeroStatAllocation.pointsForGain(null, 1, 1, 2));
    }

    /** TP-SL35-026 — ding keeps L1 STAT0-4 and banks the average boost as unspent. */
    @Test
    void giveXpWhenClasslessDingsShouldKeepL1StatsAndAwardUnspent() {
        Player p = new Player();
        p.race = 1;
        p.clazz = ClasslessConfig.CLASS_CLASSLESS;
        p.level = 1;
        ClasslessCharacterPolicy.applyStartingStats(p);
        int str = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int agi = p.getInt(UpdateFields.UNIT_FIELD_STAT1);
        int sta = p.getInt(UpdateFields.UNIT_FIELD_STAT2);
        int inte = p.getInt(UpdateFields.UNIT_FIELD_STAT3);
        int spi = p.getInt(UpdateFields.UNIT_FIELD_STAT4);
        p.experience.giveXp(400, null);
        assertEquals(2, p.level);
        assertEquals(str, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(agi, p.getInt(UpdateFields.UNIT_FIELD_STAT1));
        assertEquals(sta, p.getInt(UpdateFields.UNIT_FIELD_STAT2));
        assertEquals(inte, p.getInt(UpdateFields.UNIT_FIELD_STAT3));
        assertEquals(spi, p.getInt(UpdateFields.UNIT_FIELD_STAT4));
        assertEquals(HeroStatAllocation.pointsForGain(LevelStats.defaults(), 1, 1, 2), p.hero.heroStats.unspent());
    }

    @Test
    void giveXpWhenWarriorDingsShouldStillRaiseClassStats() {
        Player p = new Player();
        p.race = 1;
        p.clazz = 1;
        p.level = 1;
        p.initStatsForLevel(LevelStats.defaults());
        int str = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        p.experience.giveXp(400, null);
        assertEquals(2, p.level);
        assertTrue(p.getInt(UpdateFields.UNIT_FIELD_STAT0) > str);
        assertEquals(0, p.hero.heroStats.unspent());
    }

    /** TP-SL35-027 — spend reduces unspent and raises the chosen create stat. */
    @Test
    void spendWhenUnspentShouldRaiseStatAndKeepOtherStats() {
        Player p = heroAtLevel2WithUnspent();
        int str = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int agi = p.getInt(UpdateFields.UNIT_FIELD_STAT1);
        int unspent = p.hero.heroStats.unspent();
        assertTrue(p.hero.spendHeroStat(HeroStatAllocation.STR, 1));
        assertEquals(unspent - 1, p.hero.heroStats.unspent());
        assertEquals(str + 1, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(agi, p.getInt(UpdateFields.UNIT_FIELD_STAT1));
    }

    @Test
    void spendWhenInvalidShouldRefuse() {
        Player p = heroAtLevel2WithUnspent();
        int str = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int unspent = p.hero.heroStats.unspent();
        assertFalse(p.hero.spendHeroStat(-1, 1));
        assertFalse(p.hero.spendHeroStat(5, 1));
        assertFalse(p.hero.spendHeroStat(HeroStatAllocation.STR, 0));
        assertFalse(p.hero.spendHeroStat(HeroStatAllocation.STR, unspent + 1));
        Player warrior = new Player();
        warrior.clazz = 1;
        warrior.initStatsForLevel(LevelStats.defaults());
        assertFalse(warrior.hero.spendHeroStat(HeroStatAllocation.STR, 1));
        assertEquals(unspent, p.hero.heroStats.unspent());
        assertEquals(str, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void spendWhenDamagedShouldPreserveHealthAndManaPercent() {
        Player p = heroAtLevel2WithUnspent();
        int maxHp = p.maxHealth();
        int maxMana = p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        int oldHp = maxHp / 2;
        int oldMana = maxMana / 2;
        p.setHealth(oldHp);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, oldMana);
        assertTrue(p.hero.spendHeroStat(HeroStatAllocation.STA, 1));
        int newMaxHp = p.maxHealth();
        int newMaxMana = p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        assertEquals(Math.max(1, Math.round(oldHp * (float) newMaxHp / maxHp)), p.health());
        assertEquals(Math.min(newMaxMana, Math.round(oldMana * (float) newMaxMana / maxMana)),
                p.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    @Test
    void applyAbsoluteWhenValidShouldRedistributeWithoutChangingBudget() {
        HeroStatAllocation a = new HeroStatAllocation();
        a.load(4, 0, 0, 0, 0, 0);
        assertEquals(4, a.totalBudget());
        assertTrue(a.applyAbsolute(new int[] { 2, 1, 0, 0, 0 }));
        assertEquals(1, a.unspent());
        assertEquals(2, a.spent(HeroStatAllocation.STR));
        assertEquals(1, a.spent(HeroStatAllocation.AGI));
        assertEquals(4, a.totalBudget());
    }

    @Test
    void applyAbsoluteWhenOverBudgetOrInvalidShouldRefuse() {
        HeroStatAllocation a = new HeroStatAllocation();
        a.load(3, 1, 0, 0, 0, 0);
        assertFalse(a.applyAbsolute(new int[] { 5, 0, 0, 0, 0 }));
        assertFalse(a.applyAbsolute(new int[] { -1, 0, 0, 0, 0 }));
        assertFalse(a.applyAbsolute(new int[] { 1, 0, 0 }));
        assertFalse(a.applyAbsolute(null));
        assertEquals(3, a.unspent());
        assertEquals(1, a.spent(HeroStatAllocation.STR));
    }

    @Test
    void resetSpentWhenPointsCommittedShouldReturnAllToUnspent() {
        HeroStatAllocation a = new HeroStatAllocation();
        a.load(1, 2, 1, 0, 0, 0);
        a.resetSpent();
        assertEquals(4, a.unspent());
        assertEquals(0, a.spent(HeroStatAllocation.STR));
        assertEquals(0, a.spent(HeroStatAllocation.AGI));
        assertEquals(4, a.totalBudget());
    }

    @Test
    void applyHeroStatsWhenAbsoluteShouldRaiseChosenStats() {
        Player p = heroAtLevel2WithUnspent();
        int budget = p.hero.heroStats.totalBudget();
        int str = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int agi = p.getInt(UpdateFields.UNIT_FIELD_STAT1);
        assertTrue(p.hero.applyHeroStats(new int[] { 2, 1, 0, 0, 0 }));
        assertEquals(budget - 3, p.hero.heroStats.unspent());
        assertEquals(str + 2, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(agi + 1, p.getInt(UpdateFields.UNIT_FIELD_STAT1));
    }

    @Test
    void resetHeroStatsWhenFirstShouldBeFreeAndIncrementCount() {
        Player p = heroAtLevel2WithUnspent();
        assertTrue(p.hero.applyHeroStats(new int[] { 1, 0, 0, 0, 0 }));
        int money = p.money;
        int budget = p.hero.heroStats.totalBudget();
        assertTrue(p.hero.resetHeroStats());
        assertEquals(0, p.hero.heroStats.spent(HeroStatAllocation.STR));
        assertEquals(budget, p.hero.heroStats.unspent());
        assertEquals(1, p.hero.heroStats.resetCount());
        assertEquals(money, p.money);
    }

    @Test
    void resetHeroStatsWhenSecondShouldChargeOneGold() {
        Player p = heroAtLevel2WithUnspent();
        assertTrue(p.hero.applyHeroStats(new int[] { 1, 0, 0, 0, 0 }));
        assertTrue(p.hero.resetHeroStats());
        assertTrue(p.hero.applyHeroStats(new int[] { 1, 0, 0, 0, 0 }));
        p.setMoney(15_000);
        assertTrue(p.hero.resetHeroStats());
        assertEquals(5_000, p.money);
        assertEquals(2, p.hero.heroStats.resetCount());
    }

    @Test
    void resetHeroStatsWhenPoorShouldRefuse() {
        Player p = heroAtLevel2WithUnspent();
        assertTrue(p.hero.applyHeroStats(new int[] { 1, 0, 0, 0, 0 }));
        assertTrue(p.hero.resetHeroStats());
        assertTrue(p.hero.applyHeroStats(new int[] { 1, 0, 0, 0, 0 }));
        p.setMoney(9_999);
        int str = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        assertFalse(p.hero.resetHeroStats());
        assertEquals(1, p.hero.heroStats.spent(HeroStatAllocation.STR));
        assertEquals(1, p.hero.heroStats.resetCount());
        assertEquals(9_999, p.money);
        assertEquals(str, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
    }

    private static Player heroAtLevel2WithUnspent() {
        Player p = new Player();
        p.race = 1;
        p.clazz = ClasslessConfig.CLASS_CLASSLESS;
        p.level = 1;
        ClasslessCharacterPolicy.applyStartingStats(p);
        p.experience.giveXp(400, null);
        assertTrue(p.hero.heroStats.unspent() > 0);
        return p;
    }
}
