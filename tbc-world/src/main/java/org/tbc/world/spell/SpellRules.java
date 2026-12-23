package org.tbc.world.spell;

import org.tbc.world.combat.Factions;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** spell_template columns that only spell scripts and target checks read, keyed by spell id. */
public final class SpellRules {
    private static final Logger log = LoggerFactory.getLogger(SpellRules.class);

    /** {@code multiplier} is DmgMultiplier1; {@code perLevel} is EffectRealPointsPerLevel1. */
    public record Row(int family, long familyFlags, int targetAuraState, float multiplier, float perLevel,
                      int spellLevel, int maxLevel) {
    }

    private static final Row NONE = new Row(0, 0L, 0, 1f, 0f, 0, 0);

    private final Map<Integer, Row> rows = new HashMap<>();
    /** Set by the world. Null in domain tests: every creature is then an enemy. */
    public Factions factions;

    /** dbscripts_on_spell and dbscripts_on_event; the world sets it. */
    public interface ScriptStart {
        void spell(Unit caster, Unit target, int spellId);

        void event(Unit caster, Unit target, int eventId);
    }

    public ScriptStart scripts = new ScriptStart() {
        @Override
        public void spell(Unit caster, Unit target, int spellId) {
        }

        @Override
        public void event(Unit caster, Unit target, int eventId) {
        }
    };

    SpellRules() {
        // Execute Rank 1, for an engine without spell_template.
        put(5308, new Row(4, 0x20000000L, Unit.AURA_STATE_HEALTHLESS_20_PERCENT, 0.3f, 0f, 24, 0));
    }

    public void put(int spellId, Row row) {
        rows.put(spellId, row);
    }

    Row of(int spellId) {
        return rows.getOrDefault(spellId, NONE);
    }

    /** Unit::CalculateSpellEffectValue for effect 1: rolled base plus the per-level part. */
    int amount(Unit caster, SpellEngine.SpellInfo sp) {
        Row row = of(sp.id());
        int level = row.maxLevel() > 0 ? Math.min(caster.level, row.maxLevel()) : caster.level;
        int base = (sp.minDmg() + sp.maxDmg()) / 2;
        return base + (int) (Math.max(0, level - row.spellLevel()) * row.perLevel());
    }

    /**
     * TargetAuraState for the two states {@link Unit#setHealth} maintains. The others
     * (Conflagrate, Swiftmend, ...) are not tracked, so refusing on them would block the spell.
     */
    boolean targetStateMissing(Unit caster, Unit target, int spellId) {
        int state = of(spellId).targetAuraState();
        if (target == caster || (state != Unit.AURA_STATE_HEALTHLESS_20_PERCENT
                && state != Unit.AURA_STATE_HEALTHLESS_35_PERCENT)) {
            return false;
        }
        return !target.hasAuraState(state);
    }

    /** Unit::CanAssistSpell, reduced to what a targeted spell can meet. */
    boolean friendly(Player caster, Unit target) {
        if (target == caster) {
            return true;
        }
        if (target instanceof Creature && factions == null) {
            return caster.pet != null && target.guid == caster.pet.guid;
        }
        return target != caster.duelOpponent && !Relations.canAttack(caster, target, factions);
    }

    /** Own query, so an export without these columns still loads every spell. */
    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, SpellFamilyName, SpellFamilyFlags, TargetAuraState, "
                     + "DmgMultiplier1, EffectRealPointsPerLevel1, SpellLevel, MaxLevel FROM spell_template"
                     + " WHERE SpellFamilyName <> 0 OR TargetAuraState <> 0")) {
            while (rs.next()) {
                put(rs.getInt("Id"), new Row(rs.getInt("SpellFamilyName"), rs.getBigDecimal("SpellFamilyFlags").longValue(),
                        rs.getInt("TargetAuraState"), rs.getFloat("DmgMultiplier1"),
                        rs.getFloat("EffectRealPointsPerLevel1"), rs.getInt("SpellLevel"), rs.getInt("MaxLevel")));
            }
        } catch (Exception e) {
            log.warn("spell_template script columns not loaded: {}", e.getMessage());
        }
    }
}
