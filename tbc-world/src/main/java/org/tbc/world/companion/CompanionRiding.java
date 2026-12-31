package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Mounts;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

/** Companions ride when their owner rides, on the same animal and as fast. See docs/features/companions-riding.md. */
final class CompanionRiding {
    private CompanionRiding() {
    }

    /** On a mount of its own. A flight master's bird carries the owner alone. */
    static boolean rides(Player owner) {
        return owner.mounted && owner.taxiRide == null;
    }

    /** Gets {@code body} on or off its mount. {@code free} when nothing keeps it from riding. Nobody rides indoors. True while it rides. */
    static boolean update(World world, Player owner, Companion companion, Creature body, boolean free) {
        int animal = free && rides(owner) && body.alive() && Mounts.ridesIn(companion.snapshot().shapeshiftForm())
                && Mounts.ridesIn(body.shapeshiftForm())
                && world.surfaces().outdoors().at(body) ? owner.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID) : 0;
        int now = body.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID);
        if (animal != now) {
            if (animal != 0) {
                CompanionEatDrink.breakForCombat(world, owner, body);
            }
            body.mount(animal, animal != 0);
            show(world, body);
            if (animal == 0) {
                world.spells.rules.mounts.left(world.spells, body);
            }
        }
        return animal != 0;
    }

    /** Yards a second that keep up with a rider, in the air too. */
    static float speed(Player owner) {
        boolean flies = owner.movement != null && (owner.movement.moveFlags & MovementInfo.MOVEFLAG_FLYING2) != 0;
        return Math.max(UpdateBuilder.RUN, flies ? Math.max(owner.runSpeed(), owner.speeds.flightSpeed()) : owner.runSpeed());
    }

    private static void show(World world, Creature body) {
        var update = UpdateBuilder.maybeCompress(UpdateBuilder.values(body,
                UpdateFields.UNIT_FIELD_MOUNTDISPLAYID, UpdateFields.UNIT_FIELD_FLAGS));
        Broadcaster.nearbyAndSelf(world.mapOf(body), body, GameMap.VISIBILITY, update.opcode(), update.payload());
    }
}
