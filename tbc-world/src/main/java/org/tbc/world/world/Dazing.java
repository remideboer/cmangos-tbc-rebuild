package org.tbc.world.world;

import org.tbc.world.combat.MeleeReach;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellInfo;

/**
 * Unit::DealMeleeDamage: a blow in the back by an enemy may daze whoever runs away from it, which halves the speed and
 * throws a rider off the mount. A companion stands in for a player and is dazed like one.
 */
final class Dazing {
    static final int DAZED = 1604;
    private static final float HALF_CIRCLE = (float) Math.PI;

    private Dazing() {
    }

    static void struck(World world, GameMap map, Creature foe, Unit victim, MeleeTable.Result blow) {
        if (blow.damage() <= 0 || !victim.alive() || foe.playerControlled() || foe.playerControlledPet
                || !standsForPlayer(victim) || !inTheBack(foe, victim) || !world.combat.dazes(foe, victim)) {
            return;
        }
        SpellInfo dazed = world.spells.catalog.info(DAZED);
        if (dazed != null) {
            CreatureCasts.triggered(world, map, foe, victim, dazed);
        }
    }

    private static boolean standsForPlayer(Unit victim) {
        return victim instanceof Player || victim instanceof Creature c && c.representedCharacter != null;
    }

    /** WorldObject::IsFacingTargetsBack. */
    private static boolean inTheBack(Creature foe, Unit victim) {
        return !MeleeReach.hasInArc(victim, foe, HALF_CIRCLE) && MeleeReach.hasInArc(foe, victim, HALF_CIRCLE);
    }
}
