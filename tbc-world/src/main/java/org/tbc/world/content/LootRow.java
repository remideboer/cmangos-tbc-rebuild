package org.tbc.world.content;

/** One creature/GO loot template row. */
public record LootRow(int item, float chance, int minCount, int maxCount, boolean needsQuest) {
    /** Non-quest loot row. */
    public LootRow(int item, float chance, int minCount, int maxCount) {
        this(item, chance, minCount, maxCount, false);
    }
}
