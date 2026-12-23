package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.function.BiConsumer;

/** Quest progress a script decides: Player::AreaExploredOrEventHappens and Player::FailQuest. */
final class QuestEvents {
    private QuestEvents() {}

    static void decided(QuestGiver quests, ObjectMgr mgr, Player p, GameMap map, int questId, boolean ok,
                        BiConsumer<Integer, byte[]> send) {
        if (ok) {
            happened(quests, mgr, p, map, questId, send);
        } else {
            failed(quests, p, questId, send);
        }
    }

    private static void happened(QuestGiver quests, ObjectMgr mgr, Player p, GameMap map, int questId,
                         BiConsumer<Integer, byte[]> send) {
        int slot = Content.slotOf(p, questId);
        QuestTemplate q = mgr.quest(questId);
        if (slot < 0 || q == null || p.questLogState[slot] != 0 || p.questLogCounts[slot][0] > 0) {
            return;
        }
        p.questLogCounts[slot][0] = 1;
        quests.finishObjective(p, map, slot, q, questId, send);
    }

    private static void failed(QuestGiver quests, Player p, int questId, BiConsumer<Integer, byte[]> send) {
        int slot = Content.slotOf(p, questId);
        if (slot < 0 || p.questLogState[slot] == Content.QUEST_STATE_FAIL) {
            return;
        }
        p.questLogState[slot] = Content.QUEST_STATE_FAIL;
        quests.sendLogSlot(p, slot, send);
        WowBuffer b = new WowBuffer(4);
        b.putU32(questId);
        send.accept(Opcodes.SMSG_QUESTUPDATE_FAILED, b.array());
    }
}
