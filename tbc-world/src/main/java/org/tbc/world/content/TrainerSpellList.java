package org.tbc.world.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * CMaNGOS SendTrainerList — npc_trainer rows for the entry plus npc_trainer_template via TrainerTemplateId.
 * Both lists are appended. A spell that appears on the entry and the template stays twice.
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
