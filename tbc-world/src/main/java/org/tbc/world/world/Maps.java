package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every map that is loaded, with each copy of a dungeon on its own, and the way to find who is on them. A map comes
 * into being the first time that somebody asks for it.
 *
 * <p>Changes when: the way to tell copies of a map apart changes, or something has to be found in another way.
 * <p>Works with: {@link GameMap} (who is on one map), {@code Instances} (which copy a group gets, and when it goes).
 */
public final class Maps {
    private final Map<Integer, GameMap> maps = new ConcurrentHashMap<>();
    private long nextInstanceId = 1;

    public GameMap map(int mapId, int instanceId) {
        return maps.computeIfAbsent(mapKey(mapId, instanceId), k -> new GameMap(mapId, instanceId));
    }

    private static int mapKey(int mapId, int instanceId) {
        return mapId * 1_000_000 + instanceId;
    }

    /** A dungeon copy that nobody comes back to. */
    public void dropMap(int mapId, int instanceId) {
        maps.remove(mapKey(mapId, instanceId));
    }

    /** The map a unit stands on: a player's own copy, or the one that holds the creature. */
    public GameMap mapOf(Unit u) {
        return u instanceof Creature c ? mapContaining(c) : map(u.mapId, u instanceof Player p ? p.instanceId : 0);
    }

    /** The copy of the map with this very creature: the same spawn has one guid in every copy of a dungeon. */
    GameMap mapContaining(Creature c) {
        if (c == null) {
            return map(0, 0);
        }
        for (GameMap m : maps.values()) {
            if (m.creatures.get(c.guid) == c) {
                return m;
            }
        }
        return map(c.mapId, 0);
    }

    public Collection<GameMap> all() {
        return maps.values();
    }

    public Player playerByName(String name) {
        for (GameMap m : maps.values()) {
            for (Player p : m.players()) {
                if (p.name.equalsIgnoreCase(name)) {
                    return p;
                }
            }
        }
        return null;
    }

    public Player playerByGuid(long guid) {
        for (GameMap m : maps.values()) {
            Player p = m.players.get(guid);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    public List<Player> playersOnline() {
        ArrayList<Player> all = new ArrayList<>();
        for (GameMap m : maps.values()) {
            all.addAll(m.players.values());
        }
        return all;
    }

    public Unit unitByGuid(GameMap m, long guid) {
        if (guid == 0 || m == null) {
            return null;
        }
        Player p = m.players.get(guid);
        if (p != null) {
            return p;
        }
        return m.creatures.get(guid);
    }

    public int allocInstance() {
        return (int) nextInstanceId++;
    }
}
