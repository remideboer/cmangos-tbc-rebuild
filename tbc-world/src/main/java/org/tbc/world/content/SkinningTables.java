package org.tbc.world.content;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** creature_template.SkinningLootId and the rows of skinning_loot_template. */
public final class SkinningTables {
    public final Map<Integer, Integer> lootIdByEntry = new HashMap<>();
    public final Map<Integer, List<LootRow>> rows = new HashMap<>();
}
