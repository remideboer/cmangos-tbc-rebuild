package org.tbc.world.content;

import java.util.Map;

/**
 * Force usable spell columns onto an item template. A zero spell id on the seed does not clear a slot.
 * When the entry is missing, the seed itself is stored.
 */
public final class UsableItemSpells {

    private UsableItemSpells() {
    }

    public static void merge(Map<Integer, ItemTemplate> items, ItemTemplate seed) {
        ItemTemplate t = items.get(seed.entry);
        if (t == null) {
            items.put(seed.entry, seed);
            return;
        }
        for (int i = 0; i < 5; i++) {
            if (seed.spellId[i] != 0) {
                t.spellId[i] = seed.spellId[i];
                t.spellTrigger[i] = seed.spellTrigger[i];
                t.spellCharges[i] = seed.spellCharges[i];
            }
        }
    }
}
