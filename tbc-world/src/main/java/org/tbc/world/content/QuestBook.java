package org.tbc.world.content;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntPredicate;

import org.tbc.world.entity.Player;

/** The {@link QuestPage} of every quest, and which quests hang together. CMaNGOS ObjectMgr::LoadQuests. */
public final class QuestBook {
    /** Conditions that only the world can judge. */
    @FunctionalInterface
    public interface Judge {
        boolean met(Player p, int condition);
    }

    private final Map<Integer, QuestPage> pages = new TreeMap<>();
    private final Map<Integer, List<Integer>> groups = new HashMap<>();
    private final Map<Integer, List<Integer>> openers = new HashMap<>();
    private final Map<Integer, List<Integer>> chain = new HashMap<>();
    private final Map<Integer, List<Integer>> leads = new HashMap<>();
    /** Groups of game events of which one runs each day. */
    public final List<List<Integer>> dailyEvents = new java.util.ArrayList<>();
    public Judge conditions = (p, condition) -> true;
    public IntPredicate activeEvent = event -> true;

    public QuestPage page(QuestTemplate q) {
        QuestPage page = pages.get(q.id());
        return page != null ? page : QuestPage.of(q);
    }

    public void put(int quest, QuestPage page) {
        remove(quest);
        pages.put(quest, page);
        QuestPage.Terms t = page.terms();
        link(groups, t.group(), quest);
        link(openers, Math.abs(t.next()), t.next() < 0 ? -quest : quest);
        link(chain, t.nextInChain(), quest);
        link(leads, t.leadsTo(), quest);
    }

    /** One of our own quests takes the place of the one in quest_template. */
    void remove(int quest) {
        if (pages.remove(quest) != null) {
            for (Map<Integer, List<Integer>> links : List.of(groups, openers, chain, leads)) {
                links.values().forEach(all -> all.removeIf(id -> Math.abs(id) == quest));
            }
        }
    }

    private static void link(Map<Integer, List<Integer>> links, int to, int quest) {
        if (to != 0) {
            links.computeIfAbsent(to, k -> new java.util.ArrayList<>()).add(quest);
        }
    }

    /** All quests of an exclusive group. */
    List<Integer> group(int group) {
        return groups.getOrDefault(group, List.of());
    }

    /** Quests that open {@code quest}: done, or for a negative number in the log. */
    List<Integer> openersOf(int quest) {
        return openers.getOrDefault(quest, List.of());
    }

    /** Quests right before {@code quest} in a chain. */
    List<Integer> chainBefore(int quest) {
        return chain.getOrDefault(quest, List.of());
    }

    /** Quests that only show the way to {@code quest}. */
    List<Integer> leadingTo(int quest) {
        return leads.getOrDefault(quest, List.of());
    }
}
