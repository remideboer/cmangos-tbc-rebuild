package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;

/** character_reputation keeps quest reputation across login, including the other faction's cities. */
class ReputationPersistTest {

    @Test
    void writeThenLoadShouldKeepSilvermoonAboveTheNeutralBaseline() throws Exception {
        String url = "jdbc:h2:mem:rep_" + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL";
        try (Connection c = DriverManager.getConnection(url, "sa", "")) {
            try (Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TABLE character_reputation (
                          guid INT, faction INT, standing INT, flags INT,
                          PRIMARY KEY (guid, faction))
                        """);
            }
            Player p = alliance();
            p.reputations.applyCrossFactionNeutral(p.team);
            p.modifyReputation(ReputationMgr.FACTION_SILVERMOON, 250);
            ReputationPersist.write(c, p, new SavedRows());
            try (Statement st = c.createStatement()) {
                st.execute("INSERT INTO character_reputation (guid, faction, standing, flags) VALUES (9083, 9999, 10, 1)");
            }

            Player loaded = alliance();
            assertTrue(ReputationPersist.load(c, loaded));
            assertEquals(ReputationMgr.OPPOSING_NEUTRAL_STANDING + 250,
                    loaded.reputations.standing(ReputationMgr.LIST_SILVERMOON));
            assertEquals(250, loaded.reputationStanding(ReputationMgr.FACTION_SILVERMOON));
            assertEquals(ReputationMgr.FLAG_VISIBLE, loaded.reputations.flags(ReputationMgr.LIST_SILVERMOON));
        }
    }

    @Test
    void grantWhenNoRowsWereSavedShouldApplyRewardedQuestsOnce() {
        Player p = alliance();
        p.reputations.seedCreateDefaults(p.team);
        p.reputations.applyCrossFactionNeutral(p.team);
        p.rewardedQuests.add(8325);
        p.rewardedQuests.add(2158);
        p.rewardedQuests.add(1);
        p.rewardedQuests.add(3);
        p.reputationBackfillFromQuests = true;
        ObjectMgr mgr = new ObjectMgr();
        mgr.questExtras.put(8325, QuestExtras.reputation(ReputationMgr.FACTION_SILVERMOON, 250, 0, 0));
        mgr.questExtras.put(2158, QuestExtras.reputation(ReputationMgr.FACTION_STORMWIND, 75, 0, 0));
        mgr.questExtras.put(3, QuestExtras.reputation(ReputationMgr.FACTION_SILVERMOON, 0, 0, 0));

        ReputationPersist.grantRewardedQuestReputation(p, mgr);
        assertEquals(ReputationMgr.OPPOSING_NEUTRAL_STANDING + 250,
                p.reputations.standing(ReputationMgr.LIST_SILVERMOON));
        assertEquals(75, p.reputations.standing(ReputationMgr.LIST_STORMWIND));
        assertFalse(p.reputationBackfillFromQuests);

        ReputationPersist.grantRewardedQuestReputation(p, mgr);
        assertEquals(ReputationMgr.OPPOSING_NEUTRAL_STANDING + 250,
                p.reputations.standing(ReputationMgr.LIST_SILVERMOON));
        assertEquals(75, p.reputations.standing(ReputationMgr.LIST_STORMWIND));
    }

    @Test
    void writeWhenACityWasNeverSeededShouldSkipThatFaction() throws Exception {
        String url = "jdbc:h2:mem:reppart_" + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL";
        try (Connection c = DriverManager.getConnection(url, "sa", "")) {
            try (Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TABLE character_reputation (
                          guid INT, faction INT, standing INT, flags INT,
                          PRIMARY KEY (guid, faction))
                        """);
            }
            Player p = alliance();
            p.reputations.seedCreateDefaults(p.team);
            ReputationPersist.write(c, p, new SavedRows());
            Player loaded = alliance();
            assertTrue(ReputationPersist.load(c, loaded));
            assertFalse(loaded.reputations.occupied(ReputationMgr.LIST_SILVERMOON));
            assertTrue(loaded.reputations.occupied(ReputationMgr.LIST_STORMWIND));
        }
    }

    @Test
    void grantWhenCatalogIsMissingShouldLeaveTheBackfillPending() {
        Player p = alliance();
        p.reputationBackfillFromQuests = true;
        ReputationPersist.grantRewardedQuestReputation(p, new ObjectMgr());
        assertFalse(p.reputationBackfillFromQuests);
        p.reputationBackfillFromQuests = true;
        p.rewardedQuests.add(8325);
        ReputationPersist.grantRewardedQuestReputation(p, new ObjectMgr());
        assertTrue(p.reputationBackfillFromQuests);
        ReputationPersist.grantRewardedQuestReputation(null, new ObjectMgr());
    }

    @Test
    void loadWhenTableIsEmptyShouldReportNoRows() throws Exception {
        String url = "jdbc:h2:mem:repempty_" + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL";
        try (Connection c = DriverManager.getConnection(url, "sa", "")) {
            try (Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TABLE character_reputation (
                          guid INT, faction INT, standing INT, flags INT,
                          PRIMARY KEY (guid, faction))
                        """);
            }
            Player p = alliance();
            assertFalse(ReputationPersist.load(c, p));
        }
    }

    private static Player alliance() {
        Player p = new Player();
        p.guid = 9083;
        p.race = 1;
        p.team = ReputationMgr.TEAM_ALLIANCE;
        return p;
    }
}
