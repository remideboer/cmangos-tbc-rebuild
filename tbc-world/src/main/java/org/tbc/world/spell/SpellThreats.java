package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Table spell_threat, and the spells whose attributes forbid threat on an enemy. */
public final class SpellThreats {
    private static final Logger log = LoggerFactory.getLogger(SpellThreats.class);
    private static final int ATTR_EX_NO_THREAT = 0x400;
    private static final int ATTR_EX_THREAT_ONLY_ON_MISS = 0x200000;
    private static final int ATTR_EX2_NO_INITIAL_THREAT = 0x400000;
    private static final int ATTR_EX3_PVP_ENABLING = 0x1;
    private static final int ATTR_EX4_NO_HARMFUL_THREAT = 0x10;
    private static final Row DEFAULT = new Row(0, 1f, 0f);

    /** {@code flat} comes on top when the spell lands; {@code perAttackPower} is a part of attack power added to it. */
    public record Row(int flat, float multiplier, float perAttackPower) {
    }

    private final Map<Integer, Row> rows = new HashMap<>();
    private final Set<Integer> harmless = new HashSet<>();
    private final Set<Integer> unnoticed = new HashSet<>();
    private final Set<Integer> noticedOnMiss = new HashSet<>();

    public void put(int spellId, Row row) {
        rows.put(spellId, row);
    }

    public void putHarmless(int spellId) {
        harmless.add(spellId);
    }

    public void putAttributes(int spellId, int ex, int ex2, int ex3) {
        if ((ex & ATTR_EX_NO_THREAT) != 0
                || (ex2 & ATTR_EX2_NO_INITIAL_THREAT) != 0 && (ex3 & ATTR_EX3_PVP_ENABLING) == 0) {
            unnoticed.add(spellId);
        }
        if ((ex & ATTR_EX_THREAT_ONLY_ON_MISS) != 0) {
            noticedOnMiss.add(spellId);
        }
    }

    /** The target takes the spell as an attack. Mind Soothe only gives the caster away when it fails. */
    boolean noticed(int spellId, boolean landed) {
        return !unnoticed.contains(spellId) && !(landed && noticedOnMiss.contains(spellId));
    }

    Row of(int spellId) {
        return rows.getOrDefault(spellId, DEFAULT);
    }

    /** The damage of this spell raises no threat. */
    boolean harmless(int spellId) {
        return harmless.contains(spellId);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, AttributesEx, AttributesEx2, AttributesEx3, AttributesEx4 "
                     + "FROM spell_template")) {
            while (rs.next()) {
                putAttributes(rs.getInt("Id"), SpellTemplateLoader.sqlInt(rs, "AttributesEx"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx2"), SpellTemplateLoader.sqlInt(rs, "AttributesEx3"));
                if ((SpellTemplateLoader.sqlInt(rs, "AttributesEx") & ATTR_EX_NO_THREAT) != 0
                        || (SpellTemplateLoader.sqlInt(rs, "AttributesEx4") & ATTR_EX4_NO_HARMFUL_THREAT) != 0) {
                    putHarmless(rs.getInt("Id"));
                }
            }
        } catch (Exception e) {
            log.warn("spells without threat not loaded: {}", e.getMessage());
        }
        // The row of rank 1 counts for the ranks without a row of their own, so the own rows come last.
        load(c, "SELECT r.spell_id, t.Threat, t.multiplier, t.ap_bonus FROM spell_threat t "
                + "JOIN spell_chain r ON r.first_spell = t.entry");
        load(c, "SELECT entry, Threat, multiplier, ap_bonus FROM spell_threat");
    }

    private void load(Connection c, String sql) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                put(rs.getInt(1), new Row(rs.getInt(2), rs.getFloat(3), rs.getFloat(4)));
            }
        } catch (Exception e) {
            log.warn("spell_threat not loaded, spells use the default threat: {}", e.getMessage());
        }
    }
}
