package org.tbc.world.spell;

import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;

/**
 * The aura effects whose modifiers hold on one unit, per spell. A holder can carry fewer effects than the spell has
 * (another effect went to the caster, or the unit is immune to it), and a stacking spell carries one more per
 * application. Whatever was put on is what comes off again.
 *
 * <p>Changes when: it changes what has to be remembered to take an aura off exactly as it was put on.
 * <p>Works with: {@code Unit} (holds one), {@link AuraModifiers} (puts on and takes off), {@code AuraPersist} (saves
 * it at logout), {@link ScaledFields} (fields under a percentage).
 */
public final class AppliedAuras {
    /** {@code index} is the place of the effect in the spell: 0, 1 or 2. */
    private record Held(int index, SpellInfo effect, int began) {
    }

    private static final int EFFECTS = 3;

    private final Map<Integer, List<Held>> bySpell = new HashMap<>();
    private final Map<Integer, Integer> given = new HashMap<>();
    /** What the roll and the spell damage or healing of the caster added to a tick, fixed when the aura landed. */
    private final Map<SpellInfo, Integer> tickBonus = new HashMap<>();
    /** Fields that level, gear, flat and percentage auras all write: stats, armor, resistances, pools, block. */
    public final ScaledFields scaled = new ScaledFields();

    /**
     * What an aura was worth when its owner logged out: {@code mask} has a bit for each effect that held, and
     * {@code values} their amounts, for a tick with the part of the caster in it.
     */
    public record Saved(int stacks, int mask, int... values) {
        boolean has(int index) {
            return (mask & 1 << index) != 0;
        }

        int value(int index) {
            return values[index];
        }
    }

    private final Map<Integer, Saved> saved = new HashMap<>();

    public void remember(int spell, Saved worth) {
        saved.put(spell, worth);
    }

    /** The login is done. */
    void restored() {
        saved.clear();
    }

    Saved saved(int spell) {
        return saved.get(spell);
    }

    /**
     * What to keep of {@code spell} for the next login; null for an aura without effects that hold. {@code left} says
     * how much of a shield is left, and -1 for anything else.
     */
    public Saved worth(int spell, int stacks, ToIntFunction<SpellInfo> left) {
        List<Held> held = bySpell.get(spell);
        if (held == null || held.isEmpty()) {
            return saved.get(spell);
        }
        int mask = 0;
        int[] values = new int[EFFECTS];
        for (Held h : held) {
            mask |= 1 << h.index();
            int rest = left.applyAsInt(h.effect());
            values[h.index()] = rest >= 0 ? rest : tick(h.effect());
        }
        return new Saved(stacks, mask, values);
    }

    /** CastCustomSpell: the amount a script gave the aura instead of the one of its template. */
    void give(int spell, int amount) {
        given.put(spell, amount);
    }

    int given(int spell) {
        return given.getOrDefault(spell, 0);
    }

    int amount(SpellInfo effect) {
        return given.getOrDefault(effect.id(), (effect.minDmg() + effect.maxDmg()) / 2);
    }

    void tickBonus(SpellInfo effect, int bonus) {
        tickBonus.put(effect, bonus);
    }

    /** One tick of a damage or healing aura. */
    int tick(SpellInfo effect) {
        return amount(effect) + tickBonus.getOrDefault(effect, 0);
    }

    private void forget(int spell) {
        given.remove(spell);
        tickBonus.keySet().removeIf(effect -> effect.id() == spell);
    }

    /** A new holder: nothing of an earlier one counts. */
    void begin(int spell) {
        forget(spell);
        bySpell.put(spell, new ArrayList<>());
    }

    void add(int index, SpellInfo effect) {
        bySpell.computeIfAbsent(effect.id(), k -> new ArrayList<>())
                .add(new Held(index, effect, TriggeredSpells.worth(effect)));
    }

    /** {@code effect} changes its amount while it holds. */
    void change(SpellInfo effect, SpellInfo into) {
        bySpell.get(effect.id()).replaceAll(h -> h.effect() == effect ? new Held(h.index(), into, h.began()) : h);
    }

    /** The amount of an effect when it was put on. */
    int began(SpellInfo effect) {
        return bySpell.get(effect.id()).stream().filter(h -> h.effect() == effect).findFirst().orElseThrow().began();
    }

    /** Takes one application of the effect off and returns it, or null when it does not hold. */
    SpellInfo removeOne(int spell, int index) {
        List<Held> held = bySpell.getOrDefault(spell, List.of());
        for (int i = 0; i < held.size(); i++) {
            if (held.get(i).index() == index) {
                return held.remove(i).effect();
            }
        }
        return null;
    }

    int applications(int spell, int index) {
        return (int) bySpell.getOrDefault(spell, List.of()).stream().filter(h -> h.index() == index).count();
    }

    /** Every effect that holds, or null for a spell that was never put on here (a restored or scripted holder). */
    List<SpellInfo> of(int spell) {
        List<Held> held = bySpell.get(spell);
        return held == null ? null : held.stream().map(Held::effect).toList();
    }

    void end(int spell) {
        forget(spell);
        bySpell.remove(spell);
    }

    /** False only when the spell holds here without this effect. */
    public boolean ticks(SpellInfo effect) {
        List<SpellInfo> held = of(effect.id());
        return held == null || held.contains(effect);
    }

    public boolean has(int aura) {
        return bySpell.values().stream().flatMap(List::stream).anyMatch(h -> h.effect().aura() == aura);
    }

    /** GetMaxNegativeAuraModifier: the strongest slow, 0 without one. */
    int lowest(int... auras) {
        return amounts(auras).min().orElse(0);
    }

    /** GetMaxPositiveAuraModifier. */
    int highest(int... auras) {
        return amounts(auras).max().orElse(0);
    }

    private IntStream amounts(int[] auras) {
        return bySpell.values().stream().flatMap(List::stream).map(Held::effect)
                .filter(e -> Arrays.stream(auras).anyMatch(a -> a == e.aura()))
                .mapToInt(e -> (e.minDmg() + e.maxDmg()) / 2);
    }
}
