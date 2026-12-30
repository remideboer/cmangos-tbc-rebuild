package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * Which kinds of weapon a spell asks for, as Backstab asks for a dagger (EquippedItemSubClassMask).
 *
 * <p>Changes when: a spell can ask for something else in the hands.
 * <p>Works with: {@link SpellRules} (loads it), {@code CompanionUpgrades} (keeps the weapon that the bar needs).
 */
public final class SpellWeapons {
    private static final Logger log = LoggerFactory.getLogger(SpellWeapons.class);
    private static final int WEAPON = 2;

    private final Map<Integer, Integer> kinds = new HashMap<>();

    public void put(int spell, int subClassMask) {
        kinds.put(spell, subClassMask);
    }

    /** A bit for each subclass that will do; 0 when any will. */
    public int of(int spell) {
        return kinds.getOrDefault(spell, 0);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, EquippedItemSubClassMask FROM spell_template "
                     + "WHERE EquippedItemClass = " + WEAPON + " AND EquippedItemSubClassMask <> 0")) {
            while (rs.next()) {
                put(rs.getInt("Id"), SpellTemplateLoader.sqlInt(rs, "EquippedItemSubClassMask"));
            }
        } catch (Exception e) {
            log.warn("weapons that spells ask for not loaded: {}", e.getMessage());
        }
    }
}
