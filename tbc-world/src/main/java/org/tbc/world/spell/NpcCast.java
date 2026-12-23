package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.List;

/** The effect of an NPC spell, on the map the NPC stands on: summons need to know where they land. */
public final class NpcCast {
    private NpcCast() {}

    public static int apply(SpellEngine engine, GameMap map, Unit caster, Unit target, SpellEngine.SpellInfo sp,
                            long nowMs) {
        GameMap before = engine.effectMap;
        engine.effectMap = map;
        try {
            int damage = engine.apply(caster, target, sp, nowMs);
            // Only this second effect so far: Pummel and Earth Shock hit first and interrupt then.
            List<SpellEngine.SpellInfo> extras = engine.extraEffectsOf(sp.id());
            if (extras != null) {
                extras.stream().filter(extra -> extra.effect() == SpellEngine.EFFECT_INTERRUPT_CAST)
                        .forEach(extra -> engine.apply(caster, target, extra, nowMs));
            }
            return damage;
        } finally {
            engine.effectMap = before;
        }
    }
}
