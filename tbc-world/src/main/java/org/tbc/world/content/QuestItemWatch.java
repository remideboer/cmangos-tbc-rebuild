package org.tbc.world.content;

import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;

import java.util.function.BiConsumer;

/**
 * Counts for a quest what came into the bags without anyone telling the quest log: cooked, crafted or conjured, from the
 * mail, a trade, the guild bank, a buyback or another quest. Runs every step of the world, so no new way to get an item
 * can be forgotten. Looting and buying tell the log themselves and leave nothing to do here.
 *
 * <p>Changes when: other items than those in the bags count for a quest.
 * <p>Works with: {@link QuestObjectives} (counts, and finishes the quest), {@link QuestItems} and {@link ItemStore} (what
 * the player and the companions have).
 */
public final class QuestItemWatch {
    private QuestItemWatch() {
    }

    public static void attend(ObjectMgr mgr, Player p, GameMap map, BiConsumer<Integer, byte[]> send) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            QuestTemplate q = p.questLogId[slot] == 0 || p.questLogState[slot] != 0 ? null : mgr.quest(p.questLogId[slot]);
            for (int i = 0; q != null && i < 4; i++) {
                int missed = missed(p, slot, q, i);
                if (missed > 0) {
                    count(new QuestGiver(mgr).objectives, p, map, slot, q, i, missed, send);
                }
            }
        }
    }

    private static int missed(Player p, int slot, QuestTemplate q, int i) {
        int counted = p.questLogItemCount[slot][i];
        int item = q.reqItemId(i);
        if (item <= 0 || counted >= q.reqItemCount(i)) {
            return 0;
        }
        int held = QuestItems.hasCompanion(p) ? QuestItems.groupItemCount(p, item) : ItemStore.inBags(p, item);
        return held - counted;
    }

    private static void count(QuestObjectives objectives, Player p, GameMap map, int slot, QuestTemplate q, int i,
                              int missed, BiConsumer<Integer, byte[]> send) {
        if (QuestItems.hasCompanion(p)) {
            objectives.itemAddedQuestCheck(p, map, q.reqItemId(i), missed, send);
        } else {
            objectives.credit(p, map, slot, q, q.reqItemId(i), missed, send);
        }
    }
}
