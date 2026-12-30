package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.LinkedHashMap;
import java.util.function.BiConsumer;
import java.util.function.LongFunction;

/**
 * Sends a packet to one player or to everybody who can see a unit (CMaNGOS Player::SendDirectMessage,
 * WorldObject::SendMessageToSet). Players without a connection are skipped, and {@link GameMap#nearbyPlayers} never
 * holds the unit itself. Nearly every service in this package uses it.
 *
 * <p>Changes when: it changes who gets to see what happens to a unit.
 * <p>Works with: {@link GameMap} (who is near), {@link UpdateBuilder} (writes the fields that changed).
 */
public final class Broadcaster {
    private Broadcaster() {}

    /** Send to one player when online. */
    public static void toPlayer(Player p, int opcode, byte[] payload) {
        if (p.session != null) {
            p.session.send(opcode, payload);
        }
    }

    /** Send to every online player within {@code range} of {@code u}, excluding {@code u}. */
    public static void nearby(GameMap m, Unit u, double range, int opcode, byte[] payload) {
        for (Player pl : m.nearbyPlayers(u, range)) {
            toPlayer(pl, opcode, payload);
        }
    }

    /** The client of {@code p} hears its own {@code fields}; nothing without any. */
    public static void ownValues(Player p, int... fields) {
        if (fields.length > 0) {
            var values = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, fields));
            toPlayer(p, values.opcode(), values.payload());
        }
    }

    /** Everybody near {@code u} sees its {@code fields} change. */
    static void fields(GameMap m, Unit u, int... fields) {
        var values = UpdateBuilder.maybeCompress(UpdateBuilder.values(u, fields));
        nearby(m, u, GameMap.VISIBILITY, values.opcode(), values.payload());
    }

    /** {@link #nearby} plus {@code u} itself when it is an online player. */
    public static void nearbyAndSelf(GameMap m, Unit u, double range, int opcode, byte[] payload) {
        if (u instanceof Player self) {
            toPlayer(self, opcode, payload);
        }
        nearby(m, u, range, opcode, payload);
    }

    /**
     * CMaNGOS {@code SendMessageToSet(data, true)} for combat-log / spell-go: self + nearby of
     * {@code source}, plus owners of player-controlled pets among {@code source}/{@code other}.
     */
    public static void messageToSet(GameMap m, Unit source, Unit other, double range,
                                    int opcode, byte[] payload, LongFunction<Player> playerByGuid) {
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (source instanceof Player self) {
            putViewer(viewers, self);
        }
        if (other instanceof Player otherPlayer) {
            putViewer(viewers, otherPlayer);
        }
        if (m != null && source != null) {
            for (Player pl : m.nearbyPlayers(source, range)) {
                putViewer(viewers, pl);
            }
        }
        putPetOwner(viewers, source, playerByGuid);
        putPetOwner(viewers, other, playerByGuid);
        for (Player pl : viewers.values()) {
            pl.session.send(opcode, payload);
        }
    }

    /** {@link #messageToSet} resolving pet owners from {@link GameMap#players}. */
    public static void messageToSet(GameMap m, Unit source, Unit other, double range,
                                    int opcode, byte[] payload) {
        messageToSet(m, source, other, range, opcode, payload,
                guid -> m == null ? null : m.players.get(guid));
    }

    /** {@link #messageToSet} as a sink for engines that emit through a {@code BiConsumer}. */
    public static BiConsumer<Integer, byte[]> messageToSetSink(GameMap m, Unit source, Unit other,
                                                               double range) {
        return messageToSetSink(m, source, other, range, null);
    }

    /**
     * Like {@link #messageToSetSink(GameMap, Unit, Unit, double)}, and when the source player has no
     * session (unit-test capture sinks), also invoke {@code fallback}.
     */
    public static BiConsumer<Integer, byte[]> messageToSetSink(GameMap m, Unit source, Unit other,
                                                               double range,
                                                               BiConsumer<Integer, byte[]> fallback) {
        return (op, payload) -> {
            messageToSet(m, source, other, range, op, payload);
            if (fallback != null && (!(source instanceof Player pl) || pl.session == null)) {
                fallback.accept(op, payload);
            }
        };
    }

    /** One player's send as a sink; a silent sink when offline. */
    public static BiConsumer<Integer, byte[]> sink(Player p) {
        return p.session != null ? p.session::send : (op, payload) -> { };
    }

    /** One player's send as a sink; {@code null} when offline (for engines that treat null as "no client"). */
    public static BiConsumer<Integer, byte[]> sinkOrNull(Player p) {
        return p.session != null ? p.session::send : null;
    }

    /** {@link #nearbyAndSelf} as a sink for engines that emit through a {@code BiConsumer}. */
    public static BiConsumer<Integer, byte[]> nearbyAndSelfSink(GameMap m, Unit u, double range) {
        return (op, payload) -> nearbyAndSelf(m, u, range, op, payload);
    }

    private static void putViewer(LinkedHashMap<Long, Player> viewers, Player pl) {
        if (pl != null && pl.session != null) {
            viewers.put(pl.guid, pl);
        }
    }

    private static void putPetOwner(LinkedHashMap<Long, Player> viewers, Unit u,
                                    LongFunction<Player> playerByGuid) {
        if (!(u instanceof Creature c) || !c.playerControlledPet || playerByGuid == null) {
            return;
        }
        long ownerGuid = c.masterGuid();
        if (ownerGuid == 0) {
            return;
        }
        putViewer(viewers, playerByGuid.apply(ownerGuid));
    }
}
