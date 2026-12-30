package org.tbc.world.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The lessons of one trainer: those of its own and those of its template, one after the other. A spell that is in both
 * stands there twice (CMaNGOS SendTrainerList).
 */
public final class TrainerSpellList {

    private TrainerSpellList() {
    }

    public static List<TrainerSpell> spells(Map<Integer, List<TrainerSpell>> trainerSpells,
            Map<Integer, Integer> trainerTemplateId, Map<Integer, List<TrainerSpell>> trainerTemplateSpells,
            int entry) {
        List<TrainerSpell> direct = trainerSpells.getOrDefault(entry, List.of());
        int tmpl = trainerTemplateId.getOrDefault(entry, 0);
        List<TrainerSpell> fromTemplate = tmpl == 0
                ? List.of()
                : trainerTemplateSpells.getOrDefault(tmpl, List.of());
        if (direct.isEmpty()) {
            return fromTemplate;
        }
        if (fromTemplate.isEmpty()) {
            return direct;
        }
        List<TrainerSpell> merged = new ArrayList<>(direct.size() + fromTemplate.size());
        merged.addAll(direct);
        merged.addAll(fromTemplate);
        return merged;
    }
}
