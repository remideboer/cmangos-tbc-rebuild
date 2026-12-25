package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.SheetDiff;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * SPELL_ATTR_EX_IMMUNITY_PURGES_EFFECT: an immunity that also ends what it protects against. Cloak of Shadows and Divine
 * Shield end debuffs of their schools, Blessing of Freedom and Vanish end roots and slows.
 */
final class ImmunityPurge {
    static final int ATTR_EX_PURGES = 0x00008000;
    private final Set<Integer> purging = new HashSet<>();

    void note(int spell, int attributesEx) {
        if ((attributesEx & ATTR_EX_PURGES) != 0) {
            purging.add(spell);
        }
    }

    /** SPELL_ATTR_EX_IMMUNITY_PURGES_EFFECT. */
    boolean ends(int spell) {
        return purging.contains(spell);
    }

    /** Right after effect {@code sp} landed on {@code target}. */
    void landed(SpellEngine e, Unit target, SpellInfo sp) {
        if (!ends(sp.id())) {
            return;
        }
        for (Unit.Aura held : List.copyOf(target.auras)) {
            if (held.spellId() != sp.id() && !e.rules.immunity.ignored(held.spellId()) && ends(e, sp, held.spellId())) {
                drop(e, target, held.spellId());
            }
        }
    }

    private static boolean ends(SpellEngine e, SpellInfo sp, int held) {
        return switch (sp.aura()) {
            // Aura::HandleAuraModSchoolImmunity spares buffs, and only a buff purges.
            case AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY -> e.info(held) != null && (e.info(held).school() & sp.misc()) != 0
                    && e.rules.auraTargets.positive(sp.id()) && !e.rules.auraTargets.positive(held);
            case AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY -> e.rules.immunity.has(held, 1 << sp.misc() - 1);
            case AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY_MASK -> e.rules.immunity.has(held, sp.misc());
            case AuraEngine.SPELL_AURA_DISPEL_IMMUNITY -> e.rules.immunity.auras.dispel(held) == sp.misc();
            default -> false;
        };
    }

    private static void drop(SpellEngine e, Unit target, int spell) {
        GameMap map = e.effectMap;
        SheetDiff sheet = SheetDiff.of(target);
        AuraRemoval.drop(e, target, spell,
                map == null ? e.effectSend : Broadcaster.nearbyAndSelfSink(map, target, GameMap.VISIBILITY));
        if (map != null) {
            sheet.send(map);
        }
    }
}
