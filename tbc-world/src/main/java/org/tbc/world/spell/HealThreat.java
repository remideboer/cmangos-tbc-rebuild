package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Threat of heals. CMaNGOS Spell::DoAllEffectOnTarget and PeriodicTick: half of the health that was really gained,
 * times the multiplier of spell_threat, goes to every enemy that hates the healed unit.
 */
public final class HealThreat {
    private static final Logger log = LoggerFactory.getLogger(HealThreat.class);
    private static final float PER_HEALTH = 0.5f;
    private static final int ATTR_EX_NO_THREAT = 0x400;
    private static final int ATTR_EX2_NO_INITIAL_THREAT = 0x00400000;
    private static final int ATTR_EX4_NO_HELPFUL_THREAT = 0x8;
    private static final int CROWD_CONTROLLED = Unit.UNIT_FLAG_CONFUSED | Unit.UNIT_FLAG_FLEEING | Unit.UNIT_FLAG_STUNNED;

    /** HostileRefManager::threatAssist: the world knows who hates {@code healed}. */
    public interface Assist {
        void assist(Unit healer, Unit healed, float threat);
    }

    private final Map<Integer, Float> multipliers = new HashMap<>();
    private final Set<Integer> silent = new HashSet<>();
    /** Set by the world. */
    public Assist assist = (healer, healed, threat) -> {
    };

    public void putMultiplier(int spellId, float multiplier) {
        multipliers.put(spellId, multiplier);
    }

    public void putSilent(int spellId) {
        silent.add(spellId);
    }

    /** Gives {@code target} the heal, notes its full worth for the combat log and raises threat for what fitted. */
    void land(Unit healer, Unit target, int amount, boolean critical, SpellEngine.SpellInfo sp) {
        int before = target.health();
        target.setHealth(before + amount);
        target.heals.add(amount, critical);
        raise(healer, target, target.health() - before, sp);
    }

    /** A tick of a heal over time: only while the healer is in a fight and has control of itself. */
    void tick(Unit healer, Unit target, int gained, SpellEngine.SpellInfo sp) {
        int flags = healer == null ? 0 : healer.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        if ((flags & Unit.UNIT_FLAG_IN_COMBAT) != 0 && (flags & CROWD_CONTROLLED) == 0) {
            raise(healer, target, gained, sp);
        }
    }

    private void raise(Unit healer, Unit target, int gained, SpellEngine.SpellInfo sp) {
        if (healer == null || silent.contains(sp.id())) {
            return;
        }
        float threat = gained * PER_HEALTH * multipliers.getOrDefault(sp.id(), 1f);
        if (sp.school() != 0) {
            threat *= healer.threatModifier(Integer.numberOfTrailingZeros(sp.school()));
        }
        assist.assist(healer, target, threat);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, AttributesEx, AttributesEx2, AttributesEx4 FROM spell_template")) {
            while (rs.next()) {
                if ((SpellTemplateLoader.sqlInt(rs, "AttributesEx") & ATTR_EX_NO_THREAT) != 0
                        || (SpellTemplateLoader.sqlInt(rs, "AttributesEx2") & ATTR_EX2_NO_INITIAL_THREAT) != 0
                        || (SpellTemplateLoader.sqlInt(rs, "AttributesEx4") & ATTR_EX4_NO_HELPFUL_THREAT) != 0) {
                    putSilent(rs.getInt("Id"));
                }
            }
        } catch (Exception e) {
            log.warn("spells without threat not loaded: {}", e.getMessage());
        }
        // The row of rank 1 counts for the ranks without a row of their own, so the own rows come last.
        load(c, "SELECT r.spell_id, t.multiplier FROM spell_threat t JOIN spell_chain r ON r.first_spell = t.entry");
        load(c, "SELECT entry, multiplier FROM spell_threat");
    }

    private void load(Connection c, String sql) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                putMultiplier(rs.getInt(1), rs.getFloat(2));
            }
        } catch (Exception e) {
            log.warn("spell_threat not loaded, heals use the default threat: {}", e.getMessage());
        }
    }
}
