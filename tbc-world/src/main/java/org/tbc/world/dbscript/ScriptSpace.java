package org.tbc.world.dbscript;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;

import java.util.ArrayList;
import java.util.List;

/** Distances and packet fan-out for a script source that is a player, a creature or a game object. */
final class ScriptSpace {
    /** Unit.h Gender. */
    static final int GENDER_FEMALE = 1;
    static final int GENDER_NONE = 2;

    private ScriptSpace() {}

    static double distance(Entity a, Entity b) {
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    static boolean instanced(GameMap map) {
        return map != null && map.mapId != 0 && map.mapId != 1 && map.mapId != 530;
    }

    static int gender(Unit u) {
        return u instanceof Player p ? p.gender : u.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 16 & 0xFF;
    }

    /** Players who receive a packet from {@code from}; the source itself too when it is a player. */
    static List<Player> audience(GameMap map, Entity from, double range) {
        List<Player> out = new ArrayList<>();
        for (Player p : map.players.values()) {
            boolean samePhase = !(from instanceof Unit u) || p == u || u.inSamePhase(p);
            if (samePhase && distance(p, from) <= range) {
                out.add(p);
            }
        }
        return out;
    }

    /**
     * Players in the zone of {@code from}. Creatures get no zone at spawn; the player of the script then tells it,
     * and without one a yell's range stands in for the zone.
     */
    static List<Player> zone(GameMap map, Entity from, Entity other) {
        int zone = from.zoneId == 0 && other instanceof Player p ? p.zoneId : from.zoneId;
        return zone == 0 ? audience(map, from, NpcChat.RANGE_YELL)
                : map.players.values().stream().filter(p -> p.zoneId == zone).toList();
    }

    static void send(GameMap map, Entity from, double range, int opcode, byte[] payload) {
        for (Player p : audience(map, from, range)) {
            Broadcaster.toPlayer(p, opcode, payload);
        }
    }

    static void sendFields(GameMap map, Unit u, int... fields) {
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(u, fields));
        send(map, u, GameMap.VISIBILITY, pkt.opcode(), pkt.payload());
    }

    static void sendFields(GameMap map, GameObject go, int... fields) {
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.valuesGameObject(go, fields));
        send(map, go, GameMap.VISIBILITY, pkt.opcode(), pkt.payload());
    }

    /** SMSG_DESTROY_OBJECT to everyone who has the object; it may be created again later. */
    static void destroy(GameMap map, Entity e) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(e.guid);
        for (Player p : map.players.values()) {
            if (p.session != null && p.session.hasSeen(e.guid)) {
                p.session.destroyObject(e.guid, b.array());
            }
        }
    }

    /** Fields the create packet of a creature shows to players in range. */
    static void reveal(GameMap map, Creature c, long nowMs) {
        for (Player p : audience(map, c, GameMap.VISIBILITY)) {
            if (p.session != null) {
                p.session.revealCreature(c, (int) nowMs);
            }
        }
    }

    static void emote(GameMap map, Unit u, int emote) {
        WowBuffer b = new WowBuffer(12);
        b.putU32(emote);
        b.putU64(u.guid);
        send(map, u, GameMap.VISIBILITY, Opcodes.SMSG_EMOTE, b.array());
    }
}
