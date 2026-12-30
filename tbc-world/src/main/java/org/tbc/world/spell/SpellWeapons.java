package org.tbc.world.spell;

import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.gamedata.SpellTemplates;

import java.util.HashMap;
import java.util.Map;

/**
 * Which kinds of weapon a spell asks for, as Backstab asks for a dagger (EquippedItemSubClassMask).
 *
 * <p>Changes when: a spell can ask for something else in the hands.
 * <p>Works with: {@link SpellRules} (loads it), {@code CompanionUpgrades} (keeps the weapon that the bar needs).
 */
public final class SpellWeapons {
    private static final int WEAPON = 2;

    private final Map<Integer, Integer> kinds = new HashMap<>();

    public void put(int spell, int subClassMask) {
        kinds.put(spell, subClassMask);
    }

    /** A bit for each subclass that will do; 0 when any will. */
    public int of(int spell) {
        return kinds.getOrDefault(spell, 0);
    }

    void load(SpellTemplates spells) {
        for (SpellTemplate s : spells) {
            if (s.gear().itemClass() == WEAPON && s.gear().subClasses() != 0) {
                put(s.id(), s.gear().subClasses());
            }
        }
    }
}
