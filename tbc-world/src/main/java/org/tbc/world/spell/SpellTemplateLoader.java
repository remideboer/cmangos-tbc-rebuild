package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Reads {@code spell_template}, the CMaNGOS copy of Spell.dbc, and hands every row to {@link SpellCatalog}, with
 * what only the client files have, such as durations.
 *
 * <p>Changes when: the table has another column that everybody needs. A column for one subject is read by the class of
 * that subject.
 * <p>Works with: {@link SpellCatalog} (what it fills), {@link SpellTemplateRow} (one row), {@link DbcFile} (reads the
 * client files), {@code WorldBootstrap} (starts it).
 */
public final class SpellTemplateLoader {
    private static final Logger log = LoggerFactory.getLogger(SpellTemplateLoader.class);

    private SpellTemplateLoader() {
    }

    public static void load(DbPool world, Path dataDir, SpellEngine spells) {
        if (world == null || spells == null) {
            return;
        }
        Map<Integer, Integer> castMs = castTimes(dataDir);
        Map<Integer, Integer> durationMs = durations(dataDir);
        Map<Integer, Integer> durationMax = durationMaxes(dataDir);
        Map<Integer, Float> range = ranges(dataDir);
        try (Connection c = world.get();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT Id, CastingTimeIndex, RecoveryTime, StartRecoveryTime, DurationIndex, ManaCost, RangeIndex, "
                             + "powerType, "
                             + "Effect1, Effect2, Effect3, EffectDieSides1, EffectDieSides2, EffectDieSides3, "
                             + "EffectBasePoints1, EffectBasePoints2, EffectBasePoints3, "
                             + "EffectApplyAuraName1, EffectApplyAuraName2, EffectApplyAuraName3, "
                             + "EffectAmplitude1, EffectAmplitude2, EffectAmplitude3, "
                             + "EffectMiscValue1, EffectMiscValue2, EffectMiscValue3, "
                             + "EffectItemType1, EffectItemType2, EffectItemType3, "
                             + "ProcFlags, EffectTriggerSpell1, EffectTriggerSpell2, EffectTriggerSpell3, "
                             + "SchoolMask, EquippedItemClass, AttributesEx2, MaxLevel, SpellLevel, "
                             + "EffectBonusCoefficient1, EffectBonusCoefficient2, EffectBonusCoefficient3, "
                             + "EffectBonusCoefficientFromAP1, EffectBonusCoefficientFromAP2, "
                             + "EffectBonusCoefficientFromAP3, AttributesEx, EffectPointsPerComboPoint1, "
                             + "SpellFamilyFlags, EffectImplicitTargetA1, EffectImplicitTargetA2, "
                             + "EffectImplicitTargetA3 FROM spell_template")) {
            int n = 0;
            while (rs.next()) {
                int id = sqlInt(rs, "Id");
                SpellLosRules.put(id, sqlInt(rs, "AttributesEx2"));
                spells.catalog.putTemplate(new SpellTemplateRow(id,
                        sqlInt(rs, "Effect1"), sqlInt(rs, "EffectApplyAuraName1"), sqlInt(rs, "SchoolMask"),
                        sqlInt(rs, "ManaCost"),
                        points(sqlInt(rs, "EffectBasePoints1"), sqlInt(rs, "EffectDieSides1"), true),
                        points(sqlInt(rs, "EffectBasePoints1"), sqlInt(rs, "EffectDieSides1"), false),
                        range.getOrDefault(sqlInt(rs, "RangeIndex"), 0f),
                        castMs.getOrDefault(sqlInt(rs, "CastingTimeIndex"), 0),
                        sqlInt(rs, "StartRecoveryTime"),
                        sqlInt(rs, "RecoveryTime"),
                        durationMs.getOrDefault(sqlInt(rs, "DurationIndex"), 0),
                        sqlInt(rs, "Effect2"), sqlInt(rs, "EffectApplyAuraName2"),
                        points(sqlInt(rs, "EffectBasePoints2"), sqlInt(rs, "EffectDieSides2"), true),
                        points(sqlInt(rs, "EffectBasePoints2"), sqlInt(rs, "EffectDieSides2"), false),
                        sqlInt(rs, "Effect3"), sqlInt(rs, "EffectApplyAuraName3"),
                        points(sqlInt(rs, "EffectBasePoints3"), sqlInt(rs, "EffectDieSides3"), true),
                        points(sqlInt(rs, "EffectBasePoints3"), sqlInt(rs, "EffectDieSides3"), false),
                        sqlInt(rs, "ProcFlags"), triggerSpell(rs),
                        misc(rs, 1), misc(rs, 2), misc(rs, 3),
                        sqlInt(rs, "EffectAmplitude1"), sqlInt(rs, "EffectAmplitude2"), sqlInt(rs, "EffectAmplitude3"),
                        sqlInt(rs, "powerType"),
                        rs.getFloat("EffectBonusCoefficient1"),
                        rs.getFloat("EffectBonusCoefficient2"),
                        rs.getFloat("EffectBonusCoefficient3"),
                        rs.getFloat("EffectBonusCoefficientFromAP1"),
                        rs.getFloat("EffectBonusCoefficientFromAP2"),
                        rs.getFloat("EffectBonusCoefficientFromAP3"),
                        sqlInt(rs, "MaxLevel"), sqlInt(rs, "SpellLevel"), rs.getInt("EquippedItemClass")));
                spells.combo.note(id, sqlInt(rs, "AttributesEx"), rs.getFloat("EffectPointsPerComboPoint1"),
                        sqlLow32(rs, "SpellFamilyFlags"),
                        durationMax.getOrDefault(sqlInt(rs, "DurationIndex"), 0));
                spells.rules.noteChannel(id, sqlInt(rs, "AttributesEx"));
                spells.rules.noteDuration(id, sqlInt(rs, "DurationIndex"));
                spells.rules.scriptTargets.noteTargets(id, sqlInt(rs, "EffectImplicitTargetA1"),
                        sqlInt(rs, "EffectImplicitTargetA2"), sqlInt(rs, "EffectImplicitTargetA3"));
                spells.combo.noteTargets(id, sqlInt(rs, "EffectImplicitTargetA1"),
                        sqlInt(rs, "EffectImplicitTargetA2"), sqlInt(rs, "EffectImplicitTargetA3"));
                n++;
            }
            log.info("loaded {} spell_template rows", n);
            loadCategories(c, spells.categories);
            spells.rules.scriptTargets.load(c);
            spells.rules.load(c);
            spells.rules.destinations.load(c);
            spells.rules.npc.load(c, dataDir);
            spells.rules.watchers.load(c);
            spells.rules.equip.load(c);
            spells.rules.enchants.load(c);
            spells.rules.npc.eachCostPercent(spells.catalog::putCostPercent);
            spells.rules.immunity.load(c);
            spells.rules.resists.load(c);
            spells.rules.reflection.load(c);
            spells.rules.breaks.load(c);
            spells.rules.endings.load(c, spells);
            spells.rules.mounts.load(c);
            spells.rules.areas.load(c);
            spells.rules.interrupts.load(c);
            spells.rules.targets.load(c);
            spells.rules.exhaustion.load(c);
            spells.rules.area.load(c, radii(dataDir), spells.rules.ground, spells.rules.leaps,
                    spells.rules.scriptTargets);
            spells.rules.channels.load(c);
            spells.rules.auraTargets.load(c);
            spells.rules.threats.load(c);
            spells.rules.threatModifiers.load(c);
            spells.rules.healThreat.load(c);
            spells.reagents.load(c);
        } catch (Exception e) {
            log.warn("spell_template load failed: {}", e.getMessage());
        }
    }

    /**
     * Spell.dbc Category / CategoryRecoveryTime (shared cooldowns). Own query so an export
     * without these columns still loads every spell.
     */
    static void loadCategories(Connection c, SpellCategories into) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, Category, CategoryRecoveryTime FROM spell_template"
                     + " WHERE Category <> 0")) {
            while (rs.next()) {
                into.put(sqlInt(rs, "Id"), sqlInt(rs, "Category"), sqlInt(rs, "CategoryRecoveryTime"));
            }
        } catch (Exception e) {
            log.debug("spell_template category load skipped: {}", e.getMessage());
        }
    }

    /**
     * spell_template integer columns are unsigned. JDBC {@code getInt} throws on 2147483648
     * and aborts the whole catalog (Seal of the Crusader then casts as SPELL_FAILED_ERROR).
     * The low 32 bits are the value the rest of the engine already treats as a bit pattern.
     */
    static int sqlInt(ResultSet rs, String column) throws SQLException {
        return (int) rs.getLong(column);
    }

    private static final Set<Integer> CASTS_ANOTHER = Set.of(SpellEngine.EFFECT_TRIGGER_SPELL,
            SpellEngine.EFFECT_TRIGGER_SPELL_2, SpellEngine.EFFECT_TRIGGER_MISSILE, SpellEngine.EFFECT_FORCE_CAST,
            SpellEngine.EFFECT_FORCE_CAST_WITH_VALUE, SpellEngine.EFFECT_TRIGGER_SPELL_WITH_VALUE,
            SpellEngine.EFFECT_FEED_PET, SpellEngine.EFFECT_LEARN_SPELL);

    /** Effects that make an item: conjured water, everything a craftsman makes, the arrow that turns into another. */
    private static final Set<Integer> MAKES_ITEM = Set.of(SpellEngine.EFFECT_CREATE_ITEM,
            SpellEngine.EFFECT_SUMMON_CHANGE_ITEM);

    /**
     * EffectMiscValue. An effect that casts or teaches another spell keeps the id of that spell there, and one that makes an item
     * the entry of the item, just as the soul shard of Drain Soul.
     */
    static int misc(ResultSet rs, int effect) throws SQLException {
        int kind = sqlInt(rs, "Effect" + effect);
        boolean item = MAKES_ITEM.contains(kind) || kind == SpellEngine.EFFECT_APPLY_AURA
                && sqlInt(rs, "EffectApplyAuraName" + effect) == AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM;
        return sqlInt(rs, (CASTS_ANOTHER.contains(kind) ? "EffectTriggerSpell"
                : item ? "EffectItemType" : "EffectMiscValue") + effect);
    }

    /** First non-zero EffectTriggerSpell — Tame Beast 1515 stores 13481 on effect 2. */
    static int triggerSpell(ResultSet rs) throws SQLException {
        int t1 = sqlInt(rs, "EffectTriggerSpell1");
        if (t1 != 0) {
            return t1;
        }
        int t2 = sqlInt(rs, "EffectTriggerSpell2");
        return t2 != 0 ? t2 : sqlInt(rs, "EffectTriggerSpell3");
    }

    /** Low 32 bits. SpellFamilyFlags is a bigint; eviscerate's 0x20000 bit lives in that half. */
    static int sqlLow32(ResultSet rs, String column) throws SQLException {
        Object v = rs.getObject(column);
        if (v == null) {
            return 0;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        return (int) Long.parseUnsignedLong(v.toString());
    }

    /** EffectBasePoints is the minimum minus 1. Die sides widen the max. */
    static int points(int basePoints, int dieSides, boolean min) {
        int low = basePoints + 1;
        if (min || dieSides <= 1) {
            return low;
        }
        return basePoints + dieSides;
    }

    private static Map<Integer, Integer> castTimes(Path dataDir) {
        Map<Integer, Integer> m = new HashMap<>();
        m.put(1, 0);
        m.put(7, 10_000);
        m.put(16, 1500);
        loadIntDbc(dataDir, "SpellCastTimes.dbc", 1, m);
        return m;
    }

    private static Map<Integer, Integer> durations(Path dataDir) {
        Map<Integer, Integer> m = new HashMap<>();
        // SpellDuration.dbc Duration[0] (ms). Seeds when DataDir / DBC is absent.
        m.put(28, SpellEngine.DRAIN_LIFE_DURATION_MS);
        m.put(30, SpellEngine.FROST_ARMOR_DURATION_MS);
        m.put(18, 20_000);
        m.put(85, SpellEngine.FOOD_DURATION_MS);
        loadDurationDbc(dataDir, m);
        return m;
    }

    /** SpellDuration.dbc Duration[2]. Seeds cover combo finishers when the DBC is absent. */
    private static Map<Integer, Integer> durationMaxes(Path dataDir) {
        Map<Integer, Integer> m = new HashMap<>();
        m.put(185, 21_000);
        m.put(187, 5_000);
        m.put(553, 16_000);
        if (dataDir == null) {
            return m;
        }
        try {
            DbcFile f = DbcFile.load(dataDir.resolve("dbc").resolve("SpellDuration.dbc"));
            for (int[] row : f.records) {
                if (row.length > 3) {
                    int v = row[3];
                    m.put(row[0], v == -1 ? 0 : Math.abs(v));
                }
            }
        } catch (Exception ignored) {
            // DataDir without this file keeps the seed.
        }
        return m;
    }

    /** SpellDuration.dbc: col0 id, col1 Duration[0]; −1 = permanent → 0 ms in our model. */
    private static void loadDurationDbc(Path dataDir, Map<Integer, Integer> into) {
        if (dataDir == null) {
            return;
        }
        try {
            DbcFile f = DbcFile.load(dataDir.resolve("dbc").resolve("SpellDuration.dbc"));
            for (int[] row : f.records) {
                if (row.length > 1) {
                    int v = row[1];
                    into.put(row[0], v == -1 ? 0 : Math.abs(v));
                }
            }
        } catch (Exception ignored) {
            // DataDir without this file keeps the seed.
        }
    }

    private static void loadIntDbc(Path dataDir, String name, int column, Map<Integer, Integer> into) {
        if (dataDir == null) {
            return;
        }
        try {
            DbcFile f = DbcFile.load(dataDir.resolve("dbc").resolve(name));
            for (int[] row : f.records) {
                if (row.length > column) {
                    into.put(row[0], row[column]);
                }
            }
        } catch (Exception ignored) {
            // DataDir without this file keeps the seed.
        }
    }

    private static Map<Integer, Float> ranges(Path dataDir) {
        return floats(dataDir, "SpellRange.dbc", 2);
    }

    private static Map<Integer, Float> radii(Path dataDir) {
        return floats(dataDir, "SpellRadius.dbc", 1);
    }

    /** Column {@code column} of a DBC by its id. */
    private static Map<Integer, Float> floats(Path dataDir, String file, int column) {
        Map<Integer, Float> m = new HashMap<>();
        if (dataDir == null) {
            return m;
        }
        try {
            DbcFile f = DbcFile.load(dataDir.resolve("dbc").resolve(file));
            for (int[] row : f.records) {
                if (row.length > column) {
                    m.put(row[0], Float.intBitsToFloat(row[column]));
                }
            }
        } catch (Exception ignored) {
        }
        return m;
    }
}
