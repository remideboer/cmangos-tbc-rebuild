package org.tbc.world.content;

/**
 * One row of a loot table. {@code group} 0 rolls alone; the rows of a group share one roll, and chance 0 is then an
 * equal share of what is left. {@code reference} names another table to roll {@code maxCount} times instead of an
 * item, {@code condition} the row of {@code conditions} the player must meet.
 */
public record LootRow(int item, float chance, int minCount, int maxCount, boolean needsQuest, int group,
                      int reference, int condition) {
    /** Non-quest loot row outside a group. */
    public LootRow(int item, float chance, int minCount, int maxCount) {
        this(item, chance, minCount, maxCount, false, 0);
    }

    /** Quest or non-quest row outside a group. */
    public LootRow(int item, float chance, int minCount, int maxCount, boolean needsQuest) {
        this(item, chance, minCount, maxCount, needsQuest, 0);
    }

    public LootRow(int item, float chance, int minCount, int maxCount, boolean needsQuest, int group) {
        this(item, chance, minCount, maxCount, needsQuest, group, 0, 0);
    }
}
