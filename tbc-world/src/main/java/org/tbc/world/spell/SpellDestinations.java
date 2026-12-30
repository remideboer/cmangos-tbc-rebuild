package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.gamedata.SpellTables;

import java.util.HashMap;
import java.util.Map;

/** spell_target_position: where a teleport with TARGET_LOCATION_DATABASE ends. */
public final class SpellDestinations {
    private static final Logger log = LoggerFactory.getLogger(SpellDestinations.class);

    public record Place(int map, float x, float y, float z, float o) {
    }

    private final Map<Integer, Place> places = new HashMap<>();

    public void put(int spell, Place place) {
        places.put(spell, place);
    }

    /** Null when the spell has no fixed place. */
    public Place of(int spell) {
        return places.get(spell);
    }

    void load(SpellTables tables) {
        tables.places().forEach(p -> put(p.spell(), new Place(p.map(), p.x(), p.y(), p.z(), p.facing())));
        log.info("loaded {} spell destinations", places.size());
    }
}
