package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/**
 * The quest log, and the quests that a character has finished ({@code character_queststatus}, CMaNGOS
 * Player::_SaveQuestStatus and _LoadQuestStatus).
 *
 * <p>Changes when: a quest in the log has to remember something else.
 * <p>Works with: {@link Content} (the states of a quest, and the fields of the log), {@link SavedRows} (skips what did
 * not change).
 */
final class QuestStatusPersist {

    /** Of creatures and objects, and of items, per quest. */
    private static final int COUNTS = 4;
    private static final SavedRows.Table QUESTS =
            SavedRows.Table.of("character_queststatus", 1, "quest", "status", "rewarded", "explored", "timer",
                    "mobcount1", "mobcount2", "mobcount3", "mobcount4",
                    "itemcount1", "itemcount2", "itemcount3", "itemcount4");

    private QuestStatusPersist() {
    }

    static void write(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int quest = p.questLogId[slot];
            if (quest == 0) {
                continue;
            }
            List<Object> row = new ArrayList<>(List.of(quest, dbQuestStatus(p.questLogState[slot]), 0,
                    p.questLogEvent[slot] ? 1 : 0, 0));
            for (int i = 0; i < COUNTS; i++) {
                row.add(p.questLogCounts[slot][i]);
            }
            for (int i = 0; i < COUNTS; i++) {
                row.add(p.questLogItemCount[slot][i]);
            }
            rows.add(row);
        }
        for (int quest : p.rewardedQuests) {
            if (!questInLog(p, quest)) {
                rows.add(List.of(quest, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
            }
        }
        saved.write(c, QUESTS, Guid.low(p.guid), rows);
    }

    static void load(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT quest, status, rewarded, explored, mobcount1, mobcount2, mobcount3, mobcount4, "
                        + "itemcount1, itemcount2, itemcount3, itemcount4 FROM character_queststatus WHERE guid = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        while (rs.next()) {
            int quest = rs.getInt("quest");
            if (rs.getInt("rewarded") != 0) {
                p.rewardedQuests.add(quest);
                continue;
            }
            int slot = freeQuestSlot(p);
            if (slot < 0) {
                continue;
            }
            p.questLogId[slot] = quest;
            p.questLogState[slot] = logQuestState(rs.getInt("status"));
            p.questLogEvent[slot] = rs.getInt("explored") != 0;
            p.questLogCounts[slot][0] = rs.getInt("mobcount1");
            p.questLogCounts[slot][1] = rs.getInt("mobcount2");
            p.questLogCounts[slot][2] = rs.getInt("mobcount3");
            p.questLogCounts[slot][3] = rs.getInt("mobcount4");
            p.questLogItemCount[slot][0] = rs.getInt("itemcount1");
            p.questLogItemCount[slot][1] = rs.getInt("itemcount2");
            p.questLogItemCount[slot][2] = rs.getInt("itemcount3");
            p.questLogItemCount[slot][3] = rs.getInt("itemcount4");
        }
        Content.syncQuestLogFields(p);
    }

    /** QuestDef.h QUEST_STATUS_COMPLETE 1 / INCOMPLETE 3 / FAILED 5. */
    static int dbQuestStatus(int logState) {
        if (logState == org.tbc.world.content.Content.QUEST_STATE_COMPLETE) {
            return 1;
        }
        if (logState == org.tbc.world.content.Content.QUEST_STATE_FAIL) {
            return 5;
        }
        return 3;
    }

    static int logQuestState(int status) {
        if (status == 1) {
            return org.tbc.world.content.Content.QUEST_STATE_COMPLETE;
        }
        if (status == 5) {
            return org.tbc.world.content.Content.QUEST_STATE_FAIL;
        }
        return 0;
    }

    static boolean questInLog(Player p, int quest) {
        for (int id : p.questLogId) {
            if (id == quest) {
                return true;
            }
        }
        return false;
    }

    static int freeQuestSlot(Player p) {
        for (int i = 0; i < p.questLogId.length; i++) {
            if (p.questLogId[i] == 0) {
                return i;
            }
        }
        return -1;
    }
}
