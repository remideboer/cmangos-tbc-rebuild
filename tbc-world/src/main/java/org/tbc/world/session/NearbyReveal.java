package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.classless.CasterArmorPolicy;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.CorpseLoot;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.Gathering;
import org.tbc.world.world.World;

import java.util.List;
import java.util.Set;

/**
 * Creates nearby creatures, players, and game objects the client has not seen yet.
 *
 * <p>Changes when: it changes who or what a client should see around the player, or in how many steps it gets that.
 * <p>Works with: {@link WorldSession} (what this client has seen already), {@link UpdateBuilder} (writes the new
 * objects), {@code NpcBearing} (mounts and auras of a creature from its spawn), {@link GameObjectUse} and
 * {@link Gathering} (whether an object can be used by this player).
 */
public final class NearbyReveal {
    private static final int LOOK_EVERY_MS = 1_000;
    /** GAMEOBJECT_TYPE_TRANSPORT and GAMEOBJECT_TYPE_MO_TRANSPORT. */
    private static final Set<Integer> LIFTS = Set.of(11, GameObjectUse.TYPE_MO_TRANSPORT);

    private NearbyReveal() {}

    /** What wandered into view of a player who may be standing still, and what is too far away or invisible now. */
    static void lookAround(WorldSession s, World world) {
        Player player = s.player();
        if (player.teleportPending || world.nowMs() < player.nextLookMs) {
            return;
        }
        player.nextLookMs = world.nowMs() + LOOK_EVERY_MS;
        GameMap map = world.map(player.mapId, player.instanceId);
        List<Long> gone = s.seenGuids().stream().filter(guid -> !inRange(world, map, player, guid)).toList();
        if (!gone.isEmpty()) {
            gone.forEach(s::forgetSeen);
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.outOfRange(gone));
            s.send(pkt.opcode(), pkt.payload());
        }
        send(s, world);
    }

    /** The pet or companion of the player stays, and so does a lift, which is larger than its distance says. */
    private static boolean inRange(World world, GameMap map, Player player, long guid) {
        GameObject go = map.gameObjects.get(guid);
        if (go != null) {
            return LIFTS.contains(go.type) || player.distance2d(go) <= GameMap.VISIBILITY;
        }
        Unit u = world.maps.unitByGuid(map, guid);
        return u == player || u != null && (u.masterGuid() == player.guid
                || player.inSamePhase(u) && player.distance2d(u) <= GameMap.VISIBILITY
                && (player.gmMode || !u.separatedFrom(player)));
    }

    /** CREATE for a unit the client does not know yet, also one that sneaks and is found out. */
    public static void show(WorldSession s, Unit u, int serverTime) {
        if (s.markSeen(u.guid)) {
            create(s, u, serverTime);
        }
    }

    /** CREATE_OBJECT, and the rest of the path of a creature that is on its way. */
    private static void create(WorldSession s, Unit u, int serverTime) {
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createUnit(u, false, serverTime));
        s.send(pkt.opcode(), pkt.payload());
        if (u instanceof Creature c && !c.alive()) {
            var loot = UpdateBuilder.maybeCompress(UpdateBuilder.values(c, i -> CorpseLoot.dynamicFlagsFor(c, s.player()),
                    UpdateFields.UNIT_DYNAMIC_FLAGS));
            s.send(loot.opcode(), loot.payload());
        }
        byte[] move = u instanceof Creature c ? c.motion.underway(c) : null;
        if (move != null) {
            s.send(Opcodes.SMSG_MONSTER_MOVE, move);
        }
    }

    static void send(WorldSession s, World world) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        GameMap map = world.map(player.mapId, player.instanceId);
        int t = (int) world.nowMs();
        for (Creature c : map.creaturesNear(player, GameMap.VISIBILITY)) {
            if (s.hasSeen(c.guid) || !c.alive() && c.corpseExpireAtMs == 0) {
                continue;
            }
            org.tbc.world.world.NpcBearing.settle(world, map, c);
            if (!org.tbc.world.content.CreatureTemplateFields.visibleTo(c, player)) {
                continue;
            }
            if (isSpiritService(c) && player.alive() && !player.ghost) {
                continue;
            }
            if (!s.markSeen(c.guid)) {
                continue;
            }
            create(s, c, t);
            if ((c.npcFlags & Content.UNIT_NPC_FLAG_QUESTGIVER) != 0) {
                world.content.sendQuestGiverStatus(player, c, s::send);
            }
        }
        for (Player o : map.nearbyPlayers(player, GameMap.VISIBILITY)) {
            if (!CasterArmorPolicy.visibleTo(o, player, world.objectMgr)) {
                continue;
            }
            if (!s.markSeen(o.guid)) {
                continue;
            }
            create(s, o, t);
        }
        for (GameObject go : map.nearbyGameObjects(player, GameMap.VISIBILITY)) {
            if (!go.spawned || !s.markSeen(go.guid)) {
                continue;
            }
            boolean sparkle = !GameObjectUse.isChest(go) || Gathering.canOpen(world, player, go);
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createGameObject(go, sparkle));
            s.send(pkt.opcode(), pkt.payload());
        }
    }

    /** Unit::isSpiritService — healer or guide. */
    private static boolean isSpiritService(Creature c) {
        return (c.npcFlags & (Content.UNIT_NPC_FLAG_SPIRITHEALER | Content.UNIT_NPC_FLAG_SPIRITGUIDE)) != 0;
    }

    /** After resurrect, spirit service is invisible for alive — DestroyForPlayer. */
    static void hideSpiritService(WorldSession s, World world) {
        Player player = s.player();
        GameMap map = world.map(player.mapId, player.instanceId);
        for (long guid : s.seenGuids()) {
            Creature c = Content.creature(map, guid);
            if (c == null || !isSpiritService(c)) {
                continue;
            }
            WowBuffer d = new WowBuffer(8);
            d.putU64(guid);
            s.destroyObject(guid, d.array());
        }
    }
}
