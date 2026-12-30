package org.tbc.world.entity;

import org.tbc.world.content.CombatRatings;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
        player.weaponPower.updateExpertise();
        assertEquals(4, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(4, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void updateExpertiseWhenRatingPlusAuraShouldSum() {
        Player player = level70();
        player.setInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_EXPERTISE, 16);
        player.weaponPower.applyExpertiseMod(5, true);
        assertEquals(9, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(9, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void updateExpertiseWhenZeroRatingShouldKeepAuraOnly() {
        Player player = level70();
        player.weaponPower.applyExpertiseMod(3, true);
        assertEquals(3, player.getInt(UpdateFields.PLAYER_EXPERTISE));
    }

    /** Rows of gtCombatRatings.dbc: defense, dodge, melee crit, resilience and expertise. */
    @Test
    void theCostOfAPercentFollowsTheClientTable() {
        assertEquals(2.365f, CombatRatings.ratio(CombatRatings.CR_DEFENSE_SKILL, 70), 0.001f);
        assertEquals(18.923f, CombatRatings.ratio(CombatRatings.CR_DODGE, 70), 0.001f);
        assertEquals(6f, CombatRatings.ratio(CombatRatings.CR_DODGE, 1), 0.001f);
        assertEquals(14f, CombatRatings.ratio(CombatRatings.CR_CRIT_MELEE, 60), 0.001f);
        assertEquals(7f, CombatRatings.ratio(CombatRatings.CR_CRIT_MELEE, 34), 0.001f);
        assertEquals(0.538f, CombatRatings.ratio(CombatRatings.CR_CRIT_MELEE, 1), 0.001f);
        assertEquals(39.423f, CombatRatings.ratio(CombatRatings.CR_CRIT_TAKEN_SPELL, 70), 0.001f);
        assertEquals(4, (int) CombatRatings.bonusValue(16, CR_EXPERTISE, 70));
        assertEquals(0f, CombatRatings.bonusValue(-5, CR_EXPERTISE, 70));
    }

    private static Player level70() {
        Player player = new Player();
        player.level = 70;
        player.setInt(UpdateFields.UNIT_FIELD_LEVEL, 70);
        return player;
    }
}
