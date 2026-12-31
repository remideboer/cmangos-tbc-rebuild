package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.tbc.world.CrossFaction;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.ReputationGains;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/**
 * What a character stands for with each faction ({@code character_reputation}): the points and the flags, such as
 * being at war.
 */
public final class ReputationPersist {
    private static final SavedRows.Table REPUTATION =
            SavedRows.Table.of("character_reputation", 1, "faction_id", "standing", "flags");

    private ReputationPersist() {
    }

    static void write(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        for (int[] row : p.reputations.rows()) {
            rows.add(List.of(row[0], row[1], row[2]));
        }
        saved.write(c, REPUTATION, Guid.low(p.guid), rows);
    }

    /** @return true when at least one faction row was loaded */
    public static boolean load(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT faction_id, standing, flags FROM character_reputation WHERE character_id = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        boolean any = false;
        while (rs.next()) {
            p.reputations.restore(rs.getInt("faction_id"), rs.getInt("standing"), rs.getInt("flags"), p.team);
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
