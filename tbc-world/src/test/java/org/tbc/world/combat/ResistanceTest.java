package org.tbc.world.combat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-330: how much a resistance is worth. Expected numbers from CMaNGOS Unit.cpp. */
class ResistanceTest {
    private static final int FIRE = 0x04;
    private static final int FROST = 0x10;
    private final Player mage = new Player();
    private final Creature victim = new Creature();

    @BeforeEach
    void setUp() {
        mage.level = 70;
        victim.level = 70;
    }

    @Test
    void fiveTimesTheLevelOfTheCasterIsTheMost() {
        resist(FIRE, 175);
        assertEquals(37.5f, percent(FIRE), 0.01f);
        resist(FIRE, 350);
        assertEquals(75f, percent(FIRE), 0.01f);
        resist(FIRE, 1_000);
        assertEquals(75f, percent(FIRE), 0.01f);
        mage.level = 5;
        resist(FIRE, 10);
        victim.level = 5;
        assertEquals(7.5f, percent(FIRE), 0.01f, "below level 20 the caster counts as level 20");
    }

    @Test
    void physicalAndHolyMeetNoResistance() {
        resist(FIRE, 350);
        assertEquals(0f, percent(0x01));
        assertEquals(0f, percent(FIRE | 0x01));
        victim.setInt(UpdateFields.UNIT_FIELD_RESISTANCES + 1, 350);
        assertEquals(0f, percent(Resistance.HOLY));
    }

    @Test
    void aSpellOfTwoSchoolsMeetsTheLowerOne() {
        resist(FIRE, 175);
        resist(FROST, 35);
        assertEquals(7.5f, percent(FIRE | FROST), 0.01f);
    }

    @Test
    void penetrationTakesResistanceAwayButMakesNobodyVulnerable() {
        resist(FIRE, 175);
        mage.setInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_RESISTANCE, -100);
        assertEquals(75 / 350f * 75f, percent(FIRE), 0.01f);
        mage.setInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_RESISTANCE, -300);
        assertEquals(0f, percent(FIRE), 0.01f);
        resist(FIRE, -35);
        assertEquals(-10f, percent(FIRE), 0.01f);
    }

    @Test
    void aHigherEnemyResistsAPartEvenWithoutResistance() {
        victim.level = 73;
        assertEquals(6f, percent(FIRE), 0.01f);
        assertEquals(0f, Resistance.percent(mage, victim, FIRE, true), "not a spell that lands as one");
        assertEquals(0f, Resistance.percent(victim, mage, FIRE, false), "nor a player");
        victim.level = 1;
        victim.rank = 3;
        assertEquals(6f, percent(FIRE), 0.01f, "a world boss is three levels above everybody");
    }

    @Test
    void theRollSaysHowManyFifths() {
        assertEquals(20, Resistance.resisted(75f, 100, 0.0, true), "a direct hit never lands in full above 54%");
        assertEquals(0, Resistance.resisted(75f, 100, 0.0, false));
        assertEquals(20, Resistance.resisted(75f, 100, 0.02, false));
        assertEquals(40, Resistance.resisted(75f, 100, 0.1, true));
        assertEquals(60, Resistance.resisted(75f, 100, 0.5, true));
        assertEquals(80, Resistance.resisted(75f, 100, 0.8, true));
        assertEquals(80, Resistance.resisted(75f, 100, 1.0, true));
        assertEquals(-10, Resistance.resisted(-10f, 100, 0.5, true));
    }

    @Test
    void resistingEverythingBecomesLikelierWithTheResistance() {
        assertEquals(25f, Resistance.allChance(75f), 0.01f);
        assertEquals(0f, Resistance.allChance(-10f));
        assertEquals(0f, Resistance.allChance(0f));
    }

    private void resist(int mask, int amount) {
        victim.setInt(UpdateFields.UNIT_FIELD_RESISTANCES + Integer.numberOfTrailingZeros(mask), amount);
    }

    private float percent(int mask) {
        return Resistance.percent(mage, victim, mask, false);
    }
}
