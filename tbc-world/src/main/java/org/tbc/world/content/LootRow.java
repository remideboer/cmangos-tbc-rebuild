package org.tbc.world.content;

/** One creature/GO loot template row. {@code group} 0 rolls alone; a shared group rolls once. */
public record LootRow(int item, float chance, int minCount, int maxCount, boolean needsQuest, int group) {
    /** Non-quest loot row outside a group. */
    public LootRow(int item, float chance, int minCount, int maxCount) {
        this(item, chance, minCount, maxCount, false, 0);
    }

    /** Quest or non-quest row outside a group. */
    public LootRow(int item, float chance, int minCount, int maxCount, boolean needsQuest) {
        this(item, chance, minCount, maxCount, needsQuest, 0);
    }
}
