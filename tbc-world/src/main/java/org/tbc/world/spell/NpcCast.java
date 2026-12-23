package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The effects of an NPC spell, on the map the NPC stands on: summons need to know where they land. */
public final class NpcCast {
    private NpcCast() {}

    /**
     * Every effect lands on its own unit: {@code target} (which takes the first), the caster, or {@code foe} (whom the
     * caster fights) for the harmful half of a spell the caster casts on itself.
     *
     * @return everyone an effect was aimed at, with the damage it did there
     */
    public static Map<Unit, Integer> apply(SpellEngine engine, GameMap map, Unit caster, Unit target, Unit foe,
                               SpellEngine.SpellInfo sp, long nowMs) {
        GameMap before = engine.effectMap;
        engine.effectMap = map;
        try {
            Map<Unit, Integer> reached = new LinkedHashMap<>();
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
        }
    }
}
