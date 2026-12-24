package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellDestinations.Place;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** SPELL_EFFECT_LEAP: which way the unit jumps, and how far (EffectImplicitTargetB and EffectRadiusIndex). */
public final class Leaps {
    private static final int DATABASE = 17;
    /** TARGET_LOCATION_CASTER_BACK, _LEFT and _RIGHT; the other targets are straight ahead. */
    private static final Map<Integer, Double> TURN = Map.of(48, Math.PI, 49, Math.PI / 2, 50, -Math.PI / 2);
    private static final int ANYWHERE_AROUND = 75;

    public record Row(int target, float yards) {
    }

    private final Map<Integer, Row> rows = new HashMap<>();

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    /** From the three effects of a spell. */
    void read(int spell, List<Integer> effects, int[] targets, float[] radius) {
        int i = effects.indexOf(SpellEngine.EFFECT_LEAP);
        if (i >= 0) {
            put(spell, new Row(targets[i], radius[i]));
        }
    }

    /** Null when the unit stays where it is. */
    Place end(SpellRules rules, Unit unit, int spell) {
        Row row = rows.get(spell);
        if (row == null || unit instanceof Player p && p.taxiRide != null) {
            return null;
        }
        if (row.target == DATABASE) {
            return rules.destinations.of(spell);
        }
        double turn = row.target == ANYWHERE_AROUND ? ThreadLocalRandom.current().nextDouble(2 * Math.PI)
                : TURN.getOrDefault(row.target, 0d);
        return rules.scripts.leapEnd(unit, (float) (unit.o + turn), row.yards);
    }
}
