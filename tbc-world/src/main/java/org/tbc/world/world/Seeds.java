package org.tbc.world.world;

import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Seed;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SeedSpells;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.spell.TriggeredSpells;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Bursts a Seed of Corruption when its holder has lost enough health; the one of a warlock also when it dies. */
final class Seeds {
    private Seeds() {
    }

    static void tick(World world, GameMap m, Unit holder) {
        Seed seed = holder.seed;
        if (seed == null) {
            return;
        }
        Optional<Unit.Aura> held = holder.auras.stream().filter(a -> a.spellId() == seed.spell()).findFirst();
        boolean bursts = holder.alive() ? seed.ripe() : seed.spell() == SeedSpells.WARLOCK;
        if (held.isPresent() && holder.alive() && !bursts) {
            return;
        }
        holder.seed = null;
        if (held.isEmpty() || !bursts) {
            return;
        }
        // Gone before the burst, so that it cannot set itself off.
        UnitCommands.removeAura(world, m, holder, seed.spell());
        Unit caster = world.unitByGuid(m, held.get().casterGuid());
        SpellInfo burst = SeedSpells.burst(world.spells, seed.spell());
        if (caster != null && caster.alive() && burst != null) {
            burst(world, m, caster, holder, burst);
        }
    }

    /** One burst does not count for the other seeds around, but whoever dies of it bursts too. */
    private static void burst(World world, GameMap m, Unit caster, Unit holder, SpellInfo burst) {
        List<Seed> others = Stream.<Unit>concat(m.creatures.values().stream(), m.players.values().stream())
                .map(u -> u.seed).filter(s -> s != null).toList();
        others.forEach(s -> s.rest(true));
        try {
            if (caster instanceof Player warlock) {
                TriggeredSpells.around(world.spells, warlock, m, holder, burst, world.nowMs());
            } else {
                CreatureCasts.triggered(world, m, caster, holder, burst);
            }
        } finally {
            others.forEach(s -> s.rest(false));
        }
    }
}
