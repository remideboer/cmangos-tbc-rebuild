package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Spells that come and go with another spell (CMaNGOS SpellMgr::LoadSpellLearnSpells): the talent Mangle teaches the
 * bear and the cat form of it. From {@code spell_learn_spell} and the learn effects in {@code spell_template}.
 */
public final class LearnsWith {
    private static final Logger log = LoggerFactory.getLogger(LearnsWith.class);
    private final Map<Integer, Set<Integer>> taught = new HashMap<>();

    public void put(int spell, int alsoTaught) {
        if (alsoTaught > 0) {
            taught.computeIfAbsent(spell, k -> new LinkedHashSet<>()).add(alsoTaught);
        }
    }

    public Set<Integer> of(int spell) {
        return taught.getOrDefault(spell, Set.of());
    }

    void load(Connection c) {
        for (int i = 1; i <= 3; i++) {
            query(c, "SELECT Id, EffectTriggerSpell" + i + " FROM spell_template WHERE Effect" + i + " = "
                    + SpellEngine.EFFECT_LEARN_SPELL);
        }
        query(c, "SELECT entry, SpellID FROM spell_learn_spell");
    }

    private void query(Connection c, String sql) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                put(rs.getInt(1), rs.getInt(2));
            }
        } catch (SQLException e) {
            log.warn("taught spells not loaded: {}", e.getMessage());
        }
    }
}
