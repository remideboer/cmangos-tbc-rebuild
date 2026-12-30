package org.tbc.world.content;

import org.tbc.world.dbscript.Conditions;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.loot.SharedLoot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntPredicate;

/**
 * Rolls what a corpse, a chest or a hide holds, for the players who may look into it (CMaNGOS LootTemplate::Process).
 *
 * <p>Changes when: the chances, the groups or the conditions of loot work in another way.
 * <p>Works with: {@link ObjectMgr} (holds the tables and calls it), {@link LootRow} (one row), {@link Conditions}
 * (rows for some players only), {@link QuestTemplate} (items for a quest), {@link RandomProperties} (rolls "of the
 * Bear").
 */
public final class LootTables {
    /** LootMgr.h MAX_NR_LOOT_ITEMS, all that fits in the window of the client. */
    public static final int MAX_ITEMS = 16;

    /** reference_loot_template: lists that creatures and chests share, such as the greens of a level range. */
    public final Map<Integer, List<LootRow>> references = new HashMap<>();
    /** item_loot_template: clams, lockboxes and quest satchels. */
    public final Map<Integer, List<LootRow>> containers = new HashMap<>();
    /** disenchant_loot_template by DisenchantID, prospecting_loot_template by ore. */
    public final Map<Integer, List<LootRow>> disenchanted = new HashMap<>();
    public final Map<Integer, List<LootRow>> prospected = new HashMap<>();
    /** pickpocketing_loot_template, and which of its tables a creature entry has. */
    public final Map<Integer, List<LootRow>> pockets = new HashMap<>();
    public final Map<Integer, Integer> pocketsOf = new HashMap<>();
    /** fishing_loot_template and skill_fishing_base_level, both by area or zone. */
    public final Map<Integer, List<LootRow>> fish = new HashMap<>();
    public final Map<Integer, Integer> fishingSkill = new HashMap<>();
    /** Game events that run now, for items that only drop during one. */
    public IntPredicate activeEvent = event -> false;
    private final ObjectMgr mgr;

    LootTables(ObjectMgr mgr) {
        this.mgr = mgr;
    }

    void fillCorpse(Creature c, Player owner) {
        if (c != null) {
            fillCorpse(c, owner == null ? List.of() : List.of(owner), new HashMap<>());
        }
    }

    /** {@code rights} gets who of {@code owners} may have the item in each slot. */
    public void fillCorpse(Creature c, List<Player> owners, Map<Integer, SharedLoot.Right> rights) {
        c.clearLoot();
        CreatureTemplate t = mgr.creature(c.entry);
        int lootId = c.entry;
        if (t != null) {
            lootId = t.lootId() != 0 ? t.lootId() : c.entry;
            int max = Math.max(t.minLootGold(), t.maxLootGold());
            c.lootGold = max > 0 ? between(t.minLootGold(), max) : 0;
        }
        new Draw(owners, c.lootItems, rights).table(mgr.creatureLoot.get(lootId));
    }

    /** Rolls a whole table for one player, or for nobody in particular. */
    public void roll(List<LootRow> rows, Player owner, List<LootSlot> into) {
        new Draw(owner == null ? List.of() : List.of(owner), into, new HashMap<>()).table(rows);
    }

    /** One corpse, chest or bag being filled. An item drops when one of {@code owners} may have it. */
    private final class Draw {
        private final List<Player> owners;
        private final List<LootSlot> into;
        private final Map<Integer, SharedLoot.Right> rights;

        private Draw(List<Player> owners, List<LootSlot> into, Map<Integer, SharedLoot.Right> rights) {
            this.owners = owners;
            this.into = into;
            this.rights = rights;
        }

        /** Every loose row by itself, then one row of every group. */
        private void table(List<LootRow> rows) {
            if (rows == null) {
                return;
            }
            Map<Integer, List<LootRow>> groups = new TreeMap<>();
            for (LootRow row : rows) {
                if (row.group() > 0) {
                    groups.computeIfAbsent(row.group(), k -> new ArrayList<>()).add(row);
                } else if (possible(row) && percent() < row.chance()) {
                    drop(row);
                }
            }
            for (List<LootRow> group : groups.values()) {
                LootRow picked = pick(group);
                if (picked != null) {
                    drop(picked);
                }
            }
        }

        private boolean possible(LootRow row) {
            return owners.isEmpty() || owners.stream().anyMatch(p -> allowed(row, p));
        }

        /** LootGroup::Roll: the rows with a chance share one roll; what that leaves goes to the rows without one. */
        private LootRow pick(List<LootRow> group) {
            List<LootRow> shuffled = new ArrayList<>(group);
            Collections.shuffle(shuffled, ThreadLocalRandom.current());
            float left = percent();
            for (LootRow row : shuffled) {
                if (row.chance() > 0f && possible(row)) {
                    left -= row.chance();
                    if (left < 0f) {
                        return row;
                    }
                }
            }
            for (LootRow row : shuffled) {
                boolean twice = into.stream().anyMatch(it -> it.itemId() == row.item());
                if (row.chance() == 0f && possible(row)
                        && !(twice && ThreadLocalRandom.current().nextBoolean())) {
                    return row;
                }
            }
            return null;
        }

        private void drop(LootRow row) {
            if (row.reference() != 0) {
                for (int i = 0; i < row.maxCount(); i++) {
                    table(references.get(row.reference()));
                }
                return;
            }
            Set<Long> who = new HashSet<>();
            owners.stream().filter(p -> allowed(row, p) && wanted(row, p)).forEach(p -> who.add(p.guid));
            if (into.size() >= MAX_ITEMS || (owners.isEmpty() ? !wanted(row, null) : who.isEmpty())) {
                return;
            }
            ItemTemplate it = mgr.item(row.item());
            int property = RandomProperties.roll(it);
            rights.put(into.size(), new SharedLoot.Right(who, row.needsQuest(), row.condition() != 0));
            into.add(new LootSlot(into.size(), row.item(), Math.max(1, between(row.minCount(), row.maxCount())),
                    it == null ? 0 : it.displayId, property, property < 0 ? RandomProperties.seed(it) : 0));
        }
    }

    private boolean allowed(LootRow row, Player owner) {
        return owner == null
                || Conditions.met(mgr.dbScriptData, row.condition(), owner, null, null, activeEvent);
    }

    /** LootItem::AllowedForPlayer, and no second copy of an item that the owner can have only one of. */
    private boolean wanted(LootRow row, Player owner) {
        if (row.needsQuest() && !hasQuestForItem(owner, row.item())) {
            return false;
        }
        ItemTemplate it = mgr.item(row.item());
        if (it == null || owner == null) {
            return true;
        }
        if (it.maxCount > 0 && ItemStore.carried(owner, row.item()) >= it.maxCount) {
            return false;
        }
        return it.startQuest == 0 || !knowsQuest(owner, it.startQuest);
    }

    private static boolean knowsQuest(Player p, int quest) {
        for (int active : p.questLogId) {
            if (active == quest) {
                return true;
            }
        }
        return p.rewardedQuests.contains(quest);
    }

    /** Whether this table can hold anything for the player: a chest without it does not open. */
    public boolean offers(List<LootRow> rows, Player p) {
        for (LootRow row : rows == null ? List.<LootRow>of() : rows) {
            if (allowed(row, p) && (row.reference() == 0 ? !row.needsQuest() || hasQuestForItem(p, row.item())
                    : offers(references.get(row.reference()), p))) {
                return true;
            }
        }
        return false;
    }

    /** CMaNGOS Player::HasQuestForItem: an incomplete quest still needs this item. */
    boolean hasQuestForItem(Player p, int itemId) {
        if (p == null || itemId <= 0) {
            return false;
        }
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            QuestTemplate q = p.questLogId[slot] == 0 || p.questLogState[slot] == Content.QUEST_STATE_COMPLETE
                    ? null : mgr.quest(p.questLogId[slot]);
            for (int i = 0; q != null && i < 4; i++) {
                if (q.reqItemId(i) == itemId && p.questLogItemCount[slot][i] < q.reqItemCount(i)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static float percent() {
        return ThreadLocalRandom.current().nextFloat() * 100f;
    }

    private static int between(int min, int max) {
        return max > min ? min + ThreadLocalRandom.current().nextInt(max - min + 1) : min;
    }
}
