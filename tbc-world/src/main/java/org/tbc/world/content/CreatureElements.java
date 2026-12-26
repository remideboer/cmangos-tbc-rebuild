package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/** creature_template Resistance* and DamageSchool: what a creature resists, and the school of its own blows. */
public final class CreatureElements {
    private static final Logger log = LoggerFactory.getLogger(CreatureElements.class);
    private static final String[] RESISTANCES = {"ResistanceHoly", "ResistanceFire", "ResistanceNature",
            "ResistanceFrost", "ResistanceShadow", "ResistanceArcane"};

    /** {@code school} is 0 for physical to 6 for arcane; the resistances start at holy. */
    public record Row(int school, int... resistances) {
    }

    private static final Row PLAIN = new Row(0, new int[RESISTANCES.length]);

    private final Map<Integer, Row> rows = new HashMap<>();

    public void put(int entry, int school, int holy, int fire, int nature, int frost, int shadow, int arcane) {
        rows.put(entry, new Row(school, holy, fire, nature, frost, shadow, arcane));
    }

    public void apply(Creature c, int entry) {
        Row row = rows.getOrDefault(entry, PLAIN);
        c.swingSchool = 1 << row.school;
        for (int i = 0; i < RESISTANCES.length; i++) {
            c.setInt(UpdateFields.UNIT_FIELD_RESISTANCES + 1 + i, row.resistances[i]);
        }
    }

    void load(Connection c) {
        String some = String.join(" <> 0 OR ", RESISTANCES) + " <> 0";
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT Entry, DamageSchool, "
                + String.join(", ", RESISTANCES) + " FROM creature_template WHERE DamageSchool <> 0 OR " + some)) {
            while (rs.next()) {
                int[] resistances = new int[RESISTANCES.length];
                for (int i = 0; i < resistances.length; i++) {
                    resistances[i] = rs.getInt(RESISTANCES[i]);
                }
                rows.put(rs.getInt("Entry"), new Row(rs.getInt("DamageSchool"), resistances));
            }
            log.info("loaded schools or resistances for {} creature_template rows", rows.size());
        } catch (Exception e) {
            log.warn("creature resistances not loaded, creatures resist nothing: {}", e.getMessage());
        }
    }
}
