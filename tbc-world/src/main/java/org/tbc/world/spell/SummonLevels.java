package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The level of a creature that fights beside the NPC that summoned it, and what it is worth at that level: CMaNGOS
 * Spell::EffectSummonType, EffectSummonPet and Creature::SelectLevel. The template of an Imp Minion says level 46,
 * also for the imp of a trainer of level 8.
 *
 * <p>Changes when: the pet of an NPC gets another level, or other stats at its level.
 * <p>Works with: {@link SpellRules} (holds it), {@link PetBodies} (asks it for each new body), {@link PetStats} (the
 * same for the pets of players).
 */
public final class SummonLevels {
    private static final Logger log = LoggerFactory.getLogger(SummonLevels.class);
    private static final int EFFECTS = 3;
    private static final float ATTACK_POWER_PER_DAMAGE = 14f;
    private static final float SECOND_MS = 1_000f;
    private static final float SPREAD = 1.5f;

    /** What creature_template multiplies the values of its class with. */
    public record Factors(float health, float mana, float armor, float damage, float variance) {
    }

    /** One kind of creature. */
    public record Kind(int minLevel, int maxLevel, int unitClass, boolean outland, int swingMs, Factors factors) {
    }

    /** One row of creature_template_classlevelstats. */
    public record Base(int health, int mana, int armor, float damage, int attackPower) {
    }

    private record Rank(int unitClass, int level, boolean outland) {
    }

    private record Summon(int spell, int creature) {
    }

    private final Map<Integer, Kind> kinds = new HashMap<>();
    private final Map<Rank, Base> bases = new HashMap<>();
    /** EffectMultipleValue: levels on top of those of the summoner, mostly below zero. */
    private final Map<Summon, Float> extra = new HashMap<>();
    private final Set<Integer> called = new HashSet<>();

    public void put(int creature, Kind kind) {
        kinds.put(creature, kind);
    }

    public void putBase(int unitClass, int level, boolean outland, Base base) {
        bases.put(new Rank(unitClass, level, outland), base);
    }

    public void putExtra(int spell, int creature, float levels) {
        extra.put(new Summon(spell, creature), levels);
        called.add(creature);
    }

    /** At the level of its template, or without its row, a creature keeps the stats of its template. */
    void apply(Creature body, Unit summoner, SpellInfo sp, boolean pet) {
        Kind kind = kinds.get(body.entry);
        if (kind == null) {
            return;
        }
        float more = extra.getOrDefault(new Summon(sp.id(), body.entry), 0f);
        int level = pet ? (int) Math.max(1f, summoner.level + more) : guardianLevel(kind, summoner.level, more);
        if (level == body.level) {
            return;
        }
        body.level = level;
        body.setInt(UpdateFields.UNIT_FIELD_LEVEL, level);
        Base base = bases.get(new Rank(kind.unitClass, level, kind.outland));
        if (base != null) {
            grow(body, kind, base);
        }
    }

    /** Within the bounds of its template; only a value of zero or less counts for a guardian. */
    private static int guardianLevel(Kind kind, int summoner, float more) {
        int level = Math.max(Math.min(summoner, kind.maxLevel), kind.minLevel);
        return more <= 0f && level + more >= 1f ? (int) (level + more) : level;
    }

    private static void grow(Creature body, Kind kind, Base base) {
        Factors by = kind.factors;
        int health = Math.max(1, (int) (base.health * by.health));
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, health);
        body.setHealth(health);
        body.applyMana((int) (base.mana * by.mana));
        body.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, Math.round(base.armor * by.armor));
        float power = base.attackPower / ATTACK_POWER_PER_DAMAGE * kind.swingMs / SECOND_MS;
        float min = (base.damage * by.variance + power) * by.damage;
        body.applyCombatStats(min, min * SPREAD, kind.swingMs, body.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH));
    }

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            for (int i = 1; i <= EFFECTS; i++) {
                loadExtra(st, i);
            }
            try (ResultSet rs = st.executeQuery("SELECT Entry, MinLevel, MaxLevel, UnitClass, Expansion, "
                    + "MeleeBaseAttackTime, HealthMultiplier, PowerMultiplier, ArmorMultiplier, DamageMultiplier, "
                    + "DamageVariance FROM creature_template")) {
                while (rs.next()) {
                    loadKind(rs);
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Class, Level, BaseHealthExp0, BaseHealthExp1, BaseMana, "
                    + "BaseArmor, BaseDamageExp0, BaseDamageExp1, BaseMeleeAttackPower "
                    + "FROM creature_template_classlevelstats")) {
                while (rs.next()) {
                    for (int exp = 0; exp <= 1; exp++) {
                        putBase(rs.getInt("Class"), rs.getInt("Level"), exp == 1, new Base(
                                rs.getInt("BaseHealthExp" + exp), rs.getInt("BaseMana"), rs.getInt("BaseArmor"),
                                rs.getFloat("BaseDamageExp" + exp), rs.getInt("BaseMeleeAttackPower")));
                    }
                }
            }
        } catch (SQLException e) {
            log.warn("the pets of NPCs keep the level of their template: {}", e.getMessage());
        }
    }

    private void loadExtra(Statement st, int effect) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT Id, EffectMiscValue" + effect + ", EffectMultipleValue" + effect
                + " FROM spell_template WHERE Effect" + effect + " IN (" + SpellEngine.EFFECT_SUMMON + ", "
                + SpellEngine.EFFECT_SUMMON_PET + ")")) {
            while (rs.next()) {
                putExtra(rs.getInt(1), rs.getInt(2), rs.getFloat(3));
            }
        }
    }

    /** Only what some spell calls. */
    private void loadKind(ResultSet rs) throws SQLException {
        int entry = rs.getInt("Entry");
        if (!called.contains(entry)) {
            return;
        }
        put(entry, new Kind(rs.getInt("MinLevel"), rs.getInt("MaxLevel"), rs.getInt("UnitClass"),
                rs.getInt("Expansion") > 0, rs.getInt("MeleeBaseAttackTime"),
                new Factors(factor(rs, "HealthMultiplier"), factor(rs, "PowerMultiplier"),
                        factor(rs, "ArmorMultiplier"), factor(rs, "DamageMultiplier"), rs.getFloat("DamageVariance"))));
    }

    /** Zero or less stands for no factor. */
    private static float factor(ResultSet rs, String column) throws SQLException {
        float value = rs.getFloat(column);
        return value > 0f ? value : 1f;
    }
}
