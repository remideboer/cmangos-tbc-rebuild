package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.MapCoords;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * Player::GetMover for a creature that a player possesses (Mind Control, Eyes of the Beast). MSG_MOVE_* from the client
 * has no guid: it is about the unit that the client named last in CMSG_SET_ACTIVE_MOVER (movement.md).
 */
final class PossessedMover {
    /** The server moves the creature itself, or it cannot move: Unit::IsClientControlled. */
    private static final int NOT_BY_CLIENT = Unit.UNIT_FLAG_FLEEING | Unit.UNIT_FLAG_CONFUSED | Unit.UNIT_FLAG_STUNNED;

    private PossessedMover() {
    }

    /** CMSG_SET_ACTIVE_MOVER: raw guid. */
    static void named(Player player, long guid) {
        player.charms.possessedMover = guid != 0L && player.charms.steers(guid) ? guid : 0L;
    }

    /**
     * True when {@code m} is about a possessed creature and not about the player. After the end of the spell the client
     * can send a few more of those; they count for nobody, or the player would jump to where the creature was.
     */
    static boolean moved(World world, Player player, int opcode, MovementInfo m) {
        if (player.charms.possessedMover == 0L) {
            return false;
        }
        GameMap map = world.map(player.mapId, player.instanceId);
        Creature body = map.creatures.get(player.charms.possessedMover);
        if (body == null || !player.charms.steers(body.guid) || !body.alive() || !MapCoords.valid(m.x, m.y, m.z, m.o)
                || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & NOT_BY_CLIENT) != 0) {
            return true;
        }
        float x = body.x;
        float y = body.y;
        body.relocate(m.x, m.y, m.z, m.o);
        map.reindex(body, x, y);
        body.movement = m;
        if (opcode != Opcodes.CMSG_MOVE_FALL_RESET) {
            m.stime = (int) world.nowMs();
            WowBuffer echo = new WowBuffer(64);
            m.write(echo, true, body.guid, m.stime);
            for (Player viewer : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
                if (viewer != player && viewer.session != null) {
                    viewer.session.send(opcode, echo.array());
                }
            }
        }
        return true;
    }
}
