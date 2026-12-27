package org.tbc.world.scripting;

import org.tbc.world.entity.Unit;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** The arguments of one call, counted from 0. */
record ScriptArgs(String method, List<Object> values) {
    /** The client cuts a longer line. */
    private static final int MAX_TEXT = 255;

    Object at(int i) {
        return i < values.size() ? values.get(i) : null;
    }

    boolean has(int i) {
        return at(i) != null;
    }

    /** A coordinate. */
    float number(int i) {
        if (at(i) instanceof Number n && Float.isFinite(n.floatValue())) {
            return n.floatValue();
        }
        throw wrong(i, "a number");
    }

    boolean yes(int i) {
        if (at(i) instanceof Boolean b) {
            return b;
        }
        throw wrong(i, "true or false");
    }

    String text(int i) {
        if (at(i) instanceof String s && !s.isEmpty() && s.length() <= MAX_TEXT) {
            return s;
        }
        throw wrong(i, "a text of 1 to " + MAX_TEXT + " characters");
    }

    int whole(int i, int min, int max) {
        Object v = at(i);
        if (v instanceof Double d && d == Math.rint(d)) {
            v = d.longValue();
        }
        if (v instanceof Long n && n >= min && n <= max) {
            return n.intValue();
        }
        throw wrong(i, max == Integer.MAX_VALUE ? "a whole number from " + min
                : "a whole number from " + min + " to " + max);
    }

    /** A list such as {7588, 7803}, in any order. */
    List<Integer> wholes(int i) {
        if (at(i) instanceof Map<?, ?> list && !list.isEmpty() && list.values().stream()
                .allMatch(v -> v instanceof Long n && n > 0 && n <= Integer.MAX_VALUE)) {
            return list.values().stream().map(v -> ((Long) v).intValue()).toList();
        }
        throw wrong(i, "a list of ids in braces");
    }

    Object function(int i) {
        Object v = at(i);
        if (v == null || v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Map
                || v instanceof UnitRef || v instanceof ScriptedNpc) {
            throw wrong(i, "a function");
        }
        return v;
    }

    /** @return null for nil, and for a unit that left the map */
    Unit unit(ScriptedNpc npc, int i) {
        Object v = at(i);
        if (v instanceof ScriptedNpc self) {
            return self.creature;
        }
        if (v instanceof UnitRef ref) {
            return npc.find(ref);
        }
        if (v == null) {
            return null;
        }
        throw wrong(i, "a unit");
    }

    /** @return the options that are on or off, such as {players = true} */
    Map<?, ?> options(int i, Set<String> known) {
        if (at(i) == null) {
            return Map.of();
        }
        if (!(at(i) instanceof Map<?, ?> options)) {
            throw wrong(i, "options in braces");
        }
        for (Object name : options.keySet()) {
            if (!known.contains(name)) {
                throw new ScriptFault(method + ": unknown option " + name);
            }
        }
        return options;
    }

    private ScriptFault wrong(int i, String wanted) {
        return new ScriptFault(method + ": argument " + (i + 1) + " must be " + wanted);
    }
}
