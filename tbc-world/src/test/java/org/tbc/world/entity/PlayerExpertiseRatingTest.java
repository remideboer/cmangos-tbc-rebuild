package org.tbc.world.entity;

import org.tbc.world.content.CombatRatings;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-336 — CR_EXPERTISE rating → PLAYER_EXPERTISE / PLAYER_OFFHAND_EXPERTISE.
 * CMaNGOS StatSystem UpdateExpertise + GetRatingBonusValue(CR_EXPERTISE).
 */
class PlayerExpertiseRatingTest {
    private static final int CR_EXPERTISE = CombatRatings.CR_EXPERTISE;

    @Test
    void updateExpertiseWhenCombatRatingShouldRaiseExpertiseFields() {
        Player player = level70();
        // TBC L70: ~3.9423 rating per expertise → 16 rating → 4 points (trunc).
        player.setInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_EXPERTISE, 16);
        player.updateExpertise();
        assertEquals(4, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(4, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void updateExpertiseWhenRatingPlusAuraShouldSum() {
        Player player = level70();
        player.setInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_EXPERTISE, 16);
        player.applyExpertiseMod(5, true);
        assertEquals(9, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(9, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void updateExpertiseWhenZeroRatingShouldKeepAuraOnly() {
        Player player = level70();
        player.applyExpertiseMod(3, true);
        assertEquals(3, player.getInt(UpdateFields.PLAYER_EXPERTISE));
    }

    @Test
    void seededCombatRatingsShouldExposeExpertiseRatioAt70() {
        CombatRatings gt = CombatRatings.seeded();
        assertTrue(gt.ratio(CR_EXPERTISE, 70) > 3.5f);
        assertTrue(gt.ratio(CR_EXPERTISE, 70) < 4.5f);
        assertEquals(4, (int) gt.bonusValue(16, CR_EXPERTISE, 70));
    }

    private static Player level70() {
        Player player = new Player();
        player.level = 70;
        player.setInt(UpdateFields.UNIT_FIELD_LEVEL, 70);
        return player;
    }
}
