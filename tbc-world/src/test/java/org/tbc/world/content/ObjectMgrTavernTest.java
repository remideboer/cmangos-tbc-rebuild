package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Seeded areatrigger_tavern 562 (Lion's Pride / Goldshire). */
class ObjectMgrTavernTest {
    @Test
    void loadWhenInMemoryShouldSeedGoldshireTavern562() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        assertTrue(mgr.isTavernAreaTrigger(562));
    }
}
