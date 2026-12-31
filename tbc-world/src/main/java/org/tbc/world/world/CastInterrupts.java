package org.tbc.world.world;

import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.CastInterrupt;

/** Stops the casts of players who were stunned, feared, confused, charmed or killed since the last tick. */
final class CastInterrupts {
    private CastInterrupts() {
    }

    static void tick(World world) {
        for (GameMap m : world.maps.all()) {
            for (Player p : m.players()) {
                if (CastInterrupt.unable(p)) {
                    CastInterrupt.stop(world.spells, p);
                }
            }
        }
    }
}
