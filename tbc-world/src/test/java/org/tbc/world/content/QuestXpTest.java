package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestXpTest {
    @Test
    void xpValueWhenColorBandShouldUseFlatAmounts() {
        assertEquals(150, QuestXp.xpValue(10, 15, 0));
        assertEquals(60, QuestXp.xpValue(10, 13, 0));
        assertEquals(25, QuestXp.xpValue(10, 8, 24));
        assertEquals(10, QuestXp.xpValue(10, 5, 0));
        assertEquals(1, QuestXp.xpValue(10, 4, 0));
        assertEquals(25, QuestXp.xpValue(10, -1, 0));
    }

    @Test
    void moneyAtCapWhenYellowShouldKeepOriginalAndScaleOtherColors() {
        assertEquals(0, QuestXp.moneyAtCap(70, 70, 0));
        assertEquals(15000, QuestXp.moneyAtCap(70, 70, 15000));
        assertEquals(90000, QuestXp.moneyAtCap(70, 75, 15000));
        assertEquals(36000, QuestXp.moneyAtCap(70, 73, 15000));
        assertEquals(6000, QuestXp.moneyAtCap(70, 62, 15000));
        assertEquals(600, QuestXp.moneyAtCap(70, 61, 15000));
        assertEquals(1, QuestXp.moneyAtCap(70, 1, 24));
    }

    @Test
    void queryRewMoneyWhenBelowCapShouldSeedClientXpAndAtCapShouldSeedGold() {
        assertEquals(15, QuestXp.queryRewMoneyMaxLevel(10, 10, 15000));
        assertEquals(1, QuestXp.queryRewMoneyMaxLevel(10, 1, 24));
        assertEquals(30, QuestXp.queryRewMoneyMaxLevel(61, 61, 15000));
        assertEquals(60, QuestXp.queryRewMoneyMaxLevel(62, 62, 15000));
        assertEquals(90, QuestXp.queryRewMoneyMaxLevel(63, 63, 15000));
        assertEquals(120, QuestXp.queryRewMoneyMaxLevel(64, 64, 15000));
        assertEquals(900, QuestXp.queryRewMoneyMaxLevel(65, 70, 15000));
        assertEquals(15000, QuestXp.queryRewMoneyMaxLevel(70, 70, 15000));
    }
}
