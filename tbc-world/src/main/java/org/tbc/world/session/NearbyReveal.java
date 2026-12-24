package org.tbc.world.session;

import org.tbc.world.classless.CasterArmorPolicy;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.Gathering;
import org.tbc.world.world.World;

/** Creates nearby creatures, players, and game objects the client has not seen yet. */
final class NearbyReveal {
    private NearbyReveal() {}

    static void send(WorldSession s, World world) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        GameMap map = world.map(player.mapId, player.instanceId);
        int t = (int) world.nowMs();
        for (Creature c : map.nearbyCreatures(player, GameMap.VISIBILITY)) {
            if (!org.tbc.world.content.CreatureTemplateFields.visibleTo(c, player)) {
                continue;
            }
            if (WorldSession.isSpiritService(c) && player.alive() && !player.ghost) {
                continue;
            }
            if (!s.markSeen(c.guid)) {
                continue;
            }
            org.tbc.world.world.NpcBearing.settle(world, map, c);
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createUnit(c, false, t));
            s.send(pkt.opcode(), pkt.payload());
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
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createUnit(o, false, t));
            s.send(pkt.opcode(), pkt.payload());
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
}
