package org.tbc.world.content;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What a hide gives: the table for each creature ({@code creature_template.SkinningLootId}) and its rows. */
public final class SkinningTables {
    public final Map<Integer, Integer> lootIdByEntry = new HashMap<>();
    public final Map<Integer, List<LootRow>> rows = new HashMap<>();
}
