package org.tbc.world.dbscript;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.content.NpcAccess;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.escort.Escorts;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.function.BooleanSupplier;

/** Scripts of a conversation: quest accepted, quest rewarded, gossip option chosen. */
public final class TalkScripts {
    private TalkScripts() {}

    /** Runs {@code handle}, which reads {@code in}, and starts the quest's script when the quest entered the log. */
    public static void accepted(World world, Player p, WowBuffer in, Runnable handle) {
        int at = in.rpos();
        long giver = in.remaining() >= 12 ? in.getU64() : 0;
        int quest = in.remaining() >= 4 ? in.getU32() : 0;
        in.rpos(at);
        boolean before = inLog(p, quest);
        handle.run();
        if (giver == 0 || quest == 0 || before || !inLog(p, quest)) {
            return;
        }
        GameMap map = world.map(p.mapId, p.instanceId);
        Creature npc = map.creatures.get(giver);
        DbScripts.start(world, map, DbScriptStore.QUEST_START, world.objectMgr.dbScriptData.questStartScript(quest),
                npc != null ? npc : map.gameObjects.get(giver), p);
        Escorts.accepted(world, map, npc, p, quest);
        NpcEvents.questAccepted(npc, p, quest);
    }

    /** {@code handle} hands the quest in and tells whether that worked. Then come its script and its last gifts. */
    public static void rewarded(World world, Player p, WowBuffer in, BooleanSupplier handle) {
        int at = in.rpos();
        if (!handle.getAsBoolean()) {
            return;
        }
        in.rpos(at);
        long giver = in.getU64();
        int quest = in.getU32();
        GameMap map = world.map(p.mapId, p.instanceId);
        Creature npc = map.creatures.get(giver);
        DbScripts.start(world, map, DbScriptStore.QUEST_END, world.objectMgr.dbScriptData.questEndScript(quest),
                npc != null ? npc : map.gameObjects.get(giver), p);
        QuestGifts.give(world, map, p, npc, quest);
        NpcEvents.questRewarded(npc, p, quest);
    }

    /** gossip_menu_option.action_script_id, after the option itself answered. */
    public static void gossip(World world, Player p, WowBuffer in, Runnable handle) {
        int at = in.rpos();
        long guid = in.remaining() >= 16 ? in.getU64() : 0;
        int menu = guid == 0 ? 0 : in.getU32();
        int option = guid == 0 ? 0 : in.getU32();
        in.rpos(at);
        GameMap map = world.map(p.mapId, p.instanceId);
        Creature npc = world.content.npcs.find(p, map, guid, NpcAccess.ANY);
        boolean chosen = npc != null && p.gossip.hasGossipOption(menu, option);
        int script = chosen ? p.gossip.gossipActionScript(option) : 0;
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
