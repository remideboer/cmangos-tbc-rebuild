package org.tbc.world.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.tbc.world.dbscript.Condition;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.LootSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** LootTemplate::Process: what a table drops, over many rolls. */
class LootTablesTest {
    private static final int HELM = 101;
    private static final int RING = 102;
    private static final int CLOTH = 103;
    private static final int ALLIANCE_ONLY = 7;
    private static final int DURING_EVENT = 8;
    private static final int LIST = 24_001;

    private final ObjectMgr objects = new ObjectMgr();
    private final Player player = new Player();

    /** How often each item drops in {@code times} rolls. */
    private Map<Integer, Integer> drops(List<LootRow> rows, int times) {
        Map<Integer, Integer> seen = new HashMap<>();
        for (int i = 0; i < times; i++) {
            roll(rows).forEach(it -> seen.merge(it.itemId(), 1, Integer::sum));
        }
        return seen;
    }

    private List<LootSlot> roll(List<LootRow> rows) {
        List<LootSlot> out = new ArrayList<>();
        objects.loot.roll(rows, player, out);
        return out;
    }

    private static LootRow grouped(int item, float chance) {
        return new LootRow(item, chance, 1, 1, false, 1);
    }

    private static LootRow list(float chance, int times, int group) {
        return new LootRow(LIST, chance, 0, times, false, group, LIST, 0);
    }

    @Test
    void aBossDropsExactlyOneItemOfAnEqualGroup() {
        List<LootRow> boss = List.of(grouped(HELM, 0f), grouped(RING, 0f));
        Map<Integer, Integer> seen = drops(boss, 2000);
        assertEquals(2000, seen.get(HELM) + seen.get(RING));
        assertTrue(seen.get(HELM) > 850 && seen.get(HELM) < 1150, seen.toString());
    }

    @Test
    void whatTheExplicitChancesLeaveGoesToTheEqualRows() {
        Map<Integer, Integer> seen = drops(List.of(grouped(HELM, 20f), grouped(RING, 0f)), 5000);
        assertEquals(5000, seen.get(HELM) + seen.get(RING));
        assertTrue(seen.get(HELM) > 850 && seen.get(HELM) < 1150, seen.toString());
    }

    @Test
    void aGroupThatDoesNotAddUpTo100SometimesDropsNothing() {
        int helms = drops(List.of(grouped(HELM, 20f)), 5000).get(HELM);
        assertTrue(helms > 850 && helms < 1150, "" + helms);
    }

    @Test
    void aSharedListRollsAsOftenAsTheRowSays() {
        objects.loot.references.put(LIST, List.of(grouped(HELM, 0f), grouped(RING, 0f)));
        assertEquals(2, roll(List.of(list(100f, 2, 0))).size());
        assertEquals(1, roll(List.of(list(0f, 1, 1))).size(), "a group can pick a list too");
        int greens = drops(List.of(list(5f, 1, 0)), 10_000).values().stream().mapToInt(i -> i).sum();
        assertTrue(greens > 380 && greens < 620, "" + greens);
        assertEquals(0, roll(List.of(new LootRow(0, 100f, 0, 1, false, 0, 99, 0))).size(), "a list that is missing");
    }

    @Test
    void slotsAreNumberedAndTheWindowHoldsSixteen() {
        objects.loot.references.put(LIST, List.of(new LootRow(CLOTH, 100f, 2, 5)));
        List<LootSlot> loot = roll(List.of(list(100f, 30, 0)));
        assertEquals(LootTables.MAX_ITEMS, loot.size());
        var counts = new TreeSet<Integer>();
        for (int i = 0; i < 40; i++) {
            loot = roll(List.of(list(100f, 16, 0)));
            for (int slot = 0; slot < loot.size(); slot++) {
                assertEquals(slot, loot.get(slot).slot());
                counts.add(loot.get(slot).count());
            }
        }
        assertEquals(new TreeSet<>(List.of(2, 3, 4, 5)), counts);
    }

    @Test
    void anItemForTheOtherFactionLeavesTheRollToTheRest() {
        objects.dbScriptData.put(new Condition(ALLIANCE_ONLY, Condition.TEAM, 469, 0, 0, 0, 0));
        List<LootRow> group = List.of(new LootRow(HELM, 0f, 1, 1, false, 1, 0, ALLIANCE_ONLY), grouped(RING, 0f));
        player.team = 67;
        assertEquals(Map.of(RING, 200), drops(group, 200));
        player.team = 469;
        assertTrue(drops(group, 200).containsKey(HELM));
    }

    @Test
    void anEventItemDropsOnlyDuringTheEvent() {
        objects.dbScriptData.put(new Condition(DURING_EVENT, Condition.ACTIVE_GAME_EVENT, 2, 0, 0, 0, 0));
        List<LootRow> rows = List.of(new LootRow(HELM, 100f, 1, 1, false, 0, 0, DURING_EVENT));
        assertEquals(0, roll(rows).size());
        assertFalse(objects.loot.offers(rows, player));
        objects.loot.activeEvent = event -> event == 2;
        assertEquals(1, roll(rows).size());
        assertTrue(objects.loot.offers(rows, player));
    }

    @Test
    void anItemThatStartsAQuestDropsUntilThePlayerHasIt() {
        ItemTemplate letter = new ItemTemplate();
        letter.entry = HELM;
        letter.startQuest = 373;
        objects.items.put(HELM, letter);
        List<LootRow> rows = List.of(new LootRow(HELM, 100f, 1, 1));
        assertEquals(1, roll(rows).size());
        player.questLogId[3] = 373;
        assertEquals(0, roll(rows).size());
        player.questLogId[3] = 0;
        player.rewardedQuests.add(373);
        assertEquals(0, roll(rows).size());
    }

    @Test
    void aChestOffersWhatItsSharedListHolds() {
        List<LootRow> chest = List.of(list(100f, 1, 0));
        assertFalse(objects.loot.offers(null, player));
        assertFalse(objects.loot.offers(chest, player), "an empty list");
        objects.loot.references.put(LIST, List.of(new LootRow(HELM, 100f, 1, 1, true)));
        assertFalse(objects.loot.offers(chest, player), "only for a quest");
        objects.loot.references.put(LIST, List.of(grouped(HELM, 0f)));
        assertTrue(objects.loot.offers(chest, player));
    }
}
