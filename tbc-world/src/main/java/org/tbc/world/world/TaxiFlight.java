package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionTravel;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ReputationPrices;
import org.tbc.world.content.TaxiNode;
import org.tbc.world.content.TaxiRoutes;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.TaxiRide;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.MountHandler;
import org.tbc.world.session.TaxiHandler;
import org.tbc.world.spell.CastInterrupt;

import java.util.ArrayList;
import java.util.List;

/**
 * Player::ActivateTaxiPathTo and TaxiMovementGenerator: flights of flight masters, scripts and spells.
 *
 * <p>Changes when: a flight takes off, goes on after a stop, or ends in another way. The window of the flight master
 * is in {@link TaxiHandler}.
 * <p>Works with: {@link TaxiRoutes} (the way through the air), {@link TaxiRide} (where the player is on it),
 * {@link CompanionTravel} (companions fly along), {@link ReputationPrices} (the fare), {@link Broadcaster} (shows the
 * flight).
 */
public final class TaxiFlight {
    /** SharedDefines.h ActivateTaxiReply. */
    public static final int NO_SUCH_PATH = 2;
    public static final int NOT_ENOUGH_MONEY = 3;
    public static final int TOO_FAR_AWAY = 4;
    public static final int BUSY = 7;
    public static final int ALREADY_MOUNTED = 8;

    /** MoveSplineFlag: a curve through absolute points, and the running gait. */
    private static final int FLYING = 0x200;
    private static final int UNIT_FLAG_CLIENT_CONTROL_LOST = 0x4;
    private static final int UNIT_FLAG_TAXI_FLIGHT = 0x100000;
    /** (2 x INTERACTION_DISTANCE) to the third, compared with a squared distance as CMaNGOS does. */
    private static final double MAX_START_DISTANCE_SQUARED = 1000;
    private static final int REVEAL_MS = 500;
    private static final int ALLIANCE = 469;
    private static int splineIds = 1;

    private TaxiFlight() {}

    /** A script or spell sends the player along one TaxiPath.dbc row, free of charge. */
    public static boolean byPath(World world, Player p, int pathId) {
        TaxiRoutes.Route route = world.objectMgr.taxiRoutes.route(pathId);
        if (route == null) {
            return false;
        }
        if (p.taxiRide == null && !p.inCombat && p.session != null) {
            MountHandler.cancelMountAura(p.session, world);
            CastInterrupt.stop(world.spells, p);
        }
        return start(world, p, List.of(route), 0);
    }

    /** A flight master sends the player along {@code nodes} for the price of each part; its friends pay less. */
    public static boolean byNodes(World world, Player p, Creature master, List<Integer> nodes) {
        List<TaxiRoutes.Route> routes = new ArrayList<>();
        float discount = ReputationPrices.rate(world.objectMgr, p, master);
        int price = 0;
        for (int i = 0; i + 1 < nodes.size(); i++) {
            TaxiRoutes.Route route = world.objectMgr.taxiRoutes.between(nodes.get(i), nodes.get(i + 1));
            if (route == null) {
                return refuse(p, NO_SUCH_PATH);
            }
            routes.add(route);
            price += (int) (route.price() * discount);
        }
        if (routes.isEmpty()) {
            return refuse(p, NO_SUCH_PATH);
        }
        return p.mounted ? refuse(p, ALREADY_MOUNTED) : start(world, p, routes, price);
    }

    private static boolean start(World world, Player p, List<TaxiRoutes.Route> routes, int price) {
        if (p.inCombat) {
            return refuse(p, BUSY);
        }
        if (p.taxiRide != null || !p.alive()
                || (p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & UNIT_FLAG_CLIENT_CONTROL_LOST) != 0) {
            return false;
        }
        TaxiNode from = world.objectMgr.taxiNodes.get(routes.getFirst().from());
        if (from == null) {
            return refuse(p, NO_SUCH_PATH);
        }
        boolean placed = from.x() != 0 || from.y() != 0 || from.z() != 0;
        if (placed && (from.mapId() != p.mapId || squared(p, from) > MAX_START_DISTANCE_SQUARED)) {
            return refuse(p, TOO_FAR_AWAY);
        }
        List<float[]> line = line(world, p, routes);
        if (line.size() < 2) {
            return refuse(p, NO_SUCH_PATH);
        }
        if (p.money < price) {
            return refuse(p, NOT_ENOUGH_MONEY);
        }
        reply(p, 0);
        if (price > 0) {
            p.setMoney(p.money - price);
            var coins = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
            Broadcaster.toPlayer(p, coins.opcode(), coins.payload());
        }
        takeOff(world, p, routes, new TaxiRide(line, routes.getLast().to()));
        return true;
    }

    /** The player's own place, then the points of every route on this map. */
    private static List<float[]> line(World world, Player p, List<TaxiRoutes.Route> routes) {
        List<float[]> out = new ArrayList<>();
        out.add(new float[] {p.x, p.y, p.z});
        for (TaxiRoutes.Route route : routes) {
            boolean first = true;
            for (TaxiRoutes.Point point : world.objectMgr.taxiRoutes.line(route.id())) {
                if (point.mapId() != p.mapId) {
                    return out;
                }
                if (!first) {
                    out.add(new float[] {point.x(), point.y(), point.z()});
                }
                first = false;
            }
        }
        return out;
    }

    private static void takeOff(World world, Player p, List<TaxiRoutes.Route> routes, TaxiRide ride) {
        p.taxiRide = ride;
        p.startTaxiFlight(routes.getFirst().id());
        int mount = world.objectMgr.taxiRoutes.mountCreature(routes.getFirst().from(), p.team == ALLIANCE);
        CreatureTemplate look = world.objectMgr.creature(mount);
        p.mount(look == null ? 0 : look.display(), true);
        p.setInt(UpdateFields.UNIT_FIELD_FLAGS, p.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                | UNIT_FLAG_CLIENT_CONTROL_LOST | UNIT_FLAG_TAXI_FLIGHT);
        p.charms.updateClientControl(p, false);
        show(world, p);
        GameMap map = world.map(p.mapId, p.instanceId);
        Broadcaster.nearbyAndSelf(map, p, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, packet(p, ride));
    }

    /** SMSG_MONSTER_MOVE with a Catmull-Rom path: every point after the start, uncompressed. */
    private static byte[] packet(Player p, TaxiRide ride) {
        WowBuffer b = new WowBuffer(48 + ride.points.size() * 12);
        b.putPackedGuid(p.guid);
        b.putFloat(p.x);
        b.putFloat(p.y);
        b.putFloat(p.z);
        b.putU32(++splineIds);
        b.putU8(TaxiHandler.MONSTER_MOVE_NORMAL);
        b.putU32(TaxiHandler.SPLINE_FLAG_RUNMODE | FLYING);
        b.putU32(ride.durationMs);
        b.putU32(ride.points.size());
        for (float[] point : ride.points) {
            b.putFloat(point[0]);
            b.putFloat(point[1]);
            b.putFloat(point[2]);
        }
        return b.array();
    }

    public static void tick(World world, GameMap map, int diff) {
        for (Player p : map.players.values()) {
            if (p.taxiRide == null) {
                // SPELL_EFFECT_SEND_TAXI only leaves the number of its path.
                if (p.taxiPath != 0 && world.objectMgr.taxiRoutes.route(p.taxiPath) != null) {
                    int path = p.taxiPath;
                    p.clearTaxiFlight();
                    byPath(world, p, path);
                }
                continue;
            }
            fly(world, map, p, diff);
        }
    }

    private static void fly(World world, GameMap map, Player p, int diff) {
        TaxiRide ride = p.taxiRide;
        float[] before = ride.place();
        if (p.x != before[0] || p.y != before[1] || !p.alive()) {
            // Someone else moved the player: no flight any more.
            end(world, p);
            CompanionTravel.land(world, p);
            return;
        }
        ride.elapsedMs += diff;
        float[] now = ride.place();
        float ox = p.x;
        float oy = p.y;
        p.relocate(now[0], now[1], now[2], now[3]);
        map.reindex(p, ox, oy);
        if (ride.over()) {
            int destination = ride.destination;
            end(world, p);
            TaxiNode to = world.objectMgr.taxiNodes.get(destination);
            if (to != null) {
                Teleports.teleport(world, p, to.mapId(), to.x(), to.y(), to.z(), p.o);
            }
            CompanionTravel.land(world, p);
            return;
        }
        ride.revealInMs -= diff;
        if (ride.revealInMs <= 0 && p.session != null) {
            ride.revealInMs = REVEAL_MS;
            p.session.revealNearby(world);
        }
    }

    private static void end(World world, Player p) {
        grounded(p);
        p.charms.updateClientControl(p, true);
        show(world, p);
    }

    private static void grounded(Player p) {
        p.taxiRide = null;
        p.clearTaxiFlight();
        p.mount(0, false);
        p.setInt(UpdateFields.UNIT_FIELD_FLAGS, p.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                & ~(UNIT_FLAG_CLIENT_CONTROL_LOST | UNIT_FLAG_TAXI_FLIGHT));
    }

    /** Leaving the game in the air: the character waits at the end of its flight. */
    public static void leaveWorld(World world, Player p) {
        if (p.taxiRide == null) {
            return;
        }
        TaxiNode to = world.objectMgr.taxiNodes.get(p.taxiRide.destination);
        grounded(p);
        if (to != null && to.mapId() == p.mapId) {
            float ox = p.x;
            float oy = p.y;
            p.relocate(to.x(), to.y(), to.z(), p.o);
            world.map(p.mapId, p.instanceId).reindex(p, ox, oy);
        }
        CompanionTravel.land(world, p);
    }

    private static void show(World world, Player p) {
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_FLAGS,
                UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        Broadcaster.nearbyAndSelf(world.map(p.mapId, p.instanceId), p, GameMap.VISIBILITY, pkt.opcode(), pkt.payload());
    }

    private static double squared(Player p, TaxiNode n) {
        double dx = n.x() - p.x;
        double dy = n.y() - p.y;
        double dz = n.z() - p.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean refuse(Player p, int reason) {
        reply(p, reason);
        return false;
    }

    private static void reply(Player p, int code) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(code);
        Broadcaster.toPlayer(p, Opcodes.SMSG_ACTIVATETAXIREPLY, b.array());
    }
}
