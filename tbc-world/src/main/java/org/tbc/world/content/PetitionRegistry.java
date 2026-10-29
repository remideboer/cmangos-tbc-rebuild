package org.tbc.world.content;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Runtime charter/petition registry (AuctionRegistry / GuildRegistry pattern).
 */
public final class PetitionRegistry {
    private final Map<Integer, Petition> byLow = new HashMap<>();

    public Petition get(int guidLow) {
        return byLow.get(guidLow);
    }

    public void put(int guidLow, Petition petition) {
        byLow.put(guidLow, petition);
    }

    public Petition remove(int guidLow) {
        return byLow.remove(guidLow);
    }

    public Collection<Petition> values() {
        return byLow.values();
    }

    public boolean isEmpty() {
        return byLow.isEmpty();
    }
}
