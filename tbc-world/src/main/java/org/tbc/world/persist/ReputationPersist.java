package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;

/** character_reputation rows: faction id, wire standing, flags. */
public final class ReputationPersist {
    private ReputationPersist() {
    }

    public static void write(Connection c, Player p) throws Exception {
        PreparedStatement del = c.prepareStatement("DELETE FROM character_reputation WHERE guid = ?");
        del.setInt(1, Guid.low(p.guid));
        del.executeUpdate();
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO character_reputation (guid, faction, standing, flags) VALUES (?,?,?,?)");
        for (int faction : ReputationMgr.persistedFactions()) {
            int list = ReputationMgr.listIdForFaction(faction);
            if (!p.reputations.occupied(list)) {
                continue;
            }
            ins.setInt(1, Guid.low(p.guid));
            ins.setInt(2, faction);
            ins.setInt(3, p.reputations.standing(list));
            ins.setInt(4, p.reputations.flags(list));
            ins.addBatch();
        }
        ins.executeBatch();
    }

    /** @return true when at least one faction row was loaded */
    public static boolean load(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT faction, standing, flags FROM character_reputation WHERE guid = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        boolean any = false;
        while (rs.next()) {
            int faction = rs.getInt("faction");
            int list = ReputationMgr.listIdForFaction(faction);
            if (list < 0) {
                continue;
            }
            int wire = rs.getInt("standing");
            p.reputations.put(list, rs.getInt("flags"));
            p.reputations.setStanding(list, wire);
            p.restoreEarnedReputation(faction, wire - ReputationMgr.crossFactionBaseline(p.team, faction));
            any = true;
        }
        return any;
    }

    /**
     * Characters saved before reputation was stored still have the quests.
     * Apply each rewarded quest's reputation once, after city baselines exist.
     */
    public static void grantRewardedQuestReputation(Player p, ObjectMgr mgr) {
        if (p == null || !p.reputationBackfillFromQuests || mgr == null) {
            return;
        }
        if (p.rewardedQuests.isEmpty()) {
            p.reputationBackfillFromQuests = false;
            return;
        }
        if (mgr.questExtras.isEmpty()) {
            return;
        }
        for (int questId : p.rewardedQuests) {
            QuestExtras extra = mgr.questExtras.get(questId);
            if (extra != null && extra.rewRepFaction() > 0 && extra.rewRepValue() != 0) {
                p.modifyReputation(extra.rewRepFaction(), extra.rewRepValue());
            }
        }
        p.reputationBackfillFromQuests = false;
    }
}
