package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.DeathHandler;

/**
 * MovementHandler.cpp HandleMoverRelocation: who gets below the world dies and goes to the nearest graveyard; a ghost,
 * a body and a game master only go there. The client sends more packets from below until it has read the teleport.
 */
public final class FallOutOfWorld {
    private static final float LIMIT = -500f;
    /** EnviromentalDamage DAMAGE_FALL. SendEnvironmentalDamageLog hides the server's own FALL_TO_VOID from the client. */
    private static final int DAMAGE_FALL = 2;

    private FallOutOfWorld() {
    }

    /** True when the player was below the world and is at the graveyard now. */
    public static boolean caught(World world, Player p) {
        if (p.z >= LIMIT || p.session == null) {
            return false;
        }
        if (p.alive() && !p.ghost && !p.gmMode) {
            die(world, p);
            DeathHandler.repop(p.session, world);
        } else {
            DeathHandler.toGraveyard(p.session, world);
        }
        return true;
    }

    private static void die(World world, Player p) {
        GameMap map = world.map(p.mapId, p.instanceId);
        WowBuffer log = new WowBuffer(21);
        log.putU64(p.guid);
        log.putU8(DAMAGE_FALL);
        log.putU32(p.maxHealth());
        log.putU32(0); // absorbed
        log.putU32(0); // resisted
        Broadcaster.nearbyAndSelf(map, p, GameMap.VISIBILITY, Opcodes.SMSG_ENVIRONMENTALDAMAGELOG, log.array());
        DeathHandler.killPlayer(p.session, world, false);
        MeleeHitService.haterLoses(world, map, null, p);
    }
}
