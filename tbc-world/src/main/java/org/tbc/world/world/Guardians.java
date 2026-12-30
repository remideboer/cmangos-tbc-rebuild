package org.tbc.world.world;

import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Comparator;

/** PetAI::UpdateAI for what an NPC summoned to fight beside it: the enemy of the summoner is the enemy of the guardian. */
final class Guardians {
    private static final float HELP_RANGE = 30f;

    private Guardians() {
    }

    static void tick(World world, GameMap map, Creature c) {
        if (!c.guardian || !c.alive() || CrowdControl.helpless(c)
                || !(world.maps.unitByGuid(map, c.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY)) instanceof Unit owner)
                || !owner.alive()) {
            return;
        }
        Unit foe = owner instanceof Creature npc ? npc.inCombat ? world.maps.unitByGuid(map, npc.victim) : null
                : enemyOf(world, map, (Player) owner, c);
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

    /** What a player called with a script of its own, such as an Explosive Sheep, goes for whoever fights the player. */
    private static Unit enemyOf(World world, GameMap map, Player owner, Creature c) {
        return map.nearbyCreatures(owner, HELP_RANGE).stream()
                .filter(foe -> foe.alive() && !foe.evading && foe.inCombat
                        && (foe.victim == owner.guid || owner.victim == foe.guid)
                        && Relations.canAttack(c, foe, world.factions))
                .min(Comparator.comparingDouble(c::distance2d)).orElse(null);
    }
}
