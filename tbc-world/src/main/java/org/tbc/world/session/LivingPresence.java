package org.tbc.world.session;

import org.tbc.world.entity.Player;
import org.tbc.world.living.Directive;
import org.tbc.world.living.Situation;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/** Tells a player about the special situation in the zone, if there is one. One hail per visit, shared by the zone. */
public final class LivingPresence {
    private LivingPresence() {}

    /** Login: the character's saved zone. */
    public static void arrive(World world, Player player) {
        if (player == null) {
            return;
        }
        move(world, player, player.zoneId);
    }

    /** A zone border. {@code zoneId} is already resolved from the client area. */
    public static void arrive(World world, Player player, int zoneId) {
        move(world, player, zoneId);
    }

    /** A creature in the player's current zone died. */
    public static void struck(World world, Player player) {
        if (world == null || player == null || player.livingZone <= 0) {
            return;
        }
        apply(world, player, world.living.bloodied(player.livingZone));
    }

    private static void move(World world, Player player, int zoneId) {
        if (world == null || player == null || player.livingZone == zoneId) {
            return;
        }
        if (player.livingZone > 0) {
            apply(world, player, world.living.leave(player.livingZone, player.guid));
        }
        player.livingZone = zoneId;
        if (zoneId <= 0) {
            return;
        }
        apply(world, player, world.living.enter(zoneId, player.guid));
    }

    private static void apply(World world, Player player, Situation.Advance advanced) {
        if (advanced == null || advanced.directives() == null) {
            return;
        }
        for (Directive directive : advanced.directives()) {
            if (directive instanceof Directive.Say say && say.text() != null && player.session != null) {
                player.session.send(Opcodes.SMSG_MESSAGECHAT,
                        WorldSession.chatPacket(0, 0, 0, 0, say.text(), 0));
            } else if (directive instanceof Directive.StartEvent start) {
                world.events.start(world, start.eventId());
            } else if (directive instanceof Directive.StopEvent stop) {
                world.events.stop(world, stop.eventId());
            }
        }
    }
}
