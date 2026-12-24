package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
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

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, target_map, target_position_x, target_position_y, "
                     + "target_position_z, target_orientation FROM spell_target_position")) {
            while (rs.next()) {
                put(rs.getInt(1), new Place(rs.getInt(2), rs.getFloat(3), rs.getFloat(4), rs.getFloat(5), rs.getFloat(6)));
            }
            log.info("loaded {} spell destinations", places.size());
        } catch (Exception e) {
            log.warn("spell_target_position load failed: {}", e.getMessage());
        }
    }
}
