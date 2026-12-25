package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

/** PetAI::UpdateAI for what an NPC summoned to fight beside it: the enemy of the summoner is the enemy of the guardian. */
final class Guardians {
    private Guardians() {
    }

    static void tick(World world, GameMap map, Creature c) {
        if (!c.guardian || !c.alive() || CrowdControl.helpless(c)
                || !(world.unitByGuid(map, c.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY)) instanceof Creature owner)
                || !owner.alive() || !owner.inCombat) {
            return;
        }
        Unit foe = world.unitByGuid(map, owner.victim);
        if (foe == null || !foe.alive()) {
            return;
        }
        if (!c.inCombat && !c.evading) {
            Reinforcements.attack(world, c, foe);
        } else if (c.inCombat && !c.threatManager.contains(foe.guid)) {
            // Next on its list once its own victim is gone.
            c.threatManager.add(foe, 0f);
        }
    }
}
