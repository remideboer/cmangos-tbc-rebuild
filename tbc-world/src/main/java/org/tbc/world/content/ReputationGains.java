package org.tbc.world.content;

import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.entity.ReputationRules;
import org.tbc.world.net.wow8606.Opcodes;

/**
 * Reputation from kills, quests and spells. CMaNGOS Player::CalculateReputationGain and Player::RewardReputation.
 *
 * <p>Changes when: a kill, quest or spell has to give another standing.
 * <p>Works with: {@code KillRewardService}, {@link QuestGiver} and {@code MiscHandler} (report what a player did),
 * {@link ReputationRules} (the tables), {@link ReputationMgr} (the standings of a player).
 */
public final class ReputationGains {
    private static final int GREEN_RANGE_60 = 12;

    private ReputationGains() {}

    /** @param share the part of it that is for {@code p}: one in the number of players near, or all in a dungeon */
    public static void kill(Player p, int entry, int level, float share, BiConsumer<Integer, byte[]> send) {
        ReputationRules.Kill kill = p.reputations.rules().kills.get(entry);
        if (kill == null) {
            return;
        }
        if (!kill.byTeam() || p.team == ReputationMgr.TEAM_ALLIANCE) {
            bounty(p, kill.first(), level, share, send);
        }
        if (!kill.byTeam() || p.team != ReputationMgr.TEAM_ALLIANCE) {
            bounty(p, kill.second(), level, share, send);
        }
    }

    private static void bounty(Player p, ReputationRules.Bounty bounty, int level, float share,
                               BiConsumer<Integer, byte[]> send) {
        int faction = bounty.faction();
        if (faction == 0) {
            return;
        }
        float percent = percent(p, bounty.value(), p.reputationGains.factionReputationGainBonus(faction)) * fifths(p.level, level) / 5;
        int amount = (int) (gain(bounty.value(), percent, p.reputations.rules().ratesOf(faction).kill()) * share);
        if (p.reputations.rank(faction) <= bounty.maxRank()) {
            give(p, faction, amount, false, send);
        }
        ReputationRules.Faction known = p.reputations.rules().faction(faction);
        if (bounty.parent() && known != null && known.parent() != 0) {
            give(p, known.parent(), amount / 2, false, send);
        }
    }

    /** What is far below the player is worth a fifth less per level, down to one. */
    private static int fifths(int own, int other) {
        int greenRange = own < 60 ? own < 40 ? 4 + own / 10 : own / 5 : GREEN_RANGE_60;
        return Math.clamp(5 - (own - greenRange - other), 1, 5);
    }

    /** The rewards of a quest; {@code first} counts for a quest the reputation tables do not know. */
    public static void quest(Player p, int quest, QuestExtras first, BiConsumer<Integer, byte[]> send) {
        ReputationRules rules = p.reputations.rules();
        List<ReputationRules.Reward> rewards = rules.rewards.get(quest);
        if (rewards == null) {
            rewards = first == null || first.rewRepFaction() <= 0 ? List.of() : List.of(new ReputationRules.Reward(
                    1, first.rewRepFaction(), first.rewRepValue(), ReputationRules.CAP, false));
        }
        for (ReputationRules.Reward reward : rewards) {
            int faction = reward.faction();
            int amount = gain(reward.value(), percent(p, reward.value(), 0), rules.ratesOf(faction).quest());
            int room = Math.max(0, reward.max() - p.reputations.total(faction));
            give(p, faction, room == 0 ? 0 : Math.min(amount, room), reward.alone(), send);
        }
    }

    public static void spell(Player p, int faction, int amount, BiConsumer<Integer, byte[]> send) {
        give(p, faction, gain(amount, percent(p, amount, 0), p.reputations.rules().ratesOf(faction).spell()), false, send);
    }

    /** Auras in percent: they add to a gain and soften a loss. */
    private static float percent(Player p, int value, int bonus) {
        int auras = p.reputationGains.reputationGainBonus() + bonus;
        return Math.max(0, 100 + (value > 0 ? auras : -auras));
    }

    private static int gain(int value, float percent, float rate) {
        return (int) (value * percent * rate / 100);
    }

    private static void give(Player p, int faction, int amount, boolean alone, BiConsumer<Integer, byte[]> send) {
        if (amount == 0) {
            return;
        }
        Set<Integer> changed = p.reputations.gain(faction, amount, alone);
        p.dirty = true;
        for (int list : changed) {
            show(p, list, send);
        }
        if (!changed.isEmpty()) {
            send.accept(Opcodes.SMSG_SET_FACTION_STANDING, p.reputations.encodeStandings(changed));
        }
    }

    /** The player selects somebody of {@code faction}, or takes a quest that asks for it. */
    public static void meet(Player p, int faction, BiConsumer<Integer, byte[]> send) {
        show(p, p.reputations.slotOf(faction), send);
    }

    private static void show(Player p, int list, BiConsumer<Integer, byte[]> send) {
        if (p.reputations.show(list)) {
            WowBuffer out = new WowBuffer(4);
            out.putU32(list);
            send.accept(Opcodes.SMSG_SET_FACTION_VISIBLE, out.array());
            p.dirty = true;
        }
    }

    /** Player::SatisfyQuestReputation, for the most a quest allows. */
    static boolean mayTake(Player p, int quest) {
        ReputationRules.Demand demand = p.reputations.rules().demandOf(quest);
        return demand.below() == 0 || p.reputations.total(demand.below()) < demand.belowValue();
    }

    /** A standing that is an objective of the quest. */
    static boolean reached(Player p, int quest) {
        ReputationRules.Demand demand = p.reputations.rules().demandOf(quest);
        return demand.goal() == 0 || p.reputations.total(demand.goal()) >= demand.goalValue();
    }

    /** The objective appears in the pane when the quest is taken. */
    static void taken(Player p, int quest, BiConsumer<Integer, byte[]> send) {
        meet(p, p.reputations.rules().demandOf(quest).goal(), send);
    }
}
