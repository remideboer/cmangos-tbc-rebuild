package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;

import java.util.function.BiConsumer;

/** What scripts, of whatever kind, do with the quests of a player. */
public final class ScriptedQuests {
    private final ObjectMgr mgr;
    private final QuestGiver quests;
    private final Gossip gossip;

    ScriptedQuests(ObjectMgr mgr, QuestGiver quests, Gossip gossip) {
        this.mgr = mgr;
        this.quests = quests;
        this.gossip = gossip;
    }

    /** What the quest waits for has happened, or it failed when {@code ok} is false. */
    public void decide(Player p, GameMap map, int quest, boolean ok, BiConsumer<Integer, byte[]> send) {
        QuestEvents.decided(quests, mgr, p, map, quest, ok, send);
    }

    /** One more of {@code entry} for every quest that asks for it, as after a kill. */
    public void credit(Player p, GameMap map, int entry, long guid, BiConsumer<Integer, byte[]> send) {
        quests.objectives.credit(p, map, entry, guid, send);
    }

    /** The rows of the quests of {@code c} in SMSG_GOSSIP_MESSAGE. */
    public void putRows(WowBuffer b, Player p, Creature c) {
        gossip.putQuests(b, p, c);
    }
}
