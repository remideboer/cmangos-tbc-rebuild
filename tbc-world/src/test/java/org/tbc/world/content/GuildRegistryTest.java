package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Guild;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization for Extract Class of ObjectMgr.guilds (AuctionRegistry pattern). */
class GuildRegistryTest {
    @Test
    void putGetRemoveWhenGuildShouldRoundTrip() {
        GuildRegistry r = new GuildRegistry();
        Guild g = new Guild();
        g.id = 7;
        g.name = "Test";
        r.put(g.id, g);
        assertEquals(g, r.get(7));
        assertEquals(1, r.size());
        assertTrue(r.values().contains(g));
        assertEquals(g, r.remove(7));
        assertNull(r.get(7));
        assertTrue(r.isEmpty());
    }
}
