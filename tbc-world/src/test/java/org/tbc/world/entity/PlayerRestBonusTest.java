package org.tbc.world.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL06-031 — CMaNGOS Player::SetRestBonus / ComputeRest / GetXPRestBonus;
 * giveXp kill path refreshes PLAYER_BYTES_2 rest byte and PLAYER_REST_STATE_EXPERIENCE.
 */
class PlayerRestBonusTest {
    private Player p;
    private int nextXp;

    @BeforeEach
    void levelOneHumanWarrior() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        p = new Player();
        p.race = 1;
        p.clazz = 1;
        p.level = 1;
        p.initStatsForLevel(mgr.levelStats);
        p.applyCreateFields();
        nextXp = p.getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP);
        assertTrue(nextXp > 0);
    }

    @Test
    void setRestBonusWhenAbove10ShouldPublishRestedByteAndRestStateExperience() {
        int[] changed = p.rest.setRestBonus(50f);
        assertEquals(50f, p.rest.restBonus, 0.01f);
        assertEquals(Rest.REST_STATE_RESTED, (p.getInt(UpdateFields.PLAYER_BYTES_2) >>> 24) & 0xFF);
        assertEquals(50, p.getInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE));
        assertTrue(contains(changed, UpdateFields.PLAYER_BYTES_2));
        assertTrue(contains(changed, UpdateFields.PLAYER_REST_STATE_EXPERIENCE));
    }

    @Test
    void setRestBonusWhenAtOrBelow1ShouldPublishNormalRestState() {
        p.rest.setRestBonus(50f);
        p.rest.setRestBonus(1f);
        assertEquals(Rest.REST_STATE_NORMAL, (p.getInt(UpdateFields.PLAYER_BYTES_2) >>> 24) & 0xFF);
        assertEquals(1, p.getInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE));
    }

    @Test
    void setRestBonusWhenAboveCapShouldClampToThreeQuartersNextLevelXp() {
        float cap = nextXp * 1.5f / 2.0f;
        p.rest.setRestBonus(cap + 1000f);
        assertEquals(cap, p.rest.restBonus, 0.01f);
        assertEquals((int) cap, p.getInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE));
    }

    @Test
    void setRestBonusWhenMaxLevelShouldForcePoolZero() {
        p.level = Experience.MAX_LEVEL;
        p.rest.setRestBonus(100f);
        assertEquals(0f, p.rest.restBonus, 0.01f);
        assertEquals(0, p.getInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE));
    }

    @Test
    void computeRestWhen28800SecondsShouldEqualHalfFivePercentOfNextXp() {
        // One bubble = 5% of NEXT_LEVEL_XP / 2 (client doubles display).
        float expected = 28800f * (nextXp / 1_152_000f);
        assertEquals(expected, p.rest.computeRest(28800, false, false), 0.01f);
        assertEquals(nextXp * 0.05f / 2f, expected, 0.5f);
    }

    @Test
    void getXpRestBonusWhenPoolExceedsAmountShouldCapAtAmountAndRefreshValues() {
        p.rest.setRestBonus(200f);
        int bonus = p.rest.getXpRestBonus(50);
        assertEquals(50, bonus);
        assertEquals(150f, p.rest.restBonus, 0.01f);
        assertEquals(150, p.getInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE));
        assertEquals(Rest.REST_STATE_RESTED, (p.getInt(UpdateFields.PLAYER_BYTES_2) >>> 24) & 0xFF);
    }

    @Test
    void giveXpWhenKillWithPoolShouldConsumeAndRefreshRestStateExperience() {
        Creature victim = new Creature();
        victim.guid = 0xF130000006000001L;
        p.rest.setRestBonus(80f);
        int[] changed = p.experience.giveXp(40, victim);
        assertEquals(40f, p.rest.restBonus, 0.01f);
        assertEquals(40, p.getInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE));
        assertTrue(contains(changed, UpdateFields.PLAYER_REST_STATE_EXPERIENCE));
        assertTrue(contains(changed, UpdateFields.PLAYER_BYTES_2));
        assertEquals(80, p.experience.xp);
    }

    @Test
    void giveXpWhenQuestShouldNotConsumeRestPool() {
        p.rest.setRestBonus(80f);
        p.experience.giveXp(40, null);
        assertEquals(80f, p.rest.restBonus, 0.01f);
        assertEquals(40, p.experience.xp);
    }

    @Test
    void setRestTypeWhenTavernShouldSetRestingFlag() {
        p.rest.setRestType(Rest.REST_TYPE_IN_TAVERN, 562);
        assertEquals(Rest.REST_TYPE_IN_TAVERN, p.rest.restType);
        assertTrue(p.rest.resting);
        assertEquals(562, p.rest.innTriggerId);
        assertTrue((p.getInt(UpdateFields.PLAYER_FLAGS) & Rest.PLAYER_FLAGS_RESTING) != 0);
    }

    @Test
    void leaveTavernIfOutsideWhenBeyondRadiusShouldClearRestingFlag() {
        p.relocate(0, 0, 0, 0);
        p.rest.setRestType(Rest.REST_TYPE_IN_TAVERN, 562);
        p.relocate(Rest.INN_LEAVE_RADIUS + 1, 0, 0, 0);
        assertTrue(p.rest.leaveTavernIfOutside(true));
        assertEquals(Rest.REST_TYPE_NO, p.rest.restType);
        assertEquals(0, p.getInt(UpdateFields.PLAYER_FLAGS) & Rest.PLAYER_FLAGS_RESTING);
    }

    @Test
    void updateRestBonusWhenTenSecondsElapsedShouldAccruePool() {
        p.rest.setRestType(Rest.REST_TYPE_IN_TAVERN, 562);
        p.rest.timeInnEnterSec = 1_000;
        float before = p.rest.restBonus;
        int[] changed = p.rest.updateRestBonus(1_000 + 10);
        assertTrue(changed.length >= 2);
        assertTrue(p.rest.restBonus > before);
        assertEquals(1_010, p.rest.timeInnEnterSec);
    }

    private static boolean contains(int[] fields, int field) {
        for (int f : fields) {
            if (f == field) {
                return true;
            }
        }
        return false;
    }
}
