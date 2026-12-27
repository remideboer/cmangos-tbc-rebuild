package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.escort.Escorts;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

/** creature_addon by spawn and creature_template_addon by entry. */
public final class CreatureAddons {
    private static final Logger log = LoggerFactory.getLogger(CreatureAddons.class);

    public final Map<Integer, CreatureAddon> bySpawn = new HashMap<>();
    public final Map<Integer, CreatureAddon> byEntry = new HashMap<>();

    /** Creature::GetCreatureAddon: the row of the spawn replaces the one of the template as a whole. */
    CreatureAddon of(Creature c) {
        CreatureAddon own = c.spawnId > 0 ? bySpawn.get(c.spawnId) : null;
        return own != null ? own : byEntry.get(c.entry);
    }

    /** A creature that comes into the world, or back into it. Its auras follow with the first tick near a player. */
    public void pose(Creature c) {
        c.addon = of(c);
        c.addonAurasDue = c.addon != null && !c.addon.auras().isEmpty();
        c.outOfPose = false;
        if (c.addon != null) {
            c.addon.pose(c);
        }
        Escorts.pose(c);
    }

    void load(Connection c) {
        load(c, "SELECT guid, mount, stand_state, sheath_state, emote, auras FROM creature_addon", bySpawn);
        load(c, "SELECT entry, mount, stand_state, sheath_state, emote, auras FROM creature_template_addon", byEntry);
    }

    private static void load(Connection c, String sql, Map<Integer, CreatureAddon> into) {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                into.put((int) rs.getLong(1), new CreatureAddon((int) rs.getLong(2), rs.getInt(3), rs.getInt(4),
                        (int) rs.getLong(5), CreatureAddon.spells(rs.getString(6))));
            }
            log.info("loaded {} creature addon rows", into.size());
        } catch (Exception e) {
            log.warn("creature addons not loaded, those creatures just stand there: {}", e.getMessage());
        }
    }
}
