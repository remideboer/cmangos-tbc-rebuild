package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuctionRegistryTest {
    @Test
    void allocateIdWhenEmptyShouldStartAtTwo() {
        AuctionRegistry r = new AuctionRegistry();
        assertEquals(2, r.allocateId());
        assertEquals(3, r.allocateId());
    }

    @Test
    void addWhenListingShouldBeVisibleToIteratorAndRemoveIf() {
        AuctionRegistry r = new AuctionRegistry();
        r.add(new ObjectMgr.Auction(9, 25, 1, 10, 0, 1000, "x"));
        assertFalse(r.isEmpty());
        assertEquals(1, r.size());
        assertTrue(r.stream().anyMatch(a -> a.id() == 9));
        r.removeIf(a -> a.id() == 9);
        assertTrue(r.isEmpty());
    }
}
