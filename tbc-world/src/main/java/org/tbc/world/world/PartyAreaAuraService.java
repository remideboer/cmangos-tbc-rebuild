package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.PartyAreaAuraUpdate;
import org.tbc.world.spell.SpellEngine;

import java.util.Collection;

/** Every tick: auras for the party reach who came near, and leave who went away (CMaNGOS AreaAura::Update). */
public final class PartyAreaAuraService {
    private PartyAreaAuraService() {}

    public static void update(Collection<GameMap> maps, SpellEngine spells) {
        for (GameMap m : maps) {
            for (Player p : m.players()) {
                PartyAreaAuraUpdate.update(spells, p, m);
            }
            for (Creature totem : spells.rules.totems.on(m)) {
                PartyAreaAuraUpdate.update(spells, totem, m);
            }
            if (m.players().isEmpty() && m.controlledPets().isEmpty()) {
                continue;
            }
            // was a scan over every creature of the map (~5-6 ms per tick on a full world)
            for (Creature c : m.controlledPets()) {
                if (c.playerControlledPet) {
                    PartyAreaAuraUpdate.update(spells, c, m);
                }
            }
        }
    }
}
