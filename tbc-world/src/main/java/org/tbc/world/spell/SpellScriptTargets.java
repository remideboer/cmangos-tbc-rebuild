package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * spell_script_target: spells that pick a creature of a fixed entry near the caster, whoever the caster has selected
 * (Spell::CheckScriptTargeting for TARGET_UNIT_SCRIPT_NEAR_CASTER). The first effect decides, or a later one when the
 * first only needs a place or an object. {@link AreaTargets} asks here for the areas that strike such creatures only.
 *
 * <p>Changes when: the table can name such a target in another way.
 * <p>Works with: {@link AreaTargets} (asks it for areas), {@link SpellRules} (asks it at a cast),
 * {@link SpellFocusCheck} (the nearest object).
 */
public final class SpellScriptTargets {
    private static final Logger log = LoggerFactory.getLogger(SpellScriptTargets.class);
    static final int TARGET_UNIT_SCRIPT_NEAR_CASTER = 38;
    static final int TARGET_GAMEOBJECT_SCRIPT_NEAR_CASTER = 40;
    /** Implicit targets that are a place or an object: such an effect does not mind which unit the others are for. */
    private static final Set<Integer> NO_UNIT = Set.of(18, 22, 23, 32, 40, 46, 47);
    static final int TYPE_OBJECT = 0;
    /** SpellTargetType. */
    public static final int TYPE_CREATURE = 1;
    public static final int TYPE_DEAD = 2;
    /** SpellRange.dbc "unlimited"; CMaNGOS searches 200 yards then. */
    private static final float UNLIMITED = 50_000f;
    private static final double UNLIMITED_SEARCH = 200;

    private record Wanted(int type, int entry, int inverseEffectMask) {
        boolean creature() {
            return type != TYPE_OBJECT;
        }

        boolean covers(int effect) {
            return (inverseEffectMask & 1 << effect) == 0;
        }
    }

    /** Spell to the effect that picks the creature. */
    private final Map<Integer, Integer> nearCaster = new HashMap<>();
    private final Map<Integer, Set<Integer>> nearObjects = new HashMap<>();
    private final Map<Integer, List<Wanted>> wanted = new HashMap<>();

    /** EffectImplicitTargetA1 of a spell. */
    public void noteTarget(int spell, int implicitTarget) {
        noteTargets(spell, implicitTarget, 0, 0);
    }

    /** EffectImplicitTargetA1 to 3 of a spell. */
    public void noteTargets(int spell, int... implicit) {
        for (int i = 0; i < implicit.length; i++) {
            if (implicit[i] == TARGET_UNIT_SCRIPT_NEAR_CASTER && (i == 0 || NO_UNIT.contains(implicit[0]))) {
                nearCaster.putIfAbsent(spell, i);
            } else if (implicit[i] == TARGET_GAMEOBJECT_SCRIPT_NEAR_CASTER) {
                nearObjects.computeIfAbsent(spell, k -> new HashSet<>()).add(i);
            }
        }
    }

    /** One spell_script_target row. */
    public void add(int spell, int type, int entry, int inverseEffectMask) {
        if (type >= TYPE_OBJECT && type <= TYPE_DEAD) {
            wanted.computeIfAbsent(spell, k -> new ArrayList<>()).add(new Wanted(type, entry, inverseEffectMask));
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
        return nearCaster.containsKey(spell) && !rows(spell, nearCaster.get(spell), true).isEmpty();
    }

    private List<Wanted> rows(int spell, int effect, boolean creatures) {
        return wanted.getOrDefault(spell, List.of()).stream()
                .filter(w -> w.creature() == creatures && w.covers(effect)).toList();
    }

    /** An area of this spell strikes only the creatures it names. */
    boolean namesCreatures(int spell) {
        return wanted.getOrDefault(spell, List.of()).stream().anyMatch(Wanted::creature);
    }

    /** The named creatures within {@code yards} of a spot that effect {@code effect} is for. */
    List<Unit> creatures(GameMap map, Unit caster, int spell, int effect, AreaTargets.Point center, double yards) {
        List<Wanted> rows = rows(spell, effect, true);
        double range = Math.hypot(center.x() - caster.x, center.y() - caster.y) + yards;
        List<Unit> out = new ArrayList<>(map.creaturesNear(caster, range));
        out.removeIf(u -> u == caster || !fits(rows, (Creature) u) || center.to(u) > yards);
        out.sort(Comparator.comparingDouble(center::to));
        return out;
    }

    /** The object that was clicked, and the nearest of each kind that the spell looks for by itself. */
    List<GameObject> objects(GameMap map, Unit caster, SpellEngine.SpellInfo sp, long clicked) {
        Set<GameObject> out = new LinkedHashSet<>();
        if (clicked != 0 && map.gameObjects.get(clicked) instanceof GameObject go) {
            out.add(go);
        }
        for (int effect : nearObjects.getOrDefault(sp.id(), Set.of())) {
            nearest(map, caster, sp, effect).ifPresent(out::add);
        }
        return List.copyOf(out);
    }

    private Optional<GameObject> nearest(GameMap map, Unit caster, SpellEngine.SpellInfo sp, int effect) {
        List<Wanted> rows = rows(sp.id(), effect, false);
        return map.gameObjects.values().stream()
                .filter(go -> go.spawned && rows.stream().anyMatch(w -> w.entry() == go.entry)
                        && caster.distance2d(go) <= range(sp))
                .min(Comparator.comparingDouble(caster::distance2d));
    }

    /**
     * The object that one effect is for: the nearest of a kind, for a spell without a kind the one it has to be cast
     * at, and otherwise the one that was clicked. Null when there is none.
     */
    GameObject object(SpellEngine e, GameMap map, Unit caster, SpellEngine.SpellInfo sp, int effect, long clicked) {
        if (!nearObjects.getOrDefault(sp.id(), Set.of()).contains(effect)) {
            return clicked == 0 ? null : map.gameObjects.get(clicked);
        }
        return rows(sp.id(), effect, false).isEmpty() ? SpellFocusCheck.nearest(caster, map, e.requiresSpellFocus(sp.id()))
                : nearest(map, caster, sp, effect).orElse(null);
    }

    /**
     * Who the spell lands on: {@code chosen} for an ordinary spell or when it is one of the wanted creatures, otherwise
     * the nearest wanted creature in range, or null when there is none.
     */
    public Unit aim(GameMap map, Unit caster, SpellEngine.SpellInfo sp, Unit chosen) {
        if (sp == null || !picksOwnTarget(sp.id())) {
            return chosen;
        }
        List<Wanted> rows = rows(sp.id(), nearCaster.get(sp.id()), true);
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
