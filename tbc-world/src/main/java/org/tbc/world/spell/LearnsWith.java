package org.tbc.world.spell;

import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.SpellTemplate;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Spells that come and go with another spell (CMaNGOS SpellMgr::LoadSpellLearnSpells): the talent Mangle teaches the
 * bear and the cat form of it. From {@code spell_learn_spell} and the learn effects in {@code spell_template}.
 */
public final class LearnsWith {
    private final Map<Integer, Set<Integer>> taught = new HashMap<>();

    public void put(int spell, int alsoTaught) {
        if (alsoTaught > 0) {
            taught.computeIfAbsent(spell, k -> new LinkedHashSet<>()).add(alsoTaught);
        }
    }

    public Set<Integer> of(int spell) {
        return taught.getOrDefault(spell, Set.of());
    }

    void load(GameData data) {
        for (int i = 0; i < SpellTemplate.EFFECTS; i++) {
            for (SpellTemplate s : data.spells()) {
                if (s.effect(i).kind() == SpellEngine.EFFECT_LEARN_SPELL) {
                    put(s.id(), s.effect(i).trigger());
                }
            }
        }
        data.tables().taught().forEach(t -> put(t.spell(), t.also()));
    }
}
