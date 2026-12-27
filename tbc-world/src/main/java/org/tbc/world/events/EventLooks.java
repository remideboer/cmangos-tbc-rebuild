package org.tbc.world.events;

import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.SheetDiff;
import org.tbc.world.world.World;

/** What a game event changes on a creature that is there anyway. CMaNGOS GameEventMgr::UpdateCreatureData. */
final class EventLooks {
    private EventLooks() {}

    /** @param spell an aura it wears for as long as the event lasts, such as a winter hat */
    record Look(int guid, int entry, int model, int equipment, int spell) {
    }

    static void on(World world, GameMap map, Creature c, Look look) {
        SheetDiff before = SheetDiff.of(c);
        if (look.entry() > 0) {
            become(world, c, look.entry());
        }
        if (look.model() > 0) {
            c.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, look.model());
            c.setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, look.model());
        }
        if (look.equipment() > 0) {
            world.objectMgr.equip(c, look.equipment());
        }
        before.send(map);
        if (look.spell() > 0 && c.spawnCasts.add(look.spell())) {
            c.addonAurasDue = true;
        }
    }

    static void off(World world, GameMap map, Creature c, Look look, int entry) {
        if (c.spawnCasts.remove(look.spell())) {
            UnitCommands.removeAura(world, map, c, look.spell());
        }
        SheetDiff before = SheetDiff.of(c);
        if (look.entry() > 0 || look.model() > 0 || look.equipment() > 0) {
            for (int hand = 0; hand < 3; hand++) {
                c.clearVirtualItem(hand);
            }
            c.entry = 0;
            become(world, c, entry);
        }
        before.send(map);
    }

    private static void become(World world, Creature c, int entry) {
        world.objectMgr.changeEntry(c, entry, world.scripts);
        c.spawnEntry = entry;
    }
}
