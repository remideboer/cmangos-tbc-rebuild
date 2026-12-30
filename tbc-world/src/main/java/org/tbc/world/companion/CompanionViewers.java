package org.tbc.world.companion;

import org.tbc.world.combat.AutoShot;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

import java.util.LinkedHashMap;

/**
 * Sends what a companion does to everyone who can see it, and always to its owner, each client once.
 *
 * <p>Changes when: somebody else has to see the deeds of a companion. What is sent is up to the caller.
 * <p>Works with: {@link Broadcaster} (reaches the players), {@link GameMap} (who is near).
 */
public final class CompanionViewers {
    /** Owner plus players near the body, each once. */
    static void sendToViewers(World world, Player owner, Creature body, int opcode, byte[] payload) {
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (owner.session != null) {
            viewers.put(owner.guid, owner);
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        for (Player pl : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
            viewers.putIfAbsent(pl.guid, pl);
        }
        for (Player pl : viewers.values()) {
            if (pl.session != null) {
                pl.session.send(opcode, payload);
            }
        }
    }

    /**
     * Owner sink for AutoShot: null when the body's broadcast already reaches the owner, so
     * the owner gets each START / GO / sheath once (a player hunter gets them once too).
     */
    static java.util.function.BiConsumer<Integer, byte[]> ownerSink(World world, Player owner,
                                                                             Creature body) {
        if (owner.session == null) {
            return null;
        }
        GameMap bodyMap = world.mapOf(body);
        boolean reached = bodyMap == world.mapOf(owner)
                && bodyMap.nearbyPlayers(body, GameMap.VISIBILITY).contains(owner);
        return reached ? null : owner.session::send;
    }

    static LinkedHashMap<Long, Player> combatViewers(World world, Player owner, Creature body, Creature prey) {
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (owner != null) {
            viewers.put(owner.guid, owner);
        }
        if (world == null || owner == null) {
            return viewers;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        if (body != null) {
            for (Player pl : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
                viewers.putIfAbsent(pl.guid, pl);
            }
        }
        if (prey != null) {
            for (Player pl : map.nearbyPlayers(prey, GameMap.VISIBILITY)) {
                viewers.putIfAbsent(pl.guid, pl);
            }
        }
        return viewers;
    }

    /** CLEU / spell fan-out: nearby + companion owner (CMaNGOS SendMessageToSet). */
    static void sendToCombatViewers(World world, Player owner, Creature body, Creature prey,
            int opcode, byte[] payload) {
        if (world == null || owner == null || payload == null) {
            return;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        Unit source = body != null ? body : owner;
        Broadcaster.messageToSet(map, source, prey, GameMap.VISIBILITY, opcode, payload, world.maps::playerByGuid);
    }

    static LinkedHashMap<Long, Player> allyViewers(World world, Player owner, Creature body, Unit ally) {
        LinkedHashMap<Long, Player> viewers = combatViewers(world, owner, body, null);
        if (ally instanceof Player ap) {
            viewers.putIfAbsent(ap.guid, ap);
            GameMap map = world.map(owner.mapId, owner.instanceId);
            for (Player pl : map.nearbyPlayers(ap, GameMap.VISIBILITY)) {
                viewers.putIfAbsent(pl.guid, pl);
            }
        } else if (ally instanceof Creature c) {
            GameMap map = world.map(owner.mapId, owner.instanceId);
            for (Player pl : map.nearbyPlayers(c, GameMap.VISIBILITY)) {
                viewers.putIfAbsent(pl.guid, pl);
            }
        }
        return viewers;
    }

    static void sendToAllyViewers(World world, Player owner, Creature body, Unit ally,
            int opcode, byte[] payload) {
        for (Player pl : allyViewers(world, owner, body, ally).values()) {
            Broadcaster.toPlayer(pl, opcode, payload);
        }
    }

    static void broadcastMove(World world, Player owner, Creature body, byte[] spline) {
        if (spline == null) {
            return;
        }
        Broadcaster.toPlayer(owner, Opcodes.SMSG_MONSTER_MOVE, spline);
        for (Player pl : world.map(owner.mapId, owner.instanceId).nearbyPlayers(body, GameMap.VISIBILITY)) {
            if (pl == owner || pl.session == null) {
                continue;
            }
            pl.session.send(Opcodes.SMSG_MONSTER_MOVE, spline);
        }
    }

    private CompanionViewers() {
    }
}
