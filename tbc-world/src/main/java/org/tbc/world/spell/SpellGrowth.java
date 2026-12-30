package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What a spell is worth at the level of its caster, as in CMaNGOS WorldObject::CalculateSpellEffectValue: points for
 * every level that the caster has over the spell, and the spells of creatures that follow the damage of the creature.
 *
 * <p>Changes when: a spell has to grow in another way with the level of its caster.
 * <p>Works with: {@link SpellRules} (asks it for each effect), {@link AuraEngine} (kinds of auras that grow along).
 */
public final class SpellGrowth {
    private static final Logger log = LoggerFactory.getLogger(SpellGrowth.class);
    private static final int ATTR_SCALES_WITH_CREATURE_LEVEL = 0x80000;
    private static final int EFFECTS = 3;
    private static final Set<Integer> DAMAGE_AURAS = Set.of(SpellEngine.SPELL_AURA_PERIODIC_DAMAGE,
            AuraEngine.SPELL_AURA_PERIODIC_LEECH, AuraEngine.SPELL_AURA_SCHOOL_ABSORB,
            AuraEngine.SPELL_AURA_POWER_BURN_MANA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE,
            AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH);
    /** School damage, drain, environment, leech, heal, weapon damage, burn, normalized weapon damage, trigger with value. */
    private static final Set<Integer> DAMAGE_EFFECTS = Set.of(2, 8, 7, 9, 10, 17, 58, 62, 121, 142);

    /**
     * {@code perLevel} is EffectRealPointsPerLevel of each effect. Levels count from {@code spellLevel}, not below
     * {@code baseLevel} and not above {@code maxLevel} (0 is no limit).
     */
    public record Row(int baseLevel, int spellLevel, int maxLevel, boolean ofCreature, float... perLevel) {
        private int at(int level, int effect) {
            int counted = maxLevel > 0 && level > maxLevel ? maxLevel : Math.max(level, baseLevel);
            return effect < perLevel.length ? (int) (perLevel[effect] * (counted - spellLevel)) : 0;
        }
    }

    private record Kind(int unitClass, int level, boolean outland) {
    }

    private final SpellRules rules;
    private final Map<Integer, Row> rows = new HashMap<>();
    private final Map<Kind, Float> damage = new HashMap<>();
    /** creature_template entries with Expansion 1. */
    private final Set<Integer> outland = new HashSet<>();

    SpellGrowth(SpellRules rules) {
        this.rules = rules;
    }

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    /** creature_template_classlevelstats BaseDamage. */
    public void putDamage(int unitClass, int level, float classic, float burningCrusade) {
        damage.put(new Kind(unitClass, level, false), classic);
        damage.put(new Kind(unitClass, level, true), burningCrusade);
    }

    boolean grows(int spell) {
        return rows.containsKey(spell);
    }

    /** Without spell_template no spell grows, except as a test or a seed says so. */
    boolean loaded() {
        return !rows.isEmpty();
    }

    /** What effect {@code index} gains at {@code level}; {@code unknown} where nothing is loaded. */
    int grown(int spell, int level, int index, int unknown) {
        Row row = rows.get(spell);
        return row != null ? row.at(level, index) : loaded() ? 0 : unknown;
    }

    /** The amount of an effect before talents: {@code base} from the template and the levels of the caster. */
    int grown(Unit caster, int spell, int index, int base) {
        Row row = rows.get(spell);
        if (row != null) {
            return base + row.at(caster.level, index);
        }
        return index == 0 ? base + rules.perLevel(caster, spell) : base;
    }

    /** Spells made for a creature of one level do the damage of the creature that casts them. */
    int scaled(Unit caster, SpellInfo sp, int amount) {
        Row row = rows.get(sp.id());
        if (row == null || !row.ofCreature || row.spellLevel <= 0 || !(caster instanceof Creature c)
                || !(sp.aura() != 0 ? DAMAGE_AURAS.contains(sp.aura()) : DAMAGE_EFFECTS.contains(sp.effect()))) {
            return amount;
        }
        boolean burningCrusade = outland.contains(c.entry);
        float its = damage.getOrDefault(new Kind(c.unitClass, c.level, burningCrusade), 0f);
        float spells = damage.getOrDefault(new Kind(c.unitClass, row.spellLevel, burningCrusade), 0f);
        return its <= 0f || spells <= 0f ? amount : (int) (amount * (its / spells));
    }

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT Id, BaseLevel, SpellLevel, MaxLevel, Attributes, "
                    + "EffectRealPointsPerLevel1, EffectRealPointsPerLevel2, EffectRealPointsPerLevel3 FROM spell_template")) {
                while (rs.next()) {
                    row(rs);
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Class, Level, BaseDamageExp0, BaseDamageExp1 "
                    + "FROM creature_template_classlevelstats")) {
                while (rs.next()) {
                    putDamage(rs.getInt(1), rs.getInt(2), rs.getFloat(3), rs.getFloat(4));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Entry FROM creature_template WHERE Expansion = 1")) {
                while (rs.next()) {
                    outland.add(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            log.warn("spells do not grow with the level of the caster: {}", e.getMessage());
        }
    }

    private void row(ResultSet rs) throws SQLException {
        float[] perLevel = new float[EFFECTS];
        boolean any = false;
        for (int i = 0; i < EFFECTS; i++) {
            perLevel[i] = rs.getFloat("EffectRealPointsPerLevel" + (i + 1));
            any |= perLevel[i] != 0f;
        }
        boolean ofCreature = (SpellTemplateLoader.sqlInt(rs, "Attributes") & ATTR_SCALES_WITH_CREATURE_LEVEL) != 0;
        if (any || ofCreature) {
            put(rs.getInt("Id"), new Row(rs.getInt("BaseLevel"), rs.getInt("SpellLevel"), rs.getInt("MaxLevel"),
                    ofCreature, perLevel));
        }
    }
}
