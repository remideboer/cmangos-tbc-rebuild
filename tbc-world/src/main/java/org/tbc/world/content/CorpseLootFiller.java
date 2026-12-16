package org.tbc.world.content;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.LootSlot;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** CMaNGOS Loot::FillLoot for creature corpses. */
final class CorpseLootFiller {
    private final Map<Integer, CreatureTemplate> creatures;
    private final Map<Integer, List<LootRow>> creatureLoot;
    private final Map<Integer, ItemTemplate> items;
    private final Map<Integer, QuestTemplate> quests;

    CorpseLootFiller(Map<Integer, CreatureTemplate> creatures,
                     Map<Integer, List<LootRow>> creatureLoot,
                     Map<Integer, ItemTemplate> items,
                     Map<Integer, QuestTemplate> quests) {
        this.creatures = creatures;
        this.creatureLoot = creatureLoot;
        this.items = items;
        this.quests = quests;
    }

    /**
     * CMaNGOS Loot::FillLoot for a corpse. Negative ChanceOrQuestChance rows are quest-only
     * (LootStoreItem::needs_quest) and require {@link #hasQuestForItem}.
     */
    void fillCorpseLoot(Creature c) {
        fillCorpseLoot(c, null);
    }

    void fillCorpseLoot(Creature c, Player lootOwner) {
        if (c == null) {
            return;
        }
        c.lootGold = 0;
        c.lootItems.clear();
        CreatureTemplate t = creatures.get(c.entry);
        int lootId = c.entry;
        int minG = 0;
        int maxG = 0;
        if (t != null) {
            if (t.lootId() != 0) {
                lootId = t.lootId();
            }
            minG = t.minLootGold();
            maxG = t.maxLootGold();
        }
        if (maxG < minG) {
            maxG = minG;
        }
        if (maxG > 0) {
            c.lootGold = minG + ThreadLocalRandom.current().nextInt(maxG - minG + 1);
        }
        fillLootSlots(creatureLoot.get(lootId), lootOwner, c.lootItems);
    }

    private void fillLootSlots(List<LootRow> rows, Player lootOwner,
                               List<LootSlot> into) {
        if (rows == null) {
            return;
        }
        int slot = 0;
        for (LootRow row : rows) {
            if (row.minCount() < 0) {
                continue;
            }
            if (row.needsQuest()) {
                if (lootOwner == null || !hasQuestForItem(lootOwner, row.item())) {
                    continue;
                }
            }
            ItemTemplate unique = items.get(row.item());
            if (unique != null && unique.maxCount > 0 && lootOwner != null
                    && ItemStore.carried(lootOwner, row.item()) >= unique.maxCount) {
                continue;
            }
            if (row.chance() < 100f
                    && ThreadLocalRandom.current().nextFloat() * 100f >= row.chance()) {
                continue;
            }
            int count = row.minCount();
            if (row.maxCount() > row.minCount()) {
                count += ThreadLocalRandom.current().nextInt(row.maxCount() - row.minCount() + 1);
            }
            ItemTemplate it = items.get(row.item());
            int display = it != null ? it.displayId : 0;
            into.add(new LootSlot(slot, row.item(), Math.max(1, count), display));
            slot++;
        }
    }

    /**
     * CMaNGOS Player::HasQuestForItem — incomplete quest still needs this ReqItemId.
     */
    boolean hasQuestForItem(Player p, int itemId) {
        if (p == null || itemId <= 0) {
            return false;
        }
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == Content.QUEST_STATE_COMPLETE) {
                continue;
            }
            QuestTemplate q = quests.get(questId);
            if (q == null) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                if (q.reqItemId(i) == itemId && p.questLogItemCount[slot][i] < q.reqItemCount(i)) {
                    return true;
                }
            }
        }
        return false;
    }


}
