package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The effects of an NPC spell, on the map the NPC stands on: summons need to know where they land. */
public final class NpcCast {
    private NpcCast() {}

    /**
     * Every effect lands on its own unit: {@code target} (which takes the first), the caster, or {@code foe} (whom the
     * caster fights) for the harmful half of a spell the caster casts on itself.
     *
     * An area spell lands on {@code hits} instead.
     *
     * @return everyone an effect was aimed at, with the damage it did there
     */
    public static Map<Unit, Integer> apply(SpellEngine engine, GameMap map, Unit caster, Unit target, Unit foe,
                               SpellEngine.SpellInfo sp, List<AreaTargets.Hit> hits, long nowMs) {
        GameMap before = engine.effectMap;
        engine.effectMap = map;
        AreaTargets.Point aim = engine.rules.ground.aim(engine.rules.ground.atCaster(sp.id()) ? null
                : AreaTargets.Point.of(target == caster && foe != null ? foe : target));
        try {
            Map<Unit, Integer> reached = new LinkedHashMap<>();
            if (engine.rules.area.covers(sp.id())) {
                for (AreaTargets.Hit hit : hits) {
                    engine.rules.area.land(hit, () -> reached.merge(hit.unit(),
                            one(engine, caster, hit, sp, nowMs), Integer::sum));
                }
                return reached;
            }
            reached.put(target, engine.apply(caster, target, sp, nowMs));
            List<SpellEngine.SpellInfo> extras = engine.extraEffectsOf(sp.id());
            for (int i = 0; extras != null && i < extras.size(); i++) {
                Unit unit = engine.rules.auraTargets.unitFor(sp.id(), i + 1, caster, target, foe);
                // A corpse takes no slow or stun from the blow that killed it.
                if (unit.alive()) {
                    reached.merge(unit, engine.apply(caster, unit, extras.get(i), nowMs), Integer::sum);
                }
            }
            return reached;
        } finally {
            engine.effectMap = before;
            engine.rules.ground.aim(aim);
        }
    }

    private static int one(SpellEngine engine, Unit caster, AreaTargets.Hit hit, SpellEngine.SpellInfo sp, long nowMs) {
        List<SpellEngine.SpellInfo> all = new ArrayList<>(List.of(sp));
        all.addAll(Objects.requireNonNullElse(engine.extraEffectsOf(sp.id()), List.of()));
        int damage = 0;
        for (int i = 0; i < all.size(); i++) {
            if ((hit.mask() & 1 << i) != 0 && hit.unit().alive()) {
                damage += engine.apply(caster, hit.unit(), all.get(i), nowMs);
            }
        }
        return damage;
    }
}
