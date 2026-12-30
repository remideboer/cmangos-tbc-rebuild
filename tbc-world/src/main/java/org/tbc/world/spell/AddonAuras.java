package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.List;

/** The auras a creature casts on itself at its spawn: creature_addon, creature_template_addon and EventAI. */
public final class AddonAuras {
    private AddonAuras() {}

    /** Every aura it does not have yet. */
    public static void give(SpellEngine engine, GameMap map, Creature c, long nowMs) {
        GameMap before = engine.effectMap;
        engine.effectMap = map;
        try {
            List<Integer> worn = new ArrayList<>(c.addon == null ? List.of() : c.addon.auras());
            c.spawnCasts.stream().filter(engine.rules::lasts).forEach(worn::add);
            for (int spell : worn) {
                if (!c.hasAura(spell)) {
                    aurasOf(engine, spell).forEach(sp -> engine.apply(c, c, sp, nowMs));
                }
            }
        } finally {
            engine.effectMap = before;
        }
    }

    private static List<SpellEngine.SpellInfo> aurasOf(SpellEngine engine, int spell) {
        List<SpellEngine.SpellInfo> all = new ArrayList<>();
        SpellEngine.SpellInfo first = engine.info(spell);
        if (first != null) {
            all.add(first);
        }
        List<SpellEngine.SpellInfo> extras = engine.extraEffectsOf(spell);
        if (extras != null) {
            all.addAll(extras);
        }
        all.removeIf(sp -> sp.effect() != SpellEngine.EFFECT_APPLY_AURA
                && !AuraLanding.APPLY_AREA_AURA_EFFECTS.contains(sp.effect()));
        return all;
    }
}
