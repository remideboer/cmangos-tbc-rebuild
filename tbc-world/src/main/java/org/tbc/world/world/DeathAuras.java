package org.tbc.world.world;

import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.List;

/** Unit::RemoveAllAurasOnDeath: buffs and debuffs end, passive auras and stances stay. */
public final class DeathAuras {
    private DeathAuras() {}

    public static void clear(World world, Player p) {
        GameMap map = world.mapOf(p);
        SheetDiff sheet = SheetDiff.of(p);
        for (Unit.Aura a : List.copyOf(p.auras)) {
            if (world.spells.rules.auraTargets.endsOnDeath(a.spellId())) {
                UnitCommands.removeAura(world, map, p, a.spellId());
            }
        }
        sheet.send(map);
    }
}
