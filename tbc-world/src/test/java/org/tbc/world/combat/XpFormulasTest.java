package org.tbc.world.combat;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Nameplate color kill XP: gray 0, green 1, yellow 3, orange 5, red 8, skull 16; rare x2, elite x3. */
class XpFormulasTest {
    // creature_template.Rank (CreatureEliteType)
    private static final int ELITE = 1;
    private static final int RARE_ELITE = 2;
    private static final int WORLD_BOSS = 3;
    private static final int RARE = 4;

    @Test
    void gainWhenSameLevelShouldBeYellow() {
        assertEquals(3, XpFormulas.gain(player(1, 0), creature(1, 0)));
        assertEquals(3, XpFormulas.gain(player(20, 0), creature(20, 0)));
        assertEquals(3, XpFormulas.gain(player(10, 0), creature(8, 0)));
        assertEquals(3, XpFormulas.gain(player(10, 0), creature(12, 0)));
    }

    @Test
    void gainWhenMobIsThreeOrFourAboveShouldBeOrange() {
        assertEquals(5, XpFormulas.gain(player(10, 0), creature(13, 0)));
        assertEquals(5, XpFormulas.gain(player(10, 0), creature(14, 0)));
        assertEquals(5, XpFormulas.gain(player(1, 0), creature(4, 0)));
    }

    @Test
    void gainWhenMobIsFiveToNineAboveShouldBeRed() {
        assertEquals(8, XpFormulas.gain(player(10, 0), creature(15, 0)));
        assertEquals(8, XpFormulas.gain(player(10, 0), creature(19, 0)));
        assertEquals(8, XpFormulas.gain(player(1, 0), creature(9, 0)));
    }

    @Test
    void gainWhenMobShowsSkullShouldBeDoubleRed() {
        assertEquals(16, XpFormulas.gain(player(10, 0), creature(20, 0)));
        assertEquals(16, XpFormulas.gain(player(1, 0), creature(70, 0)));
    }

    @Test
    void gainWhenMobIsAboveGrayAndBelowYellowShouldBeGreen() {
        // Level 10 gray level is 4 (GetGrayLevel); yellow starts at 8.
        assertEquals(1, XpFormulas.gain(player(10, 0), creature(5, 0)));
        assertEquals(1, XpFormulas.gain(player(10, 0), creature(7, 0)));
        assertEquals(1, XpFormulas.gain(player(5, 0), creature(1, 0)));
        assertEquals(1, XpFormulas.gain(player(40, 0), creature(32, 0)));
        assertEquals(1, XpFormulas.gain(player(60, 0), creature(52, 0)));
    }

    @Test
    void gainWhenMobIsAtOrBelowGrayLevelShouldBeZero() {
        assertEquals(0, XpFormulas.gain(player(10, 0), creature(4, 0)));
        assertEquals(0, XpFormulas.gain(player(10, 0), creature(1, 0)));
        assertEquals(0, XpFormulas.gain(player(5, 0), creature(0, 0)));
        assertEquals(0, XpFormulas.gain(player(30, 0), creature(22, 0)));
        assertEquals(0, XpFormulas.gain(player(40, 0), creature(31, 0)));
        assertEquals(0, XpFormulas.gain(player(60, 0), creature(51, 0)));
    }

    @Test
    void gainWhenRareShouldBeDoubleTheColorAmount() {
        assertEquals(2, XpFormulas.gain(player(10, 0), creature(5, RARE)));
        assertEquals(6, XpFormulas.gain(player(10, 0), creature(10, RARE)));
        assertEquals(10, XpFormulas.gain(player(10, 0), creature(13, RARE)));
        assertEquals(16, XpFormulas.gain(player(10, 0), creature(15, RARE)));
        assertEquals(32, XpFormulas.gain(player(10, 0), creature(20, RARE)));
    }

    @Test
    void gainWhenEliteShouldBeTripleTheColorAmount() {
        assertEquals(3, XpFormulas.gain(player(10, 0), creature(5, ELITE)));
        assertEquals(9, XpFormulas.gain(player(10, 0), creature(10, ELITE)));
        assertEquals(15, XpFormulas.gain(player(10, 0), creature(13, ELITE)));
        assertEquals(24, XpFormulas.gain(player(10, 0), creature(15, ELITE)));
        assertEquals(48, XpFormulas.gain(player(10, 0), creature(20, ELITE)));
    }

    @Test
    void gainWhenRareEliteShouldApplyBothFactors() {
        assertEquals(18, XpFormulas.gain(player(10, 0), creature(10, RARE_ELITE)));
    }

    @Test
    void gainWhenWorldBossIsNotGrayShouldBeEliteSkull() {
        assertEquals(48, XpFormulas.gain(player(60, 0), creature(63, WORLD_BOSS)));
        assertEquals(48, XpFormulas.gain(player(68, 0), creature(63, WORLD_BOSS)));
    }

    @Test
    void gainWhenGrayShouldBeZeroForEveryRank() {
        for (int rank : new int[] {ELITE, RARE_ELITE, WORLD_BOSS, RARE}) {
            assertEquals(0, XpFormulas.gain(player(30, 0), creature(10, rank)));
        }
    }

    @Test
    void gainWhenOutlandShouldStayTheColorAmount() {
        assertEquals(3, XpFormulas.gain(player(60, 530), creature(60, 0)));
    }

    @Test
    void gainWhenPetOrTotemShouldBeZero() {
        Creature pet = creature(1, 0);
        pet.pet = true;
        assertEquals(0, XpFormulas.gain(player(1, 0), pet));
        Creature totem = creature(1, 0);
        totem.totem = true;
        assertEquals(0, XpFormulas.gain(player(1, 0), totem));
    }

    private static Player player(int level, int mapId) {
        Player p = new Player();
        p.level = level;
        p.mapId = mapId;
        return p;
    }

    private static Creature creature(int level, int rank) {
        Creature c = new Creature();
        c.level = level;
        c.rank = rank;
        return c;
    }
}
