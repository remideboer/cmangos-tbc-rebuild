package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.AuraStates;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/**
 * Talents, buffs and gear that watch some spells of their owner. SPELL_AURA_ADD_TARGET_TRIGGER casts a second spell on
 * whoever the first one hit (Spell::ProcSpellAuraTriggers); SPELL_AURA_OVERRIDE_CLASS_SCRIPTS only has a number, and
 * the server knows what it stands for (the class scripts of CMaNGOS).
 *
 * <p>Changes when: a talent of this kind is added or corrected.
 * <p>Works with: {@link SpellRules} (calls it at a cast and at a hit), {@link TriggeredSpells} (casts the second
 * spell), {@link SpellMods} (which spells are watched), {@link Forms} (talents about forms), {@link ProcRules} (its
 * chance).
 */
public final class SpellWatchers {
    private static final Logger log = LoggerFactory.getLogger(SpellWatchers.class);
    private static final int TRIGGERS = AuraEngine.SPELL_AURA_ADD_TARGET_TRIGGER;
    private static final int SCRIPTS = AuraEngine.SPELL_AURA_OVERRIDE_CLASS_SCRIPTS;
    private static final int ATTR_PASSIVE = 0x40;
    private static final int EFFECTS = 3;
    private static final int FROST = 0x10;
    private static final int WARLOCK = 5;
    private static final int DRUID = 7;
    private static final int PRIEST = 6;
    private static final int SHAMAN = 11;

    /** Improved Sprint has no effect of its own: only the script knows that it frees the rogue. */
    private static final int BREAK_FREE = 30918;
    private static final int ICE_LANCE = 30455;
    private static final int ICE_LANCE_ON_FROZEN = 3;
    private static final int MARK_RANGED = 1;
    private static final int MARK_MELEE = 2;
    private static final long AFFLICTIONS = 0x0000871B804CC41AL;
    private static final long MOONFIRE_OR_SWARM = 0x200002L;
    private static final int STARFIRE_BONUS = 5481;
    private static final long POWER_WORD_SHIELD = 0x1L;
    private static final int REFLECTED = 33619;
    private static final Set<Integer> REFLECTIVE_SHIELD = Set.of(5061, 5062, 5063, 5064, 5065);
    private static final int HEALING_WAY = 29203;
    private static final long HEALING_WAVE = 0x40L;

    /** Shatter: more chance of a critical hit on somebody who is frozen. */
    private static final Map<Integer, Integer> SHATTER = Map.of(849, 10, 910, 20, 911, 30, 912, 40, 913, 50);
    private static final Set<Integer> MOLTEN_FURY = Set.of(4919, 4920);
    private static final Set<Integer> DIRTY_DEEDS = Set.of(6427, 6428, 6579, 6580);
    private static final Set<Integer> SOUL_SIPHON = Set.of(4992, 4993);
    private static final Set<Integer> IMPROVED_MARK = Set.of(5236, 5237, 5238, 5239, 5240);
    /** Improved Blizzard, and the Cyclone set: they answer every hit of the spells they watch. */
    private static final Map<Integer, Integer> CASTS = Map.of(836, 12484, 988, 12485, 989, 12486, 5634, 38430);
    /** Librams, idols, totems and sets with more spell power for some spells, and those spells where no table has them. */
    private static final Map<Integer, Long> POWER = Map.of(3736, 0x80L, 4415, 0x10L, 4418, 0x90100000L, 4554, 0x3L,
            4555, 0x2L, 4953, 0x10L, 5142, 0x3L, 5147, 0x20L, 5148, 0x4L, 6008, 0x3L);
    private static final Map<Integer, Long> WATCHED = Map.of(STARFIRE_BONUS, 0x4L, 5634, 0x1000000000L);

    /**
     * {@code what} is the spell to cast or the number of the script; {@code perCombo} is added for each combo point, and
     * {@code mask} has the family flags of the spells it watches.
     */
    public record Effect(int aura, int what, int amount, float perCombo, long mask) {
    }

    /** {@code line} and {@code rank} as in {@link ProcRules.Rule}. */
    public record Row(int id, String line, int rank, int family, boolean passive, List<Effect> effects) {
    }

    private final SpellRules rules;
    private final Map<Integer, Row> rows = new HashMap<>();

    SpellWatchers(SpellRules rules) {
        this.rules = rules;
    }

    public void put(Row row) {
        rows.put(row.id(), row);
    }

    /** Auras, the best rank of each talent, and the worn items. */
    private List<Row> of(Unit unit) {
        Player p = ThreatModifiers.characterOf(unit);
        if (p == null || rows.isEmpty()) {
            return List.of();
        }
        List<Row> all = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        p.auras.forEach(a -> add(all, seen, a.spellId()));
        Map<String, Row> talents = new TreeMap<>();
        for (int spell : p.spells) {
            Row row = rows.get(spell);
            if (row != null && row.passive() && !seen.contains(spell)) {
                talents.merge(row.line(), row, (a, b) -> a.rank() > b.rank() ? a : b);
            }
        }
        all.addAll(talents.values());
        p.gear.spells.forEach(spell -> add(all, seen, spell));
        return all;
    }

    private void add(List<Row> all, Set<Integer> seen, int spell) {
        if (rows.containsKey(spell) && seen.add(spell)) {
            all.add(rows.get(spell));
        }
    }

    private boolean watches(Row row, Effect effect, int aura, SpellInfo sp) {
        SpellRules.Row spell = rules.of(sp.id());
        return effect.aura() == aura && row.family() == spell.family() && (effect.mask() & spell.familyFlags()) != 0;
    }

    /** {@code sp} landed on {@code target}. Combo points still count: they are taken after the cast. */
    void landed(SpellEngine e, Player caster, GameMap map, Unit target, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        for (Row row : of(caster)) {
            for (Effect effect : row.effects()) {
                boolean script = watches(row, effect, SCRIPTS, sp) && CASTS.containsKey(effect.what());
                if (!target.alive() || !script && !watches(row, effect, TRIGGERS, sp)) {
                    continue;
                }
                float chance = script ? 100f : effect.amount() + effect.perCombo() * caster.combo.comboPoints();
                SpellInfo second = e.catalog.info(script ? CASTS.get(effect.what()) : effect.what());
                if (second == null || rules.auraTargets.harmful(second.id()) && rules.friendly(caster, target)
                        || chance < 100f && e.missRoll.getAsDouble() * 100 >= chance) {
                    continue;
                }
                if (second.id() == BREAK_FREE) {
                    Forms.slipAway(e, caster, send);
                }
                rules.enchants.spread(e, caster, map, target, second, nowMs, send);
            }
        }
    }

    /** Percent points of critical chance against this victim. */
    float crit(SpellEngine e, Unit caster, Unit victim, SpellInfo sp) {
        float more = 0f;
        for (Row row : of(caster)) {
            for (Effect effect : row.effects()) {
                if (watches(row, effect, SCRIPTS, sp) && SHATTER.containsKey(effect.what()) && frozen(e, victim)) {
                    more += SHATTER.get(effect.what());
                }
            }
        }
        return more;
    }

    /** {@code amount} of damage with what depends on the state of the victim. */
    int damage(SpellEngine e, Unit caster, Unit victim, SpellInfo sp, int amount) {
        double total = sp.id() == ICE_LANCE && frozen(e, victim) ? amount * ICE_LANCE_ON_FROZEN : amount;
        for (Row row : of(caster)) {
            for (Effect effect : row.effects()) {
                if (watches(row, effect, SCRIPTS, sp)) {
                    total *= (100 + percent(row, effect, victim)) / 100.0;
                }
            }
        }
        return (int) total;
    }

    private int percent(Row row, Effect effect, Unit victim) {
        int script = effect.what();
        if (MOLTEN_FURY.contains(script)) {
            return victim.states.hasAuraState(AuraStates.AURA_STATE_HEALTHLESS_20_PERCENT) ? effect.amount() : 0;
        }
        if (DIRTY_DEEDS.contains(script)) {
            // Its first effect takes energy off the price of openers, and has the same number with a minus.
            return victim.states.hasAuraState(AuraStates.AURA_STATE_HEALTHLESS_35_PERCENT) ? -row.effects().get(0).amount() : 0;
        }
        if (SOUL_SIPHON.contains(script)) {
            int afflictions = victim.auras.stream().filter(a -> of(a.spellId(), WARLOCK, AFFLICTIONS))
                    .mapToInt(a -> Math.max(1, a.stacks())).sum();
            return Math.min(effect.amount(), afflictions * row.effects().get(0).amount());
        }
        return script == STARFIRE_BONUS && victim.auras.stream().anyMatch(a -> of(a.spellId(), DRUID, MOONFIRE_OR_SWARM))
                ? effect.amount() : 0;
    }

    private boolean of(int spell, int family, long flags) {
        SpellRules.Row row = rules.of(spell);
        return row.family() == family && (row.familyFlags() & flags) != 0;
    }

    /** Spell damage or healing that counts for {@code sp} alone, on top of the sheet. */
    int power(Unit caster, SpellInfo sp) {
        int more = 0;
        for (Row row : of(caster)) {
            for (Effect effect : row.effects()) {
                if (POWER.containsKey(effect.what()) && watches(row, effect, SCRIPTS, sp)) {
                    more += effect.amount();
                }
            }
        }
        return more;
    }

    /** Improved Hunter's Mark: a part of the ranged attack power also counts in melee. And the wards of a mage. */
    SpellInfo marked(SpellEngine e, Unit caster, SpellInfo sp, int index) {
        if (index != MARK_MELEE || !HuntersMarks.is(rules, sp.id())) {
            return ScriptedAmounts.ofCaster(caster, ClassTalents.ward(e, caster, sp), index);
        }
        for (Row row : of(caster)) {
            for (Effect effect : row.effects()) {
                if (effect.aura() == SCRIPTS && IMPROVED_MARK.contains(effect.what())) {
                    SpellInfo ranged = e.catalog.extraEffectsOf(sp.id()).get(MARK_RANGED - 1);
                    return TriggeredSpells.exactly(sp, TriggeredSpells.worth(ranged) * effect.amount() / 100);
                }
            }
        }
        return sp;
    }

    /** Reflective Shield: whoever strikes a Power Word: Shield gets a part of what it took. */
    void shielded(SpellEngine e, GameMap map, Procs.Blow blow, long nowMs) {
        if (!(blow.to() instanceof Player owner) || (blow.ex() & ProcRules.ABSORB) == 0) {
            return;
        }
        int took = owner.soaked.entrySet().stream().filter(s -> of(s.getKey(), PRIEST, POWER_WORD_SHIELD))
                .mapToInt(Map.Entry::getValue).sum();
        for (Row row : of(owner)) {
            for (Effect effect : row.effects()) {
                int back = took * effect.amount() / 100;
                if (effect.aura() == SCRIPTS && REFLECTIVE_SHIELD.contains(effect.what()) && back > 0) {
                    Procs.cast(e, map, new ProcTriggers.Cast(REFLECTED, back, false), owner, blow.from(), nowMs);
                }
            }
        }
    }

    /** Healing Way: what a stack on the target adds to Healing Wave. */
    int healing(SpellEngine e, Unit target, SpellInfo sp, int amount) {
        SpellInfo way = e.catalog.info(HEALING_WAY);
        return way == null || !of(sp.id(), SHAMAN, HEALING_WAVE) || !target.hasAura(HEALING_WAY) ? amount
                : amount * (100 + TriggeredSpells.worth(way) * WeaponEnchants.stacks(target, HEALING_WAY)) / 100;
    }

    /** AURA_STATE_FROZEN: a stun or root of the frost school, such as Frost Nova. */
    static boolean frozen(SpellEngine e, Unit unit) {
        return unit.auras.stream().anyMatch(a -> {
            SpellInfo first = e.catalog.info(a.spellId());
            return first != null && (first.school() & FROST) != 0
                    && (Forms.gives(e, a, AuraEngine.SPELL_AURA_MOD_ROOT) || Forms.gives(e, a, AuraEngine.SPELL_AURA_MOD_STUN));
        });
    }

    void load(Connection c) {
        Map<String, Long> affects = SpellMods.affects(c);
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM spell_template WHERE EffectApplyAuraName1 IN (109, 112) "
                     + "OR EffectApplyAuraName2 IN (109, 112) OR EffectApplyAuraName3 IN (109, 112)")) {
            while (rs.next()) {
                put(read(rs, affects));
            }
        } catch (Exception e) {
            log.warn("talents that watch spells not loaded, such as Improved Scorch and Shatter: {}", e.getMessage());
        }
    }

    private static Row read(ResultSet rs, Map<String, Long> affects) throws SQLException {
        int id = rs.getInt("Id");
        List<Effect> effects = new ArrayList<>();
        for (int i = 0; i < EFFECTS; i++) {
            int aura = rs.getInt("EffectApplyAuraName" + (i + 1));
            int what = rs.getInt((aura == TRIGGERS ? "EffectTriggerSpell" : "EffectMiscValue") + (i + 1));
            long mask = SpellMods.mask(rs, affects, i);
            effects.add(new Effect(aura, what, SpellTemplateLoader.sqlInt(rs, "EffectBasePoints" + (i + 1))
                    + SpellTemplateLoader.sqlInt(rs, "EffectBaseDice" + (i + 1)),
                    rs.getFloat("EffectPointsPerComboPoint" + (i + 1)),
                    mask != 0 || aura != SCRIPTS ? mask : POWER.getOrDefault(what, WATCHED.getOrDefault(what, 0L))));
        }
        return new Row(id, rs.getString("SpellName") + ":" + rs.getInt("SpellFamilyName"),
                ProcRules.rank(rs.getString("Rank1")), rs.getInt("SpellFamilyName"),
                (SpellTemplateLoader.sqlInt(rs, "Attributes") & ATTR_PASSIVE) != 0, List.copyOf(effects));
    }
}
