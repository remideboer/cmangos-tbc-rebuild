package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellEngine;

import java.util.Collection;

/** AreaAura::Update — party copies (CMaNGOS AREA_AURA_PARTY). */
public final class PartyAreaAuraService {
    private PartyAreaAuraService() {}

    public static void update(Collection<GameMap> maps, SpellEngine spells) {
        for (GameMap m : maps) {
            for (Player p : m.players()) {
                spells.updatePartyAreaAuras(p, m);
            }
            for (Creature totem : spells.rules.totems.on(m)) {
                spells.updatePartyAreaAuras(totem, m);
            }
            if (m.players().isEmpty() && m.controlledPets().isEmpty()) {
                continue;
            }
            // was a scan over every creature of the map (~5-6 ms per tick on a full world)
            for (Creature c : m.controlledPets()) {
                if (c.playerControlledPet) {
                    spells.updatePartyAreaAuras(c, m);
                }
            }
        }
    }
}
