package org.tbc.world.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Player;
import org.tbc.world.map.SurroundingTiles;
import org.tbc.world.session.WorldSession;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Who arrives where the building files are not read yet waits, without the others: the packets of that player stay in
 * the queue and nothing happens to them. The client shows its loading screen. See docs/features/building-files.md.
 */
public final class Arrivals {
    private static final Logger log = LoggerFactory.getLogger(Arrivals.class);

    private record Place(int mapId, float x, float y) {
    }

    private static final class Wait {
        final long since = System.nanoTime();
        final List<Runnable> then = new ArrayList<>();
        Place place;
    }

    private final Map<WorldSession, Wait> waits = new HashMap<>();
    private final SurroundingTiles tiles;

    public Arrivals(SurroundingTiles tiles) {
        this.tiles = tiles;
    }

    /** Runs {@code then} at once, or in the tick after everything around that place is read. */
    public void whenRead(WorldSession s, int mapId, float x, float y, Runnable then) {
        if (s == null || !waits.containsKey(s) && read(new Place(mapId, x, y))) {
            then.run();
            return;
        }
        Wait wait = waits.computeIfAbsent(s, k -> new Wait());
        wait.place = new Place(mapId, x, y);
        wait.then.add(then);
    }

    /** True as long as this player waits. A closed connection does not wait. */
    boolean holds(WorldSession s) {
        Player p = s.player();
        Wait wait = waits.get(s);
        if (p == null && (wait == null || wait.place == null || s.socketClosed())) {
            waits.remove(s);
            return false;
        }
        Place here = p == null ? wait.place : new Place(p.mapId, p.x, p.y);
        if (!s.socketClosed() && !read(here)) {
            if (wait == null) {
                waits.put(s, new Wait());
            }
            return true;
        }
        tiles.ahead(here.mapId, here.x, here.y);
        if (wait != null) {
            waits.remove(s);
            log.info("Building files: {} waited {} ms on map {}", p == null ? "a login" : p.name,
                    (System.nanoTime() - wait.since) / 1_000_000, here.mapId);
            wait.then.forEach(Runnable::run);
        }
        return false;
    }

    private boolean read(Place at) {
        return tiles.ready(at.mapId, at.x, at.y, SurroundingTiles.PLAYER_YARDS);
    }
}
