package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/**
 * The quest log, and the quests that a character has finished ({@code character_quest}, its progress, and
 * {@code character_finished_quest}). A quest that can be done again can be in both.
 *
 * <p>Changes when: a quest in the log has to remember something else.
 * <p>Works with: {@link Content} (the states of a quest, and the fields of the log), {@link SavedRows} (skips what did
 * not change).
 */
final class QuestStatusPersist {

    /** Of creatures and objects, and of items, per quest. */
    private static final int COUNTS = 4;
    private static final SavedRows.Table QUESTS =
            SavedRows.Table.of("character_quest", 1, "quest_id", "state", "event_done");
    private static final SavedRows.Table PROGRESS =
            SavedRows.Table.of("character_quest_progress", 3, "quest_id", "kind", "slot", "progress");
    private static final SavedRows.Table FINISHED = SavedRows.Table.of("character_finished_quest", 1, "quest_id");
    private static final String OBJECTIVE = "objective";
    private static final String ITEM = "item";

    private QuestStatusPersist() {
    }

    static void write(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> quests = new ArrayList<>();
        List<List<Object>> progress = new ArrayList<>();
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int quest = p.questLogId[slot];
            if (quest == 0) {
                continue;
            }
            quests.add(List.of(quest, state(p.questLogState[slot]), p.questLogEvent[slot] ? 1 : 0));
            for (int i = 0; i < COUNTS; i++) {
                progress(progress, quest, OBJECTIVE, i, p.questLogCounts[slot][i]);
                progress(progress, quest, ITEM, i, p.questLogItemCount[slot][i]);
            }
        }
        saved.write(c, Guid.low(p.guid), new SavedRows.Rows(QUESTS, quests), new SavedRows.Rows(PROGRESS, progress));
        saved.write(c, FINISHED, Guid.low(p.guid), p.rewardedQuests.stream().map(List::<Object>of).toList());
    }

    private static void progress(List<List<Object>> rows, int quest, String kind, int index, int count) {
        if (count != 0) {
            rows.add(List.of(quest, kind, index + 1, count));
        }
    }

    static void load(Connection c, Player p) throws Exception {
        Map<Integer, Integer> slots = new HashMap<>();
        each(c, p, "SELECT quest_id FROM character_finished_quest WHERE character_id = ?",
                rs -> p.rewardedQuests.add(rs.getInt(1)));
        each(c, p, "SELECT quest_id, state, event_done FROM character_quest WHERE character_id = ? ORDER BY quest_id",
                rs -> {
                    int slot = slots.size();
                    if (slot < p.questLogId.length) {
                        slots.put(rs.getInt(1), slot);
                        p.questLogId[slot] = rs.getInt(1);
                        p.questLogState[slot] = state(rs.getString(2));
                        p.questLogEvent[slot] = rs.getInt(3) != 0;
                    }
                });
        each(c, p, "SELECT quest_id, kind, slot, progress FROM character_quest_progress WHERE character_id = ?", rs -> {
            Integer slot = slots.get(rs.getInt(1));
            if (slot != null) {
                int[][] counts = OBJECTIVE.equals(rs.getString(2)) ? p.questLogCounts : p.questLogItemCount;
                counts[slot][rs.getInt(3) - 1] = rs.getInt(4);
            }
        });
        Content.syncQuestLogFields(p);
    }

    private interface Row {
        void read(ResultSet rs) throws SQLException;
    }

    private static void each(Connection c, Player p, String sql, Row row) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    row.read(rs);
                }
            }
        }
    }

    static String state(int logState) {
        return switch (logState) {
            case Content.QUEST_STATE_COMPLETE -> "complete";
            case Content.QUEST_STATE_FAIL -> "failed";
            default -> "active";
        };
    }

    static int state(String stored) {
        return switch (stored) {
            case "complete" -> Content.QUEST_STATE_COMPLETE;
            case "failed" -> Content.QUEST_STATE_FAIL;
            default -> 0;
        };
    }
}
