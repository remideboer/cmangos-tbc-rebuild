package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;

/**
 * CMaNGOS Creature::SelectLevel armor: creature_template_classlevelstats BaseArmor of the creature's own level and
 * class times ArmorMultiplier. The Armor column counts only without such a row, or with a negative multiplier.
 */
final class CreatureArmorLoader {
    private static final Logger log = LoggerFactory.getLogger(CreatureArmorLoader.class);

    private CreatureArmorLoader() {
    }

    static void load(Connection c, Map<Integer, Integer> into) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT t.Entry, t.Armor, t.ArmorMultiplier, s.BaseArmor FROM creature_template t "
                        + "LEFT JOIN creature_template_classlevelstats s "
                        + "ON s.Class = t.UnitClass AND s.Level = t.MinLevel");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                float multiplier = rs.getFloat(3);
                int base = rs.getInt(4);
                boolean byLevel = !rs.wasNull() && multiplier >= 0;
                int armor = byLevel ? Math.round(base * multiplier) : rs.getInt(2);
                if (armor > 0) {
                    into.put(rs.getInt(1), armor);
                }
            }
            log.info("loaded armor for {} creature_template rows", into.size());
        } catch (Exception e) {
            log.warn("creature armor not loaded, creatures have none: {}", e.getMessage());
        }
    }
}
