package org.tbc.world.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What talents, buffs and items change about the spells of one player: a list of additions and percentages per
 * property, and the sum of them (CMaNGOS Player::ApplySpellMod).
 *
 * <p>Changes when: a property of a spell can be changed that is not in the list yet.
 * <p>Works with: {@link SpellMods} (knows which spells a modifier covers), {@link AuraEngine} (puts modifiers in and
 * takes them out).
 */
public final class SpellModifiers {
    public static final int SPELLMOD_DAMAGE = 0;
    public static final int SPELLMOD_DURATION = 1;
    public static final int SPELLMOD_EFFECT1 = 3;
    public static final int SPELLMOD_CHARGES = 4;
    public static final int SPELLMOD_RANGE = 5;
    public static final int SPELLMOD_RADIUS = 6;
    public static final int SPELLMOD_CRITICAL_CHANCE = 7;
    public static final int SPELLMOD_ALL_EFFECTS = 8;
    public static final int SPELLMOD_NOT_LOSE_CASTING_TIME = 9;
    public static final int SPELLMOD_CASTING_TIME = 10;
    public static final int SPELLMOD_COOLDOWN = 11;
    public static final int SPELLMOD_EFFECT2 = 12;
    public static final int SPELLMOD_COST = 14;
    public static final int SPELLMOD_CRIT_DAMAGE_BONUS = 15;
    public static final int SPELLMOD_RESIST_MISS_CHANCE = 16;
    public static final int SPELLMOD_JUMP_TARGETS = 17;
    public static final int SPELLMOD_CHANCE_OF_SUCCESS = 18;
    public static final int SPELLMOD_ACTIVATION_TIME = 19;
    public static final int SPELLMOD_EFFECT_PAST_FIRST = 20;
    public static final int SPELLMOD_DOT = 22;
    public static final int SPELLMOD_EFFECT3 = 23;
    public static final int SPELLMOD_SPELL_BONUS_DAMAGE = 24;
    public static final int SPELLMOD_MULTIPLE_VALUE = 27;
    public static final int SPELLMOD_RESIST_DISPEL_CHANCE = 28;
    public static final int MAX_SPELLMOD = 32;
    /** SPELL_AURA_ADD_FLAT_MODIFIER. */
    public static final int SPELLMOD_FLAT = 107;
    /** SPELL_AURA_ADD_PCT_MODIFIER. */
    public static final int SPELLMOD_PCT = 108;
    /** For an engine without spell_affect: every spell. */
    public static final long AFFECT_ALL = -1L;
    private static final int FAMILY_BITS = 64;
    /** A spell of ten seconds or more stays as slow under Presence of Mind. */
    private static final int TOO_LONG_TO_SKIP_MS = 10_000;

    /** {@code mask}: the SpellFamilyFlags it covers, within the class family of {@code spellId}. */
    public record SpellModifier(int op, int type, int value, int spellId, long mask) {}

    /** Which spells a modifier covers. */
    interface Scope {
        long mask(int spellId);

        boolean covers(SpellModifier mod, int spellId);
    }

    private static final Scope EVERYTHING = new Scope() {
        @Override
        public long mask(int spellId) {
            return AFFECT_ALL;
        }

        @Override
        public boolean covers(SpellModifier mod, int spellId) {
            return mod.mask() != 0;
        }
    };

    /** One number the client keeps: a kind of change for one bit of the family flags. */
    record Shown(int type, int bit, int op) implements Comparable<Shown> {
        @Override
        public int compareTo(Shown o) {
            int byType = Integer.compare(type, o.type);
            int byBit = byType != 0 ? byType : Integer.compare(bit, o.bit);
            return byBit != 0 ? byBit : Integer.compare(op, o.op);
        }
    }

    @SuppressWarnings("unchecked")
    private final List<SpellModifier>[] byOp = new List[MAX_SPELLMOD];
    private Scope scope = EVERYTHING;
    private boolean changed;
    private Map<Shown, Integer> shown = new TreeMap<>();

    public SpellModifiers() {
        for (int i = 0; i < MAX_SPELLMOD; i++) {
            byOp[i] = new ArrayList<>();
        }
    }

    /** What the next {@link #add} covers. */
    void scope(Scope by) {
        scope = by;
    }

    public void add(SpellModifier mod, boolean apply) {
        if (mod == null || mod.op() < 0 || mod.op() >= MAX_SPELLMOD) {
            return;
        }
        changed = true;
        if (apply) {
            byOp[mod.op()].add(new SpellModifier(mod.op(), mod.type(), mod.value(), mod.spellId(),
                    mod.mask() & scope.mask(mod.spellId())));
        } else {
            // One application: the other stacks of Arcane Blast hold on.
            byOp[mod.op()].stream().filter(m -> m.spellId() == mod.spellId() && m.type() == mod.type()
                    && m.value() == mod.value()).findFirst().ifPresent(byOp[mod.op()]::remove);
        }
    }

    public boolean has(int op, int spellId) {
        return op >= 0 && op < MAX_SPELLMOD && byOp[op].stream().anyMatch(m -> m.spellId() == spellId);
    }

    /** Some change of the aura {@code aura} covers {@code spellId}. */
    boolean uses(int aura, int spellId) {
        for (List<SpellModifier> mods : byOp) {
            if (mods.stream().anyMatch(m -> m.spellId() == aura && scope.covers(m, spellId))) {
                return true;
            }
        }
        return false;
    }

    /** CMaNGOS Player::ApplySpellMod — {@code (base + flat) * pct / 100}. */
    public int apply(int spellId, int op, int baseValue) {
        return (int) apply(spellId, op, (double) baseValue);
    }

    double apply(int spellId, int op, double baseValue) {
        if (op < 0 || op >= MAX_SPELLMOD) {
            return baseValue;
        }
        int percent = 100;
        int flat = 0;
        for (SpellModifier mod : byOp[op]) {
            if (!scope.covers(mod, spellId)) {
                continue;
            }
            if (mod.type() == SPELLMOD_FLAT) {
                flat += mod.value();
            } else if (op != SPELLMOD_CASTING_TIME || baseValue < TOO_LONG_TO_SKIP_MS || mod.value() > -100) {
                percent += mod.value();
            }
        }
        return flat == 0 && percent == 100 ? baseValue : (baseValue + flat) * Math.max(0, percent) / 100;
    }

    /**
     * Player::AddSpellMod: what the client has to know since the last call. It works out cast bars, costs, tooltips and
     * its own cooldowns with these numbers. {@code own} is true for an aura of the class that the client sees.
     */
    Map<Shown, Integer> news(java.util.function.IntPredicate own) {
        if (!changed) {
            return Map.of();
        }
        changed = false;
        Map<Shown, Integer> now = new TreeMap<>();
        for (List<SpellModifier> mods : byOp) {
            for (SpellModifier mod : mods) {
                for (int bit = 0; own.test(mod.spellId()) && bit < FAMILY_BITS; bit++) {
                    if ((mod.mask() & 1L << bit) != 0) {
                        now.merge(new Shown(mod.type(), bit, mod.op()), mod.value(), Integer::sum);
                    }
                }
            }
        }
        Map<Shown, Integer> news = new TreeMap<>(now);
        news.entrySet().removeIf(e -> e.getValue().equals(shown.getOrDefault(e.getKey(), 0)));
        shown.keySet().stream().filter(k -> !now.containsKey(k)).forEach(k -> news.put(k, 0));
        shown = now;
        return news;
    }
}
