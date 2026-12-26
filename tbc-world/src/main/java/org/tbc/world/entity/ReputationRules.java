package org.tbc.world.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the world database says about reputation: where everyone begins with a faction, who shares in a gain, and what a
 * kill or a quest is worth. CMaNGOS FactionEntry, RepSpilloverTemplate, RepRewardRate and ReputationOnKillEntry.
 */
public final class ReputationRules {
    /** Without a database only the cities of {@link ReputationMgr} exist. */
    public static final ReputationRules NONE = new ReputationRules();
    public static final int CAP = 42_999;
    private static final int HATED_BY_BIRTH = -42_000;

    /** {@code races}, {@code classes}, {@code base} and {@code flags} are four columns: the first that fits counts. */
    public record Faction(int id, int list, int[] races, int[] classes, int[] base, int[] flags,
                          int parent, float takes, float gives, int maxRank) {
        int columnFor(int race, int clazz) {
            for (int i = 0; i < races.length; i++) {
                if (fits(races[i], race) && fits(classes[i], clazz)) {
                    return i;
                }
            }
            return -1;
        }

        private static boolean fits(int mask, int id) {
            return mask == 0 || id > 0 && (mask & 1 << (id - 1)) != 0;
        }

        /** Hated from the start by this race, but not by every race: a faction of the other team. */
        boolean ofTheOtherTeam(int column) {
            if (column < 0 || base[column] != HATED_BY_BIRTH) {
                return false;
            }
            for (int i = 0; i < base.length; i++) {
                if (races[i] != 0 && base[i] != HATED_BY_BIRTH) {
                    return true;
                }
            }
            return false;
        }
    }

    /** {@code faction} gets {@code rate} of the gain while its rank is at most {@code maxRank}. */
    public record Spill(int faction, float rate, int maxRank) {}

    /** How much of a gain counts, by where it came from. */
    public record Rates(float quest, float kill, float spell) {
        static final Rates FULL = new Rates(1, 1, 1);
    }

    /** What a kill is worth with one faction, up to and including {@code maxRank}; {@code parent} gets half. */
    public record Bounty(int faction, int value, int maxRank, boolean parent) {}

    /** {@code byTeam}: the first is for the Alliance, the second for the Horde. */
    public record Kill(Bounty first, Bounty second, boolean byTeam) {}

    /**
     * {@code place}: which of the five rewards of the quest. {@code max}: a quest never lifts the standing above this.
     * {@code alone}: nobody shares in it.
     */
    public record Reward(int place, int faction, int value, int max, boolean alone) {}

    /** A quest that asks for a standing: to be done ({@code goal}), or to stay below ({@code below}). */
    public record Demand(int goal, int goalValue, int below, int belowValue) {
        static final Demand NOTHING = new Demand(0, 0, 0, 0);
    }

    private final Map<Integer, Faction> factions = new HashMap<>();
    private final Map<Integer, List<Faction>> children = new HashMap<>();
    public final Map<Integer, List<Spill>> spills = new HashMap<>();
    public final Map<Integer, Rates> rates = new HashMap<>();
    public final Map<Integer, Kill> kills = new HashMap<>();
    public final Map<Integer, List<Reward>> rewards = new HashMap<>();
    public final Map<Integer, Demand> demands = new HashMap<>();

    public void put(Faction faction) {
        factions.put(faction.id(), faction);
        if (faction.parent() != 0) {
            children.computeIfAbsent(faction.parent(), id -> new java.util.ArrayList<>()).add(faction);
        }
    }

    public Faction faction(int id) {
        return factions.get(id);
    }

    public Iterable<Faction> factions() {
        return factions.values();
    }

    public int size() {
        return factions.size();
    }

    public Rates ratesOf(int faction) {
        return rates.getOrDefault(faction, Rates.FULL);
    }

    public Demand demandOf(int quest) {
        return demands.getOrDefault(quest, Demand.NOTHING);
    }

    /** Who shares in a gain with {@code id}. CMaNGOS ReputationMgr::SetReputation. */
    List<Spill> sharedWith(int id) {
        List<Spill> named = spills.get(id);
        if (named != null) {
            return named;
        }
        Faction faction = factions.get(id);
        if (faction == null) {
            return List.of();
        }
        if (children.containsKey(id)) {
            return sisters(id, id, 1);
        }
        Faction parent = factions.get(faction.parent());
        if (parent == null || faction.gives() == 0) {
            return List.of();
        }
        if (parent.list() >= 0 && (parent.flags()[0] & ReputationMgr.FLAG_TEAM_REPUTATION) != 0) {
            return List.of(new Spill(parent.id(), faction.gives(), ReputationMgr.EXALTED));
        }
        return sisters(parent.id(), id, faction.gives());
    }

    private List<Spill> sisters(int parent, int except, float rate) {
        return children.get(parent).stream().filter(f -> f.id() != except && f.takes() != 0)
                .map(f -> new Spill(f.id(), rate * f.takes(), f.maxRank())).toList();
    }
}
