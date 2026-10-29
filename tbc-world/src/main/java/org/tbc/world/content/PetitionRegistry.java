package org.tbc.world.content;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Runtime charter/petition registry (AuctionRegistry / GuildRegistry pattern).
 */
public final class PetitionRegistry {
    private final Map<Integer, ObjectMgr.Petition> byLow = new HashMap<>();

    public ObjectMgr.Petition get(int guidLow) {
        return byLow.get(guidLow);
    }

    public void put(int guidLow, ObjectMgr.Petition petition) {
        byLow.put(guidLow, petition);
    }

    public ObjectMgr.Petition remove(int guidLow) {
        return byLow.remove(guidLow);
    }

    public Collection<ObjectMgr.Petition> values() {
        return byLow.values();
    }

    public boolean isEmpty() {
        return byLow.isEmpty();
    }
}
