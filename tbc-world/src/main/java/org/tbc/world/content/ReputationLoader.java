package org.tbc.world.content;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.ReputationRules;

/**
 * Fills {@link ReputationRules} from faction_store and the reputation tables; a missing table leaves its part empty.
 *
 * <p>Changes when: a table about factions gets another column.
 * <p>Works with: {@code WorldBootstrap} (calls it), {@link ReputationRules} (what it fills).
 */
public final class ReputationLoader {
    private static final Logger log = LoggerFactory.getLogger(ReputationLoader.class);
    private static final int COLUMNS = 4;
    private static final int QUEST_REWARDS = 5;

    private interface Row {
        void read(ResultSet rs) throws SQLException;
    }

    private ReputationLoader() {}

    public static void load(ReputationRules rules, Connection c) {
        read(c, "SELECT * FROM faction_store", rs -> rules.put(new ReputationRules.Faction(
                rs.getInt("Entry"), rs.getInt("ReputationListID"), four(rs, "BaseRepRaceMask"),
                four(rs, "BaseRepClassMask"), four(rs, "BaseRepValue"), four(rs, "ReputationFlags"),
                rs.getInt("Team"), rs.getFloat("SpilloverRateIn"), rs.getFloat("SpilloverRateOut"),
                rs.getInt("SpilloverMaxRankIn"))));
        read(c, "SELECT * FROM reputation_spillover_template", rs -> rules.spills.put(rs.getInt("faction"), spills(rs)));
        read(c, "SELECT faction, quest_rate, creature_rate, spell_rate FROM reputation_reward_rate", rs ->
                rules.rates.put(rs.getInt(1), new ReputationRules.Rates(rs.getFloat(2), rs.getFloat(3), rs.getFloat(4))));
        read(c, "SELECT * FROM creature_onkill_reputation", rs -> rules.kills.put(rs.getInt("creature_id"),
                new ReputationRules.Kill(bounty(rs, 1), bounty(rs, 2), rs.getInt("TeamDependent") != 0)));
        read(c, "SELECT entry, RepObjectiveFaction, RepObjectiveValue, RequiredMaxRepFaction, RequiredMaxRepValue, "
                + "RewRepFaction1, RewRepFaction2, RewRepFaction3, RewRepFaction4, RewRepFaction5, "
                + "RewRepValue1, RewRepValue2, RewRepValue3, RewRepValue4, RewRepValue5, "
                + "RewMaxRepValue1, RewMaxRepValue2, RewMaxRepValue3, RewMaxRepValue4, RewMaxRepValue5 "
                + "FROM quest_template", rs -> quest(rules, rs));
        // Only newer world databases have this column.
        read(c, "SELECT entry, RewFactionFlags FROM quest_template WHERE RewFactionFlags <> 0", rs -> {
            int flags = rs.getInt(2);
            rules.rewards.computeIfPresent(rs.getInt(1), (id, rewards) -> alone(rewards, flags));
        });
        log.info("reputation: {} factions, {} creatures", rules.size(), rules.kills.size());
    }

    private static void read(Connection c, String sql, Row row) {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                row.read(rs);
            }
        } catch (SQLException e) {
            log.info("reputation load skipped: {}", e.getMessage());
        }
    }

    private static int[] four(ResultSet rs, String column) throws SQLException {
        int[] out = new int[COLUMNS];
        for (int i = 0; i < COLUMNS; i++) {
            out[i] = (int) rs.getLong(column + (i + 1));
        }
        return out;
    }

    private static List<ReputationRules.Spill> spills(ResultSet rs) throws SQLException {
        List<ReputationRules.Spill> out = new ArrayList<>();
        for (int i = 1; i <= COLUMNS; i++) {
            if (rs.getInt("faction" + i) != 0) {
                out.add(new ReputationRules.Spill(rs.getInt("faction" + i), rs.getFloat("rate_" + i),
                        rs.getInt("rank_" + i)));
            }
        }
        return out;
    }

    private static ReputationRules.Bounty bounty(ResultSet rs, int i) throws SQLException {
        return new ReputationRules.Bounty(rs.getInt("RewOnKillRepFaction" + i), rs.getInt("RewOnKillRepValue" + i),
                rs.getInt("MaxStanding" + i), rs.getInt("IsTeamAward" + i) != 0);
    }

    /** Bit n: nobody shares in reward n. */
    private static List<ReputationRules.Reward> alone(List<ReputationRules.Reward> rewards, int flags) {
        return rewards.stream().map(r -> new ReputationRules.Reward(r.place(), r.faction(), r.value(), r.max(),
                (flags & 1 << (r.place() - 1)) != 0)).toList();
    }

    private static void quest(ReputationRules rules, ResultSet rs) throws SQLException {
        int id = rs.getInt("entry");
        List<ReputationRules.Reward> rewards = new ArrayList<>();
        for (int i = 1; i <= QUEST_REWARDS; i++) {
            int faction = rs.getInt("RewRepFaction" + i);
            int value = rs.getInt("RewRepValue" + i);
            if (faction != 0 && value != 0) {
                rewards.add(new ReputationRules.Reward(i, faction, value, rs.getInt("RewMaxRepValue" + i), false));
            }
        }
        if (!rewards.isEmpty()) {
            rules.rewards.put(id, rewards);
        }
        ReputationRules.Demand demand = new ReputationRules.Demand(rs.getInt("RepObjectiveFaction"),
                rs.getInt("RepObjectiveValue"), rs.getInt("RequiredMaxRepFaction"), rs.getInt("RequiredMaxRepValue"));
        if (demand.goal() != 0 || demand.below() != 0) {
            rules.demands.put(id, demand);
        }
    }
}
