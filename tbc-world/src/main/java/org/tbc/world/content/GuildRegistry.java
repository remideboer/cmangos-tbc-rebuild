package org.tbc.world.content;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.tbc.world.entity.Guild;

/** All guilds of this server, in memory, by number. */
public final class GuildRegistry {
    private final Map<Integer, Guild> byId = new HashMap<>();

    public Guild get(int id) {
        return byId.get(id);
    }

    public void put(int id, Guild guild) {
        byId.put(id, guild);
    }

    public Guild remove(int id) {
        return byId.remove(id);
    }

    public Collection<Guild> values() {
        return byId.values();
    }

    public boolean isEmpty() {
        return byId.isEmpty();
    }

    public int size() {
        return byId.size();
    }
}
