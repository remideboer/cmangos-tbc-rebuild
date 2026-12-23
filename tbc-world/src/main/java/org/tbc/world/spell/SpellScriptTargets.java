package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * spell_script_target: spells that pick a creature of a fixed entry near the caster, whoever the caster has selected
 * (Spell::CheckScriptTargeting for TARGET_UNIT_SCRIPT_NEAR_CASTER). Only the first effect decides; game objects as
 * target are not handled here.
 */
public final class SpellScriptTargets {
    private static final Logger log = LoggerFactory.getLogger(SpellScriptTargets.class);
    static final int TARGET_UNIT_SCRIPT_NEAR_CASTER = 38;
    /** SpellTargetType. */
    public static final int TYPE_CREATURE = 1;
    public static final int TYPE_DEAD = 2;
    private static final int FIRST_EFFECT = 1;
    /** SpellRange.dbc "unlimited"; CMaNGOS searches 200 yards then. */
    private static final float UNLIMITED = 50_000f;
    private static final double UNLIMITED_SEARCH = 200;

    private record Wanted(int type, int entry) {
    }

    private final Set<Integer> nearCaster = new HashSet<>();
    private final Map<Integer, List<Wanted>> wanted = new HashMap<>();

    /** EffectImplicitTargetA1 of a spell. */
    public void noteTarget(int spell, int implicitTarget) {
        if (implicitTarget == TARGET_UNIT_SCRIPT_NEAR_CASTER) {
            nearCaster.add(spell);
        }
    }

    /** One spell_script_target row. */
    public void add(int spell, int type, int entry, int inverseEffectMask) {
        if ((type == TYPE_CREATURE || type == TYPE_DEAD) && (inverseEffectMask & FIRST_EFFECT) == 0) {
            wanted.computeIfAbsent(spell, k -> new ArrayList<>()).add(new Wanted(type, entry));
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT entry, type, targetEntry, inverseEffectMask FROM spell_script_target")) {
            while (rs.next()) {
                add(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4));
            }
            log.info("loaded script targets for {} spells", wanted.size());
        } catch (Exception e) {
            log.warn("spell_script_target load failed: {}", e.getMessage());
        }
    }

    public boolean picksOwnTarget(int spell) {
        return nearCaster.contains(spell) && wanted.containsKey(spell);
    }

    /**
     * Who the spell lands on: {@code chosen} for an ordinary spell or when it is one of the wanted creatures, otherwise
     * the nearest wanted creature in range, or null when there is none.
     */
    public Unit aim(GameMap map, Unit caster, SpellEngine.SpellInfo sp, Unit chosen) {
        if (sp == null || !picksOwnTarget(sp.id())) {
            return chosen;
        }
        List<Wanted> rows = wanted.get(sp.id());
        double range = range(sp);
        if (chosen instanceof Creature c && fits(rows, c) && caster.distance2d(c) <= range) {
            return c;
        }
        return map.creaturesNear(caster, range).stream()
                .filter(c -> fits(rows, c))
                .min(Comparator.comparingDouble(caster::distance2d))
                .orElse(null);
    }

    private static double range(SpellEngine.SpellInfo sp) {
        if (sp.maxRange() >= UNLIMITED) {
            return UNLIMITED_SEARCH;
        }
        return sp.maxRange() > 0f ? sp.maxRange() : GameMap.VISIBILITY;
    }

    private static boolean fits(List<Wanted> rows, Creature c) {
        return !c.corpseRemoved
                && rows.stream().anyMatch(w -> w.entry() == c.entry && c.alive() == (w.type() == TYPE_CREATURE));
    }
}
