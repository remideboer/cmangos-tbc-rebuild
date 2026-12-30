package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SpellBook;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which auras end when a new one lands, and when the new one does not land because something stronger is there: one
 * aura, blessing and curse of each caster, one armor, one flask, one rank (Unit::RemoveNoStackAurasDueToAuraHolder).
 *
 * <p>Changes when: another rule decides what goes together.
 * <p>Works with: {@link SpellRules} (asks it at every new aura), {@link AuraPairs} (whether two effects go together),
 * {@link Judgement} (one seal at a time), {@link OneTarget} (one sheep at a time), {@link SpellBook} (ranks of one
 * spell).
 */
public final class AuraStacking {
    private static final Logger log = LoggerFactory.getLogger(AuraStacking.class);
    /** "A more powerful spell is already active". */
    static final int SPELL_FAILED_AURA_BOUNCED = 0x08;
    /** SpellGroupRule: one of each caster. Rule 1 is one on the unit. */
    private static final int UNIQUE_PER_CASTER = 2;
    private static final int WELL_FED = 3;
    /** The seals of a paladin: spell_group has them too, but without 31801 (Vengeance) and 38008 (Blood). */
    private static final int SEALS = 64;
    /** For a database from before spell_group. */
    private static final String BUNDLED = "/spell-groups.txt";

    /** {@code mask} has a bit for each group of the spell; the first group gives the rule. */
    private record Groups(long mask, int rule) {
        private Groups with(int group, int otherRule) {
            return new Groups(mask | bit(group), rule == 0 ? otherRule : rule);
        }

        private static long bit(int group) {
            return 1L << group - 1;
        }
    }

    private record Rank(int first, int number) {
    }

    private enum Outcome {
        BOTH, REPLACES, BOUNCES
    }

    public final AuraPairs pairs;
    private final Map<Integer, Groups> groups = new HashMap<>();
    private final Map<Integer, Rank> ranks = new HashMap<>();

    AuraStacking(AuraTargets targets) {
        pairs = new AuraPairs(targets);
        bundled();
        seals();
    }

    private void seals() {
        Judgement.seals().forEach(seal -> putGroup(SEALS, 1, seal));
    }

    public void putGroup(int group, int rule, int spell) {
        groups.merge(spell, new Groups(Groups.bit(group), rule), (held, more) -> held.with(group, rule));
    }

    /** The first rank of {@code spell}, or itself. */
    int firstRank(int spell) {
        Rank rank = ranks.get(spell);
        return rank == null ? spell : rank.first();
    }

    public void putRank(int spell, int first, int number) {
        ranks.put(spell, new Rank(first, number));
    }

    /** True when {@code sp} does not land on {@code target}; else what cannot stay next to it ends. */
    boolean stops(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (target.hasAura(sp.id())) {
            return false;
        }
        List<Integer> ending = new ArrayList<>();
        for (Unit.Aura held : target.auras) {
            Outcome outcome = meet(e, caster, target, sp, held);
            if (outcome == Outcome.BOUNCES) {
                return true;
            }
            if (outcome == Outcome.REPLACES) {
                ending.add(held.spellId());
            }
        }
        ending.forEach(spell -> OneTarget.drop(e, target, spell));
        return false;
    }

    /** For a caster that hands out buffs by itself: the spell lands and only takes the place of something weaker. */
    public boolean improves(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        for (Unit.Aura held : target.auras) {
            Outcome outcome = meet(e, caster, target, sp, held);
            if (outcome == Outcome.BOUNCES || outcome == Outcome.REPLACES && !later(e, held.spellId(), sp.id())
                    && !stronger(amounts(e, caster, sp.id()), worn(e, target, held.spellId()))) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code unit} has the buff of a meal. */
    public boolean fed(Unit unit) {
        return unit.auras.stream().map(a -> groups.get(a.spellId()))
                .anyMatch(g -> g != null && (g.mask & Groups.bit(WELL_FED)) != 0);
    }

    public boolean passive(int spell) {
        return pairs.passive(spell);
    }

    /** Spell::CheckCast of an aura for one other unit. 0 when the cast may go on. */
    int castError(SpellEngine e, Player caster, Unit target, int spell) {
        if (target == null || target == caster || !pairs.canBounce(spell)) {
            return 0;
        }
        for (Unit.Aura held : target.auras) {
            int other = held.spellId();
            boolean own = held.casterGuid() == caster.guid;
            if (own && other == spell || pairs.together(spell, other, own, related(e, spell, other), null)) {
                continue;
            }
            if (later(e, spell, other) || stronger(worn(e, target, other), amounts(e, caster, spell))) {
                return SPELL_FAILED_AURA_BOUNCED;
            }
        }
        return 0;
    }

    private Outcome meet(SpellEngine e, Unit caster, Unit target, SpellInfo sp, Unit.Aura held) {
        int spell = sp.id();
        int other = held.spellId();
        boolean own = held.casterGuid() == (caster == null ? 0 : caster.guid);
        boolean related = related(e, spell, other);
        boolean party = sp.effect() == SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY;
        if (spell == other || pairs.passive(other) && (!own && !party || !related) || pairs.triggers(spell, other)) {
            return Outcome.BOTH;
        }
        Groups mine = groups.get(spell);
        Groups its = groups.get(other);
        boolean grouped = mine != null && its != null && (mine.mask & its.mask) != 0;
        boolean stackable = foodNextToOther(mine, its) || pairs.together(spell, other, own, related, target);
        boolean ofCaster = grouped ? mine.rule == UNIQUE_PER_CASTER : own && related;
        boolean unique = grouped || ofCaster;
        if (stackable && (!unique || !own && ofCaster)) {
            return Outcome.BOTH;
        }
        // The copy of a party aura gives way to one that is as good, or two paladins would take turns.
        boolean copy = party && target != caster;
        if (copy || !pairs.onlyAround(spell) && !pairs.onlyAround(other)) {
            List<SpellInfo> fresh = amounts(e, caster, spell);
            List<SpellInfo> worn = worn(e, target, other);
            if (later(e, spell, other) || stronger(worn, fresh) || copy && !own && !stronger(fresh, worn)) {
                return Outcome.BOUNCES;
            }
        }
        return Outcome.REPLACES;
    }

    /** A meal lets every other buff be, also one of the same stat. */
    private static boolean foodNextToOther(Groups mine, Groups its) {
        long food = Groups.bit(WELL_FED);
        return mine != null && its != null && (mine.mask & food) != 0 && (its.mask & food) == 0;
    }

    private boolean related(SpellEngine e, int spell, int other) {
        return later(e, spell, other) || later(e, other, spell);
    }

    /** {@code higher} is a later rank of {@code lower}. */
    private boolean later(SpellEngine e, int lower, int higher) {
        Rank low = ranks.get(lower);
        Rank high = ranks.get(higher);
        if (low != null && high != null) {
            return low.first == high.first && high.number > low.number;
        }
        SkillLineAbility catalog = e.wiring().skillLineAbilities();
        return catalog != null && SpellBook.isLaterRank(catalog, lower, higher);
    }

    /** IsSimilarExistingAuraStronger: an effect of {@code one} beats the same effect of {@code two}. */
    private static boolean stronger(List<SpellInfo> one, List<SpellInfo> two) {
        List<SpellInfo> left = new ArrayList<>(two);
        for (SpellInfo x : one) {
            for (SpellInfo y : left) {
                if (x.effect() == y.effect() && x.aura() == y.aura()) {
                    if (beats(amount(x), amount(y))) {
                        return true;
                    }
                    left.remove(y);
                    break;
                }
            }
        }
        return false;
    }

    private static boolean beats(int one, int two) {
        return one < 0 && two < 0 ? one < two : one > two;
    }

    private static int amount(SpellInfo sp) {
        return (sp.minDmg() + sp.maxDmg()) / 2;
    }

    private static List<SpellInfo> amounts(SpellEngine e, Unit caster, int spell) {
        List<SpellInfo> found = new ArrayList<>();
        List<SpellInfo> extras = e.catalog.extraEffectsOf(spell);
        for (int i = 0; i <= (extras == null ? 0 : extras.size()); i++) {
            SpellInfo sp = i == 0 ? e.catalog.info(spell) : extras.get(i - 1);
            if (sp != null && sp.aura() != 0) {
                found.add(caster == null ? sp : SpellMods.valued(e, caster, sp, i));
            }
        }
        return found;
    }

    /** One application of what the unit wears. */
    private static List<SpellInfo> worn(SpellEngine e, Unit target, int spell) {
        List<SpellInfo> held = target.applied.of(spell);
        return held == null ? amounts(e, null, spell) : held.stream().distinct().toList();
    }

    void load(Connection c) {
        pairs.load(c);
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT spell_id, first_spell, `rank` FROM spell_chain")) {
            while (rs.next()) {
                putRank(rs.getInt(1), rs.getInt(2), rs.getInt(3));
            }
        } catch (Exception e) {
            log.warn("ranks for auras not loaded: {}", e.getMessage());
        }
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT s.Id, g.Rule, s.SpellId FROM spell_group_spell s JOIN spell_group g ON g.Id = s.Id ORDER BY s.Id")) {
            Map<Integer, Groups> own = new HashMap<>(groups);
            groups.clear();
            while (rs.next()) {
                putGroup(rs.getInt(1), rs.getInt(2), rs.getInt(3));
            }
            if (groups.isEmpty()) {
                groups.putAll(own);
            }
            seals();
        } catch (Exception e) {
            log.info("no spell_group in this database, using the bundled groups: {}", e.getMessage());
        }
    }

    private void bundled() {
        try (InputStream in = AuraStacking.class.getResourceAsStream(BUNDLED);
             BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            lines.lines().filter(line -> !line.startsWith("#")).map(line -> line.split(";")).forEach(part -> {
                for (String spell : part[3].split(" ")) {
                    putGroup(Integer.parseInt(part[0]), Integer.parseInt(part[1]), Integer.parseInt(spell));
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
