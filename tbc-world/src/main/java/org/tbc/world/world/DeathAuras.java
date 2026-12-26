package org.tbc.world.world;

import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.List;

/**
 * Unit::RemoveAllAurasOnDeath and RemoveAllAurasOnEvade: buffs and debuffs end when somebody dies or a creature gives up
 * the fight. Passive auras and stances stay, and so does what a creature wears from its spawn.
 */
public final class DeathAuras {
    private DeathAuras() {}

    public static void clear(World world, Player p) {
        clear(world, world.mapOf(p), p);
    }

    /** Once for every death: a corpse can get auras of its own afterwards. */
    static void tick(World world, GameMap map, Creature c) {
        if (c.alive()) {
            c.aurasEnded = false;
            return;
        }
        CrowdControl.release(world, map, c);
        // A Seed of Corruption still has to burst.
        if (due(c)) {
            c.aurasEnded = true;
            CurseOfDoom.died(world, map, c);
            clear(world, map, c);
        }
    }

    /** It died, and what it had on it ends by that and not by its time. */
    static boolean due(Creature c) {
        return !c.alive() && !c.aurasEnded && !c.playerControlledPet && c.seed == null;
    }

    static void clear(World world, GameMap map, Unit u) {
        List<Integer> ending = u.auras.stream().map(Unit.Aura::spellId)
                .filter(spell -> world.spells.rules.auraTargets.endsOnDeath(spell)
                        && !(u instanceof Creature c && c.wears(spell))).toList();
        if (ending.isEmpty()) {
            return;
        }
        SheetDiff sheet = SheetDiff.of(u);
        ending.forEach(spell -> UnitCommands.removeAura(world, map, u, spell));
        sheet.send(map);
    }
}
