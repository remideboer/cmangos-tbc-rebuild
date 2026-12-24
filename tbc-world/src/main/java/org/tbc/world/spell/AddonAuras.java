package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The auras of creature_addon and creature_template_addon, which a creature casts on itself. */
public final class AddonAuras {
    /**
     * Not given yet: a player always sees every creature, so stealth and invisibility would only show their icon, and
     * the next change of visibility would take the creature away for good.
     */
    private static final Set<Integer> HIDING = Set.of(AuraEngine.SPELL_AURA_MOD_STEALTH,
            AuraEngine.SPELL_AURA_MOD_INVISIBILITY);

    private AddonAuras() {}

    /** Every aura it does not have yet. */
    public static void give(SpellEngine engine, GameMap map, Creature c, long nowMs) {
        GameMap before = engine.effectMap;
        engine.effectMap = map;
        try {
            for (int spell : c.addon.auras()) {
                List<SpellEngine.SpellInfo> auras = c.hasAura(spell) ? List.of() : aurasOf(engine, spell);
                if (auras.stream().noneMatch(sp -> HIDING.contains(sp.aura()))) {
                    auras.forEach(sp -> engine.apply(c, c, sp, nowMs));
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
                && !SpellEngine.APPLY_AREA_AURA_EFFECTS.contains(sp.effect()));
        return all;
    }
}
