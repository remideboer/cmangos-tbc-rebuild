package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.tbc.world.CrossFaction;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.ReputationGains;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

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
        for (int[] row : p.reputations.rows()) {
            ins.setInt(1, Guid.low(p.guid));
            ins.setInt(2, row[0]);
            ins.setInt(3, row[1]);
            ins.setInt(4, row[2]);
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
            p.reputations.restore(rs.getInt("faction"), rs.getInt("standing"), rs.getInt("flags"), p.team);
            any = true;
        }
        return any;
    }

    /** The factions of the database join what the character has, for a player and for a companion. */
    public static void begin(Player p, ObjectMgr mgr) {
        boolean neutralTeams = CrossFaction.enabled();
        if (neutralTeams) {
            p.reputations.applyCrossFactionNeutral(p.team);
        }
        if (mgr != null && mgr.factions != null) {
            p.reputations.begin(mgr.factions.reputations, p.race, p.clazz, neutralTeams);
        }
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
            ReputationGains.quest(p, questId, mgr.questExtras.get(questId), (op, payload) -> { });
        }
        p.reputationBackfillFromQuests = false;
    }
}
