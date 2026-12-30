package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.dbscript.TalkScripts;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.Forms;
import org.tbc.world.world.World;

/**
 * The packets about gossip and quests, passed on to {@code Content} (CMaNGOS QuestHandler.cpp). Sharing a quest with
 * the party is in {@link QuestShareHandler}.
 */
public final class QuestHandler {
    private QuestHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_GOSSIP_HELLO, QuestHandler::gossipHello)
                .register(Opcodes.CMSG_QUESTGIVER_HELLO, QuestHandler::gossipHello)
                .register(Opcodes.CMSG_GOSSIP_SELECT_OPTION, QuestHandler::gossipSelect)
                .register(Opcodes.CMSG_QUESTGIVER_QUERY_QUEST, QuestHandler::questQuery)
                .register(Opcodes.CMSG_QUESTGIVER_STATUS_QUERY, QuestHandler::questGiverStatusQuery)
                .register(Opcodes.CMSG_QUESTGIVER_STATUS_MULTIPLE_QUERY, QuestHandler::questGiverStatusMultiple)
                .register(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, QuestHandler::questAccept)
                .register(Opcodes.CMSG_QUESTGIVER_REQUEST_REWARD, QuestHandler::questRequestReward)
                .register(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, QuestHandler::questAskItems)
                .register(Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, QuestHandler::questComplete)
                .register(Opcodes.CMSG_QUESTLOG_REMOVE_QUEST, QuestHandler::questLogRemove);
    }

    public static void gossipHello(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        GameMap map = world.map(p.mapId, p.instanceId);
        if (!ScriptedTalks.hello(world, p, map, in)) {
            world.content.gossipHello(p, map, in, s::send);
        }
    }

    public static void gossipSelect(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        GameMap map = world.map(p.mapId, p.instanceId);
        if (!ScriptedTalks.select(world, p, map, in)) {
            TalkScripts.gossip(world, p, in, () -> world.content.gossipSelect(p, map, in, VendorHandler.window(s, world)));
        }
    }

    public static void questQuery(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.queryQuest(p, world.map(p.mapId, p.instanceId), in, s::send);
    }

    public static void questGiverStatusQuery(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.questGiverStatusQuery(p, world.map(p.mapId, p.instanceId), in, s::send);
    }

    public static void questGiverStatusMultiple(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.questGiverStatusMultiple(p, world.map(p.mapId, p.instanceId), s::send);
    }

    public static void questAccept(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        TalkScripts.accepted(world, p, in, () -> world.content.acceptQuest(p, world.map(p.mapId, p.instanceId), in,
                world::nextItemGuid, s::send, world.characters::save));
    }

    public static void questRequestReward(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.requestReward(p, world.map(p.mapId, p.instanceId), in, s::send);
    }

    public static void questAskItems(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.askItems(p, world.map(p.mapId, p.instanceId), in, s::send);
    }

    public static void questLogRemove(WorldSession s, World world, WowBuffer in) {
        world.content.removeQuest(s.player(), in, s::send, world.characters::save);
    }

    public static void questComplete(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        TalkScripts.rewarded(world, p, in, () -> world.content.completeQuest(p, world.map(p.mapId, p.instanceId),
                in, world::nextItemGuid, s::send, world.characters::save));
        // Hero 90001 teaches Battle Stance into the spellbook; apply the form same-session.
        Forms.startInBattleStance(world.spells, p);
    }
}
