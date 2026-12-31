package org.tbc.world.content;

import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** A quest in the log that asks for items: whether it is done, and how many the player and the companions have together. */
public record GroupQuest(int id, boolean done, List<Count> items) {

    /** The name is the one that the client shows. */
    public record Count(String name, int have) {
    }

    /** Counts what the group has now: {@link QuestObjectives#recountGroupItems}. */
    public static void recount(Player p, GameMap map, ObjectMgr mgr, BiConsumer<Integer, byte[]> send) {
        new QuestGiver(mgr).objectives.recountGroupItems(p, map, send);
    }

    /** The quests in the log that ask for items. */
    public static List<GroupQuest> of(Player p, ObjectMgr mgr) {
        List<GroupQuest> out = new ArrayList<>();
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            QuestTemplate q = p.questLogId[slot] == 0 ? null : mgr.quest(p.questLogId[slot]);
            if (q == null) {
                continue;
            }
            List<Count> items = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                ItemTemplate t = q.reqItemCount(i) > 0 ? mgr.item(q.reqItemId(i)) : null;
                if (t != null) {
                    items.add(new Count(t.name, p.questLogItemCount[slot][i]));
                }
            }
            if (!items.isEmpty()) {
                out.add(new GroupQuest(q.id(), p.questLogState[slot] == Content.QUEST_STATE_COMPLETE, items));
            }
        }
        return out;
    }
}
