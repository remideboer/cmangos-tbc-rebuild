package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

import java.util.Set;

/** Warlock CurseOfDoom: who dies under it may let a Doomguard in, which obeys nobody. */
final class CurseOfDoom {
    private static final Set<Integer> RANKS = Set.of(603, 30910);
    private static final int DOOMGUARD_COMES = 18662;
    private static final int ARRIVAL = 42010;
    /** urand(0, 100) > 95. */
    private static final double CHANCE = 5.0 / 101;

    private CurseOfDoom() {
    }

    static void died(World world, GameMap map, Creature victim) {
        if (world.spells.catalog.info(DOOMGUARD_COMES) == null || victim.auras.stream().noneMatch(a -> RANKS.contains(a.spellId()))
                || world.spells.missRoll.getAsDouble() >= CHANCE) {
            return;
        }
        CreatureCasts casts = new CreatureCasts(world, map);
        casts.cast(victim, victim, DOOMGUARD_COMES);
        Creature doomguard = victim.lastSummon();
        if (doomguard != null && world.spells.catalog.info(ARRIVAL) != null) {
            casts.cast(doomguard, doomguard, ARRIVAL);
        }
    }
}
