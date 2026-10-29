package org.tbc.world.content;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.tbc.world.entity.ArenaTeam;

/**
 * Runtime arena-team registry (AuctionRegistry / GuildRegistry pattern).
 */
public final class ArenaTeamRegistry {
    private final Map<Integer, ArenaTeam> byId = new HashMap<>();

    public ArenaTeam get(int id) {
        return byId.get(id);
    }

    public void put(int id, ArenaTeam team) {
        byId.put(id, team);
    }

    public ArenaTeam remove(int id) {
        return byId.remove(id);
    }

    public boolean containsKey(int id) {
        return byId.containsKey(id);
    }

    public Collection<ArenaTeam> values() {
        return byId.values();
    }

    public boolean isEmpty() {
        return byId.isEmpty();
    }

    public int size() {
        return byId.size();
    }
}
