package org.tbc.world.escort;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Every escort the server knows, by quest. */
final class EscortBook {
    private static final Map<Integer, List<EscortPlan>> BY_QUEST = new HashMap<>();

    static {
        KalimdorEscorts.all().forEach(EscortBook::add);
        EasternEscorts.all().forEach(EscortBook::add);
        Followers.all().forEach(EscortBook::add);
        Rivals.all().forEach(EscortBook::add);
        Triage.all().forEach(EscortBook::add);
        OutlandEscorts.all().forEach(EscortBook::add);
    }

    private EscortBook() {}

    private static void add(EscortPlan plan) {
        BY_QUEST.computeIfAbsent(plan.quest, k -> new ArrayList<>()).add(plan);
    }

    /** More than one when the world databases know different ways; the first with a way counts. */
    static List<EscortPlan> of(int quest) {
        return BY_QUEST.getOrDefault(quest, List.of());
    }

    static Map<Integer, List<EscortPlan>> all() {
        return BY_QUEST;
    }
}
