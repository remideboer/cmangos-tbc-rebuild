package org.tbc.world.world;

import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.session.DeathHandler;

/**
 * MovementHandler.cpp HandleMoverRelocation: who gets below the world dies and goes to the nearest graveyard; a ghost,
 * a body and a game master only go there. The client sends more packets from below until it has read the teleport.
 */
public final class FallOutOfWorld {
    private static final float LIMIT = -500f;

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
        EnvironmentalDamage.log(map, p, EnvironmentalDamage.FALL, p.maxHealth(), 0, 0);
        DeathHandler.killPlayer(p.session, world, false);
        MeleeHitService.haterLoses(world, map, null, p);
    }
}
