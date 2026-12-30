package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL06-033 — LoadFromDB offline ComputeRest when is_logout_resting and logout_time elapsed.
 */
class CharacterStoreOfflineRestTest {
    @Test
    void applyOfflineRestWhenLogoutRestingShouldIncreasePool() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.race = 1;
        p.clazz = 1;
        p.level = 1;
        p.initStatsForLevel(mgr.levelStats);
        p.applyCreateFields();
        p.rest.resting = true;
        p.rest.logoutTimeSec = System.currentTimeMillis() / 1000 - 28_800;
        float before = p.rest.restBonus;
        CharacterStore.applyOfflineRest(p);
        assertTrue(p.rest.restBonus > before);
        assertTrue(p.getInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE) > 0);
    }

    @Test
    void applyOfflineRestWhenNotRestingShouldAccrueWildernessQuarterRate() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.race = 1;
        p.clazz = 1;
        p.level = 1;
        p.initStatsForLevel(mgr.levelStats);
        p.applyCreateFields();
        p.rest.resting = false;
        p.rest.logoutTimeSec = System.currentTimeMillis() / 1000 - 28_800;
        float innRate = p.rest.computeRest(28_800, true, true);
        CharacterStore.applyOfflineRest(p);
        assertEquals(innRate / 4f, p.rest.restBonus, 0.5f);
    }
}
