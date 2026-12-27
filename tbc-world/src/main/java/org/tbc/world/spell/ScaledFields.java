package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fields under a percentage aura (TOTAL_VALUE before TOTAL_PCT). The unscaled value is kept, so flat and percentage
 * auras can end in any order and the field comes back exactly, also after -100%.
 */
public final class ScaledFields {
    /** {@code change} is what the percentage did to the field when it came on. */
    private record Percent(int amount, int change) {
    }

    private static final class Scaled {
        private int raw;
        private int shown;
        private final List<Percent> percents = new ArrayList<>();

        private int value() {
            float value = raw;
            for (Percent percent : percents) {
                value *= (100f + percent.amount()) / 100f;
            }
            return Math.round(value);
        }
    }

    private final Map<Integer, Scaled> byField = new HashMap<>();
    /** What level and gear last gave a field. */
    private final Map<Integer, Integer> bases = new HashMap<>();

    /**
     * What level and gear give the field now. Only the difference with the last time goes in, so the auras on it stay.
     * The first call sets the field.
     */
    public void base(Unit unit, int field, int value) {
        Integer before = bases.put(field, value);
        if (before == null) {
            unit.setInt(field, value);
        } else if (before != value) {
            add(unit, field, value - before);
        }
    }

    /** The fields start over without auras, for a character that enters the world. */
    public void forget() {
        bases.clear();
        byField.clear();
    }

    /** What the percentages make of the field together, 1 without any. */
    public float factor(int field) {
        Scaled s = byField.get(field);
        return s == null ? 1f : s.percents.stream().map(p -> (100f + p.amount()) / 100f).reduce(1f, (a, b) -> a * b);
    }

    /** The field without its percentages. */
    public int raw(Unit unit, int field) {
        Scaled s = current(unit, field);
        return s == null ? unit.getInt(field) : s.raw;
    }

    /** A flat aura of {@code delta}. */
    public void add(Unit unit, int field, int delta) {
        Scaled s = current(unit, field);
        if (s == null) {
            unit.setInt(field, unit.getInt(field) + delta);
            return;
        }
        s.raw += delta;
        show(unit, field, s);
    }

    /**
     * Puts a percentage on the field or takes it off. Returns the change for the bonus column of the sheet: taking off
     * gives back what putting on took, whatever flat auras did in between.
     */
    int percent(Unit unit, int field, int percent, boolean apply) {
        int before = unit.getInt(field);
        Scaled s = current(unit, field);
        if (s == null) {
            s = new Scaled();
            s.raw = before;
            byField.put(field, s);
        }
        if (apply) {
            s.percents.add(new Percent(percent, 0));
            show(unit, field, s);
            int change = unit.getInt(field) - before;
            s.percents.set(s.percents.size() - 1, new Percent(percent, change));
            return change;
        }
        int change = 0;
        for (Percent held : s.percents) {
            if (held.amount() == percent) {
                change = -held.change();
                s.percents.remove(held);
                break;
            }
        }
        show(unit, field, s);
        if (s.percents.isEmpty()) {
            byField.remove(field);
        }
        return change;
    }

    /** Somebody else wrote the field (new gear): that value counts as the unscaled one. */
    private Scaled current(Unit unit, int field) {
        Scaled s = byField.get(field);
        if (s != null && s.shown != unit.getInt(field)) {
            s.raw = unit.getInt(field);
        }
        return s;
    }

    private static void show(Unit unit, int field, Scaled s) {
        s.shown = s.value();
        unit.setInt(field, s.shown);
    }
}
