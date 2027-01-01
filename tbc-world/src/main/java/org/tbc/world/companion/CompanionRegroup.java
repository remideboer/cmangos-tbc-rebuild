package org.tbc.world.companion;

import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

/**
 * Brings a companion that cannot get to an enemy back beside its owner, when the enemy can be reached from there. Off a
 * coast the mesh has holes, and behind a rock or in a pit a companion looked on while its owner was being struck (D-125).
 *
 * <p>Changes when: a companion that is held up in a fight has to return sooner, later or in another way.
 * <p>Works with: {@link OutOfReach} (how long it has been held up), {@link CompanionApproach} (whether there is a way from
 * the owner), {@link CompanionFollow} (puts it beside the owner, as in peace), {@link CompanionBehavior} (asks at every
 * step).
 */
final class CompanionRegroup {
    private CompanionRegroup() {
    }

    static void whenHeldUp(World world, Player owner, Companion companion, Creature body, long target) {
        if (target == 0 || owner.pet.commandState == PetHandlerBar.COMMAND_STAY || body.mapId != owner.mapId
                || companion.outOfReach.triedForMs(target, world.nowMs()) < CompanionFollow.FOLLOW_STUCK_MS) {
            return;
        }
        Creature foe = world.map(owner.mapId, owner.instanceId).creatures.get(target);
        if (foe == null || !CompanionApproach.leadsTo(world, owner, foe.x, foe.y, foe.z,
                MeleeReach.meleeRange(body, foe), CompanionApproach.MAX_DETOUR_YARDS)) {
            return;
        }
        body.motion.moveIdle();
        body.chaseUnreachable = false;
        companion.noWayUntilMs = 0;
        companion.outOfReach.clear();
        CompanionFollow.placeAtOwner(world, owner, body, companion);
    }
}
