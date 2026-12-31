package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Player;

/** The quest log and the finished quests. */
class QuestStatusPersistTest {

    @Test
    void writeThenLoadShouldRoundTripLogSlotsAndRewarded() throws Exception {
        try (DbPool db = GameDb.h2("quests"); Connection c = db.get()) {
            GameDb.character(db, 77, 1, "Owner");
            Player p = new Player();
            p.guid = 77;
            p.questLogId[3] = Content.QUEST_KOBOLD_CAMP_CLEANUP;
            p.questLogState[3] = Content.QUEST_STATE_COMPLETE;
            p.questLogCounts[3][1] = 6;
            p.questLogEvent[3] = true;
            p.questLogItemCount[3][0] = 2;
            p.rewardedQuests.add(Content.QUEST_A_THREAT_WITHIN);

            QuestStatusPersist.write(c, p, new SavedRows());
            Player loaded = new Player();
            loaded.guid = 77;
            QuestStatusPersist.load(c, loaded);

            assertEquals(Content.QUEST_KOBOLD_CAMP_CLEANUP, loaded.questLogId[0]);
            assertEquals(Content.QUEST_STATE_COMPLETE, loaded.questLogState[0]);
            assertEquals(6, loaded.questLogCounts[0][1]);
            assertTrue(loaded.questLogEvent[0], "the place that was found");
            assertEquals(2, loaded.questLogItemCount[0][0]);
            assertTrue(loaded.rewardedQuests.contains(Content.QUEST_A_THREAT_WITHIN));
        }
    }

    /** Such as one that gives reputation again and again: giving it up must not make it look new. */
    @Test
    void aFinishedQuestThatIsTakenAgainShouldStayFinished() throws Exception {
        try (DbPool db = GameDb.h2("quests"); Connection c = db.get()) {
            GameDb.character(db, 77, 1, "Owner");
            Player p = new Player();
            p.guid = 77;
            p.questLogId[0] = Content.QUEST_A_THREAT_WITHIN;
            p.questLogState[0] = Content.QUEST_STATE_FAIL;
            p.rewardedQuests.add(Content.QUEST_A_THREAT_WITHIN);
            SavedRows saved = new SavedRows();
            QuestStatusPersist.write(c, p, saved);
            Player loaded = new Player();
            loaded.guid = 77;
            QuestStatusPersist.load(c, loaded);
            assertEquals(Content.QUEST_STATE_FAIL, loaded.questLogState[0]);
            assertTrue(loaded.rewardedQuests.contains(Content.QUEST_A_THREAT_WITHIN));

            p.questLogId[0] = 0;
            QuestStatusPersist.write(c, p, saved);
            loaded = new Player();
            loaded.guid = 77;
            QuestStatusPersist.load(c, loaded);
            assertEquals(0, loaded.questLogId[0]);
            assertTrue(loaded.rewardedQuests.contains(Content.QUEST_A_THREAT_WITHIN));
        }
    }
}
