package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

/** The effect of an NPC spell, on the map the NPC stands on: summons need to know where they land. */
public final class NpcCast {
    private NpcCast() {}

    public static int apply(SpellEngine engine, GameMap map, Unit caster, Unit target, SpellEngine.SpellInfo sp,
                            long nowMs) {
        GameMap before = engine.effectMap;
        engine.effectMap = map;
        try {
            return engine.apply(caster, target, sp, nowMs);
        } finally {
            engine.effectMap = before;
        }
    }
}
