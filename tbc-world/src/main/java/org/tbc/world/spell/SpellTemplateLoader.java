package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.SpellEffect;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Path;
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

    public static void load(GameData data, Path dataDir, SpellEngine spells) {
        if (data.spells().isEmpty()) {
            return;
        }
        loadCatalog(data, dataDir, spells);
        AffectedSpells affected = new AffectedSpells(data);
        SpellRules rules = spells.rules;
        rules.scriptTargets.load(data.tables());
        rules.load(data, affected);
        rules.destinations.load(data.tables());
        rules.npc.load(data.spells(), dataDir);
        rules.watchers.load(data.spells(), affected);
        rules.equip.load(data.spells());
        rules.enchants.load(data);
        rules.npc.eachCostPercent(spells.catalog::putCostPercent);
        rules.immunity.load(data);
        rules.resists.load(data.spells());
        rules.reflection.load(data.spells());
        rules.breaks.load(data.spells());
        rules.endings.load(data.spells(), spells);
        rules.mounts.load(data);
        rules.areas.load(data);
        rules.interrupts.load(data.spells());
        rules.targets.load(data.spells());
        rules.exhaustion.load(data.spells());
        rules.area.load(data, radii(dataDir), rules.ground, rules.leaps, rules.scriptTargets);
        rules.channels.load(data.spells());
        rules.auraTargets.load(data.spells());
        rules.threats.load(data);
        rules.threatModifiers.load(data.spells(), affected);
        rules.healThreat.load(data.spells());
        spells.reagents.load(data.spells());
    }

    private static void loadCatalog(GameData data, Path dataDir, SpellEngine spells) {
        Map<Integer, Integer> castMs = castTimes(dataDir);
        Map<Integer, Integer> durationMs = durations(dataDir);
        Map<Integer, Integer> durationMax = durationMaxes(dataDir);
        Map<Integer, Float> range = ranges(dataDir);
        for (SpellTemplate s : data.spells()) {
            SpellTemplate.Casting casting = s.casting();
            SpellLosRules.put(s.id(), s.attributes().ex2());
            spells.catalog.putTemplate(row(s, range.getOrDefault(casting.range(), 0f),
                    castMs.getOrDefault(casting.time(), 0), durationMs.getOrDefault(casting.duration(), 0)));
            int[] targets = s.each(SpellEffect::targetA);
            spells.combo.note(s.id(), s.attributes().ex(), s.effect(0).perComboPoint(), (int) s.family().flags(),
                    durationMax.getOrDefault(casting.duration(), 0));
            spells.combo.noteTargets(s.id(), targets[0], targets[1], targets[2]);
            spells.rules.noteChannel(s.id(), s.attributes().ex());
            spells.rules.noteDuration(s.id(), casting.duration());
            spells.rules.scriptTargets.noteTargets(s.id(), targets[0], targets[1], targets[2]);
            if (casting.category() != 0) {
                spells.categories.put(s.id(), casting.category(), casting.categoryCooldownMs());
            }
        }
        log.info("loaded {} spells", data.spells().size());
    }

    private static SpellTemplateRow row(SpellTemplate s, float range, int castMs, int durationMs) {
        SpellEffect one = s.effect(0);
        SpellEffect two = s.effect(1);
        SpellEffect three = s.effect(2);
        return new SpellTemplateRow(s.id(), one.kind(), one.aura(), s.schools(), s.cost().amount(), low(one), high(one),
                range, castMs, s.casting().globalCooldownMs(), s.casting().cooldownMs(), durationMs,
                two.kind(), two.aura(), low(two), high(two), three.kind(), three.aura(), low(three), high(three),
                s.proc().flags(), triggerSpell(s), misc(one), misc(two), misc(three),
                one.periodMs(), two.periodMs(), three.periodMs(), s.cost().power(),
                one.ofSpellPower(), two.ofSpellPower(), three.ofSpellPower(),
                one.ofAttackPower(), two.ofAttackPower(), three.ofAttackPower(),
                s.levels().max(), s.levels().spell(), s.gear().itemClass());
    }

    private static int low(SpellEffect e) {
        return points(e.basePoints(), e.dieSides(), true);
    }

    private static int high(SpellEffect e) {
        return points(e.basePoints(), e.dieSides(), false);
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
    static int misc(SpellEffect e) {
        boolean item = MAKES_ITEM.contains(e.kind()) || e.kind() == SpellEngine.EFFECT_APPLY_AURA
                && e.aura() == AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM;
        return CASTS_ANOTHER.contains(e.kind()) ? e.trigger() : item ? e.item() : e.misc();
    }

    /** First non-zero EffectTriggerSpell — Tame Beast 1515 stores 13481 on effect 2. */
    static int triggerSpell(SpellTemplate s) {
        return s.effects().stream().mapToInt(SpellEffect::trigger).filter(t -> t != 0).findFirst().orElse(0);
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
