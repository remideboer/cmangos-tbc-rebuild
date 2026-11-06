package org.tbc.world.combat;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Nameplate color kill XP: gray 0, green 1, yellow 3, orange 5, red 8. */
class XpFormulasTest {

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
    void gainWhenMobIsFiveOrMoreAboveShouldBeRed() {
        assertEquals(8, XpFormulas.gain(player(10, 0), creature(15, 0)));
        assertEquals(8, XpFormulas.gain(player(1, 0), creature(9, 0)));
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
    void gainWhenEliteOutlandOrRareShouldStayTheColorAmount() {
        assertEquals(3, XpFormulas.gain(player(1, 0), creature(1, 1)));
        assertEquals(3, XpFormulas.gain(player(1, 0), creature(1, 4)));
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
