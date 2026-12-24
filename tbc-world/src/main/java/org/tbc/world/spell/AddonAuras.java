package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The auras a creature casts on itself at its spawn: creature_addon, creature_template_addon and EventAI. */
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
            List<Integer> worn = new ArrayList<>(c.addon == null ? List.of() : c.addon.auras());
            c.spawnCasts.stream().filter(engine.rules::lasts).forEach(worn::add);
            for (int spell : worn) {
                List<SpellEngine.SpellInfo> auras = c.hasAura(spell) ? List.of() : aurasOf(engine, spell);
                if (auras.stream().noneMatch(sp -> hides(engine, sp))) {
                    auras.forEach(sp -> engine.apply(c, c, sp, nowMs));
                }
            }
        } finally {
            engine.effectMap = before;
        }
    }

    /** Also an aura that casts stealth every few seconds (Phasing Stealth). */
    private static boolean hides(SpellEngine engine, SpellEngine.SpellInfo sp) {
        int trigger = sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL ? engine.triggerSpellId(sp.id()) : 0;
        return HIDING.contains(sp.aura()) || trigger != 0 && aurasOf(engine, trigger).stream()
                .anyMatch(cast -> HIDING.contains(cast.aura()));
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
