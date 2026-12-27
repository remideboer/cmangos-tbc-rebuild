package org.tbc.world.events;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Of a group of game events one runs each day, such as the fishing quest of the day. CMaNGOS
 * World::GenerateEventGroupEvents draws and stores it; here the day decides, so a restart keeps it.
 */
final class DailyEvents {
    private DailyEvents() {}

    static List<Integer> of(Collection<List<Integer>> groups, long day) {
        List<Integer> out = new ArrayList<>();
        for (List<Integer> group : groups) {
            List<Integer> events = group.stream().sorted().toList();
            out.add(events.get(new SplittableRandom(day * 100_003 + events.get(0)).nextInt(events.size())));
        }
        return out;
    }
}
