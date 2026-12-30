package org.tbc.world.dbscript;

import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.EquipSpells;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Buffs that last as long as an item is worn, such as those of the Spectral Essence, the Spectrecles and a stone that
 * changes your looks (Player::ApplyEquipSpell). One that belongs to an area comes back on every visit.
 */
final class WornAuras {
    /** Read from the gear itself: {@link org.tbc.world.spell.Procs} and the rules of single items. */
    private static final Set<Integer> READ_ELSEWHERE = Set.of(SpellEngine.SPELL_AURA_DUMMY,
            AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL);

    private WornAuras() {}

    /** {@code here} says whether a spell works at this place. */
    static void change(World world, GameMap map, Player p, IntPredicate here) {
        for (int spell : List.copyOf(p.wornAuras)) {
            if (!p.gear.spells.contains(spell)) {
                p.wornAuras.remove(spell);
                world.spells.rules.areas.end(world.spells, p, spell, Broadcaster.sink(p));
            }
        }
        for (int spell : p.gear.spells) {
            if (p.alive() && buff(world.spells, spell) && here.test(spell)) {
                p.wornAuras.add(spell);
                if (!p.hasAura(spell)) {
                    world.spells.rules.castOnSelf(world.spells, p, map, spell, world.nowMs());
                }
            }
        }
    }

    private static boolean buff(SpellEngine engine, int spell) {
        SpellInfo first = engine.catalog.info(spell);
        if (first == null || first.effect() != SpellEngine.EFFECT_APPLY_AURA || engine.rules.stacking.passive(spell)) {
            return false;
        }
        List<SpellInfo> all = new ArrayList<>(Objects.requireNonNullElse(engine.catalog.extraEffectsOf(spell), List.of()));
        all.add(first);
        return all.stream().noneMatch(sp -> EquipSpells.sums(sp.aura()) || READ_ELSEWHERE.contains(sp.aura()));
    }
}
