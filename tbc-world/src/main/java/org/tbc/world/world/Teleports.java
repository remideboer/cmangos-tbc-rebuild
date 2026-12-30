package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;

/**
 * Puts a player down somewhere else, on the same map or on another one (CMaNGOS Player::TeleportTo).
 *
 * <p>Changes when: what the client has to be told about a jump changes, or what stays behind on the old map.
 * <p>Works with: {@link World} (the maps), {@code Instances} (which copy of a dungeon the player enters),
 * {@code CompanionService} (companions do not come along to another map by themselves), {@code WorldSession} (what the
 * client has seen is forgotten).
 */
public final class Teleports {
    private Teleports() {
    }

    public static void teleport(World world, Player p, int mapId, float x, float y, float z, float o) {
        // CMaNGOS Player::TeleportTo: reset movement flags so the client does not keep
        // falling/jumping after MSG_MOVE_TELEPORT_ACK / SMSG_NEW_WORLD.
        p.movement.moveFlags = 0;
        p.movement.moveFlags2 = 0;
        p.movement.fallTime = 0;
        if (p.mapId != mapId) {
            world.companions.desummonQuiet(world, p);
        }
        if (p.mapId == mapId) {
            float ox = p.x;
            float oy = p.y;
            p.relocate(x, y, z, o);
            world.map(p.mapId, p.instanceId).reindex(p, ox, oy);
            if (p.session != null) {
                WowBuffer ack = new WowBuffer(64);
                ack.putPackedGuid(p.guid);
                ack.putU32(p.session.nextMoveOrder());
                p.movement.write(ack, false, p.guid, (int) world.nowMs());
                p.session.send(Opcodes.MSG_MOVE_TELEPORT_ACK, ack.array());
                WowBuffer obs = new WowBuffer(64);
                p.movement.write(obs, true, p.guid, (int) world.nowMs());
                for (Player other : world.map(p.mapId, p.instanceId).nearbyPlayers(p, GameMap.VISIBILITY)) {
                    Broadcaster.toPlayer(other, Opcodes.MSG_MOVE_TELEPORT, obs.array());
                }
            }
            return;
        }
        if (p.session != null) {
            WowBuffer pending = new WowBuffer(4);
            pending.putU32(mapId);
            p.session.send(Opcodes.SMSG_TRANSFER_PENDING, pending.array());
            WowBuffer nw = new WowBuffer(20);
            nw.putU32(mapId);
            nw.putFloat(x);
            nw.putFloat(y);
            nw.putFloat(z);
            nw.putFloat(o);
            p.session.send(Opcodes.SMSG_NEW_WORLD, nw.array());
            p.session.forgetSeen();
            p.teleportPending = true;
        }
        GameMap old = world.map(p.mapId, p.instanceId);
        old.remove(p);
        p.mapId = mapId;
        p.instanceId = world.instances.enter(p, mapId);
        p.relocate(x, y, z, o);
        world.map(mapId, p.instanceId).add(p);
    }
}
