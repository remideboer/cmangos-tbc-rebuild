package org.tbc.world.dbscript;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Player;
import org.tbc.world.escort.Escorts;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

/** Scripts of a conversation: quest accepted, quest rewarded, gossip option chosen. */
public final class TalkScripts {
    private TalkScripts() {}

    /**
     * Runs {@code handle}, which reads {@code in}, and starts the quest's script when the quest entered the log
     * ({@code accept}) or left it for the reward.
     */
    public static void quest(World world, Player p, WowBuffer in, boolean accept, Runnable handle) {
        int at = in.rpos();
        long giver = in.remaining() >= 12 ? in.getU64() : 0;
        int quest = in.remaining() >= 4 ? in.getU32() : 0;
        in.rpos(at);
        boolean before = inLog(p, quest);
        handle.run();
        if (giver == 0 || quest == 0 || inLog(p, quest) == before || before == accept) {
            return;
        }
        DbScriptData data = world.objectMgr.dbScriptData;
        GameMap map = world.map(p.mapId, p.instanceId);
        Creature npc = map.creatures.get(giver);
        Entity source = npc != null ? npc : map.gameObjects.get(giver);
        DbScripts.start(world, map, accept ? DbScriptStore.QUEST_START : DbScriptStore.QUEST_END,
                accept ? data.questStartScript(quest) : data.questEndScript(quest), source, p);
        if (accept) {
            Escorts.accepted(world, map, npc, p, quest);
        }
    }

    /** gossip_menu_option.action_script_id, after the option itself answered. */
    public static void gossip(World world, Player p, WowBuffer in, Runnable handle) {
        int at = in.rpos();
        long guid = in.remaining() >= 16 ? in.getU64() : 0;
        int menu = guid == 0 ? 0 : in.getU32();
        int option = guid == 0 ? 0 : in.getU32();
        in.rpos(at);
        GameMap map = world.map(p.mapId, p.instanceId);
        Creature npc = map.creatures.get(guid);
        boolean chosen = npc != null && !Content.outOfRange(p, npc) && p.hasGossipOption(menu, option);
        int script = chosen ? p.gossipActionScript(option) : 0;
        handle.run();
        DbScripts.start(world, map, DbScriptStore.GOSSIP, script, npc, p);
        if (chosen && map.instance != null) {
            map.instance.onGossipSelect(p, npc, menu);
        }
    }

    private static boolean inLog(Player p, int quest) {
        for (int id : p.questLogId) {
            if (id == quest) {
                return true;
            }
        }
        return false;
    }
}
