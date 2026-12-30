package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.CrossFaction;
import org.tbc.world.Deviation;
import org.tbc.world.content.Content;
import org.tbc.world.content.FlightPaths;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.TaxiHop;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.TaxiFlight;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * The window of a flight master: which places the player knows, the price, and the start of a flight. Layout:
 * spec/03-protocol/packets/taxi.md
 *
 * <p>Changes when: the way a flight is found, chosen or paid changes. The flight itself is in {@link TaxiFlight}.
 * <p>Works with: {@link FlightPaths} (nodes, routes and prices), {@link TaxiFlight} (takes off), {@link ReputationMgr}
 * (which side a player is on), {@link CrossFaction} and {@link Deviation} (which places are open by a setting).
 */
public final class TaxiHandler {
    public static final int MONSTER_MOVE_NORMAL = 0;
    public static final int MONSTER_MOVE_STOP = 1;
    public static final int MONSTER_MOVE_FACING_SPOT = 2;
    public static final int MONSTER_MOVE_FACING_TARGET = 3;
    public static final int MONSTER_MOVE_FACING_ANGLE = 4;
    public static final int SPLINE_FLAG_RUNMODE = 0x00000100;
    /** taxi.md TaxiMaskSize. */
    public static final int TAXI_MASK_SIZE = FlightPaths.WORDS;

    private TaxiHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_TAXINODE_STATUS_QUERY, TaxiHandler::sendStatus)
                .register(Opcodes.CMSG_TAXIQUERYAVAILABLENODES, TaxiHandler::queryAvailable)
                .register(Opcodes.CMSG_ACTIVATETAXI, TaxiHandler::activate)
                .register(Opcodes.CMSG_ACTIVATETAXIEXPRESS, TaxiHandler::express);
    }

    /** CMaNGOS TaxiHandler SendTaxiStatus — GetCreature, no range/flag check. */
    public static void sendStatus(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature npc = Content.creature(world.map(p.mapId, p.instanceId), guid);
        if (npc == null) {
            return;
        }
        int curloc = FlightPaths.stop(world.objectMgr, npc, p.team);
        if (curloc == 0) {
            return;
        }
        WowBuffer out = new WowBuffer(9);
        out.putU64(guid);
        out.putU8(FlightPaths.known(world.objectMgr, p, curloc) ? 1 : 0);
        s.send(Opcodes.SMSG_TAXINODE_STATUS, out.array());
    }

    /** CMaNGOS HandleTaxiQueryAvailableNodes — interact + learn-new or menu. */
    public static void queryAvailable(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature npc = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), guid,
                Content.UNIT_NPC_FLAG_FLIGHTMASTER);
        if (npc == null) {
            return;
        }
        if (discover(p, npc, world.objectMgr, s::send)) {
            return;
        }
        sendMenu(p, npc, world.objectMgr, s::send);
    }

    /**
     * CMaNGOS SendLearnNewTaxiNode. True skips the map: this flight master is no use, or its node is new. When the animals
     * know every way, the map comes at once and the visit is only remembered, for when that setting goes off.
     */
    public static boolean discover(Player p, Creature npc, ObjectMgr mgr, BiConsumer<Integer, byte[]> send) {
        int curloc = FlightPaths.stop(mgr, npc, p.team);
        if (curloc == 0) {
            refuse(p, npc, mgr, send);
            return true;
        }
        if (p.taxiKnown(curloc)) {
            return false;
        }
        p.learnTaxi(curloc);
        if (Deviation.ALL_FLIGHT_PATHS.on()) {
            return false;
        }
        send.accept(Opcodes.SMSG_NEW_TAXI_PATH, new byte[0]);
        WowBuffer update = new WowBuffer(9);
        update.putU64(npc.guid);
        update.putU8(1);
        send.accept(Opcodes.SMSG_TAXINODE_STATUS, update.array());
        return true;
    }

    /** Custom: with neutral factions a player can talk to the flight masters of the other side, but has no routes there. */
    private static void refuse(Player p, Creature npc, ObjectMgr mgr, BiConsumer<Integer, byte[]> send) {
        boolean alliance = p.team == ReputationMgr.TEAM_ALLIANCE;
        int other = alliance ? ReputationMgr.TEAM_HORDE : ReputationMgr.TEAM_ALLIANCE;
        if (CrossFaction.enabled() && FlightPaths.stop(mgr, npc, other) != 0) {
            send.accept(Opcodes.SMSG_MESSAGECHAT, WorldSession.chatPacket(0, 0, 0, 0,
                    npc.name + " only flies for the " + (alliance ? "Horde." : "Alliance."), 0));
        }
    }

    public static void sendMenu(Player p, Creature c, ObjectMgr mgr, BiConsumer<Integer, byte[]> send) {
        byte[] payload = encodeMenu(p, c, mgr);
        if (payload == null) {
            refuse(p, c, mgr, send);
        } else {
            send.accept(Opcodes.SMSG_SHOWTAXINODES, payload);
        }
    }

    static byte[] encodeMenu(Player p, Creature c, ObjectMgr mgr) {
        if ((c.npcFlags & Content.UNIT_NPC_FLAG_FLIGHTMASTER) == 0) {
            return null;
        }
        int curloc = FlightPaths.stop(mgr, c, p.team);
        if (curloc == 0) {
            return null;
        }
        int[] mask = FlightPaths.mask(mgr, p);
        WowBuffer b = new WowBuffer(16 + TAXI_MASK_SIZE * 4);
        b.putU32(1);
        b.putU64(c.guid);
        b.putU32(curloc);
        for (int i = 0; i < TAXI_MASK_SIZE; i++) {
            b.putU32(mask[i]);
        }
        return b.array();
    }

    public static void activate(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 16) {
            return;
        }
        long guid = in.getU64();
        int from = in.getU32();
        int to = in.getU32();
        Creature npc = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), guid,
                Content.UNIT_NPC_FLAG_FLIGHTMASTER);
        if (npc == null) {
            return;
        }
        if (!FlightPaths.known(world.objectMgr, p, from) || !FlightPaths.known(world.objectMgr, p, to)) {
            WowBuffer reply = new WowBuffer(4);
            reply.putU32(Content.ERR_TAXINOTVISITED);
            s.send(Opcodes.SMSG_ACTIVATETAXIREPLY, reply.array());
            return;
        }
        if (world.objectMgr.taxiRoutes.between(from, to) != null) {
            TaxiFlight.byNodes(world, p, npc, List.of(from, to));
            return;
        }
        TaxiHop hop = world.objectMgr.taxiPaths.get(ObjectMgr.taxiKey(from, to));
        if (hop == null) {
            return;
        }
        WowBuffer ok = new WowBuffer(4);
        ok.putU32(Content.ERR_TAXIOK);
        s.send(Opcodes.SMSG_ACTIVATETAXIREPLY, ok.array());
        s.send(Opcodes.SMSG_MONSTER_MOVE, monsterMove(p, hop));
    }

    /** HandleActivateTaxiExpressOpcode: a flight over several nodes. The client's own total is not used. */
    static void express(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 16) {
            return;
        }
        Creature npc = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), in.getU64(),
                Content.UNIT_NPC_FLAG_FLIGHTMASTER);
        in.getU32();
        int count = in.getU32();
        if (npc == null
                || count < 2 || in.remaining() < count * 4L) {
            return;
        }
        List<Integer> nodes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            nodes.add(in.getU32());
        }
        if (!nodes.stream().allMatch(node -> FlightPaths.known(world.objectMgr, p, node))) {
            WowBuffer reply = new WowBuffer(4);
            reply.putU32(Content.ERR_TAXINOTVISITED);
            s.send(Opcodes.SMSG_ACTIVATETAXIREPLY, reply.array());
            return;
        }
        TaxiFlight.byNodes(world, p, npc, nodes);
    }

    static byte[] monsterMove(Player p, TaxiHop hop) {
        float dx = hop.x() - p.x;
        float dy = hop.y() - p.y;
        float dz = hop.z() - p.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        int duration = Math.max(1, (int) (dist / UpdateBuilder.RUN * 1000f));
        WowBuffer b = new WowBuffer(64);
        b.putPackedGuid(p.guid);
        b.putFloat(p.x);
        b.putFloat(p.y);
        b.putFloat(p.z);
        b.putU32(1);
        b.putU8(MONSTER_MOVE_NORMAL);
        b.putU32(SPLINE_FLAG_RUNMODE);
        b.putU32(duration);
        b.putU32(0);
        b.putFloat(hop.x());
        b.putFloat(hop.y());
        b.putFloat(hop.z());
        return b.array();
    }
}
