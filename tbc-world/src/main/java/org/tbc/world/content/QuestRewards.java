package org.tbc.world.content;

import java.util.ArrayList;
import java.util.List;

import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Player;

/** What a quest asks at the end and what it gives. CMaNGOS Player::CanRewardQuest. */
final class QuestRewards {
    private static final int EQUIP_ERR_CANT_CARRY_MORE_OF_THIS = 17;
    private static final int EQUIP_ERR_INVENTORY_FULL = 50;

    private final ObjectMgr mgr;

    QuestRewards(ObjectMgr mgr) {
        this.mgr = mgr;
    }

    /** The items to hand over. */
    static List<QuestPage.Stack> asked(QuestTemplate q) {
        return QuestPage.stacks(q.reqItemId1(), q.reqItemCount1(), q.reqItemId2(), q.reqItemCount2(),
                q.reqItemId3(), q.reqItemCount3(), q.reqItemId4(), q.reqItemCount4());
    }

    /** The items are carried, by the player or a companion and not in the bank, and the money is there. */
    static boolean payable(Player p, QuestTemplate q) {
        return p.money >= -q.rewMoney() && asked(q).stream().allMatch(s -> held(p, s.item()) >= s.count());
    }

    private static int held(Player p, int item) {
        int held = ItemStore.inBags(p, item);
        for (Companion c : p.companions) {
            held += c == null ? 0 : ItemStore.inBags(c.snapshot(), item);
        }
        return held;
    }

    /** What the player gets with this choice. */
    List<QuestPage.Stack> given(QuestTemplate q, int choice) {
        QuestPage.Rewards rewards = mgr.questBook.page(q).rewards();
        List<QuestPage.Stack> out = new ArrayList<>();
        if (choice >= 0 && choice < rewards.choices().size()) {
            out.add(rewards.choices().get(choice));
        }
        out.addAll(rewards.items());
        return out;
    }

    /** Why the reward cannot be stored: an InventoryResult, 0 when it can. */
    int refusal(Player p, QuestTemplate q, int choice) {
        List<QuestPage.Stack> given = given(q, choice);
        for (QuestPage.Stack s : given) {
            ItemTemplate t = mgr.item(s.item());
            if (t != null && t.maxCount > 0 && ItemStore.carried(p, s.item()) + s.count() > t.maxCount) {
                return EQUIP_ERR_CANT_CARRY_MORE_OF_THIS;
            }
        }
        return ItemStore.hasRoomForAll(p, mgr.items, given) ? 0 : EQUIP_ERR_INVENTORY_FULL;
    }

    /** Items of the quest itself that were handed out on the way: they do not stay behind. */
    List<QuestPage.Stack> leftovers(QuestTemplate q) {
        return mgr.questBook.page(q).terms().sources().stream().filter(s -> {
            ItemTemplate t = mgr.item(s.item());
            return t != null && t.bonding == ItemBinding.QUEST_ITEM;
        }).toList();
    }

    /**
     * The choice that a companion can use. Highest item level, then quality, then sell price. {@code -1} means that
     * none fit, so the quest money is the reward.
     */
    int bestChoice(Player p, QuestTemplate q) {
        List<QuestPage.Stack> choices = mgr.questBook.page(q).rewards().choices();
        int best = -1;
        long bestScore = Long.MIN_VALUE;
        for (int i = 0; i < choices.size(); i++) {
            ItemTemplate t = mgr.item(choices.get(i).item());
            if (usable(p, t) && score(t) > bestScore) {
                bestScore = score(t);
                best = i;
            }
        }
        return best;
    }

    private static boolean usable(Player p, ItemTemplate t) {
        if (t == null || !maskAllows(t.allowableClass, p.clazz) || !maskAllows(t.allowableRace, p.race)) {
            return false;
        }
        if (t.itemClass == Player.ITEM_CLASS_WEAPON && p.weaponProficiency() != 0
                && (p.weaponProficiency() & (1 << t.subClass)) == 0) {
            return false;
        }
        return t.itemClass != Player.ITEM_CLASS_ARMOR || t.subClass == 0 || p.armorProficiency() == 0
                || (p.armorProficiency() & (1 << t.subClass)) != 0;
    }

    private static boolean maskAllows(int mask, int index) {
        return mask == -1 || (mask & (1 << (index - 1))) != 0;
    }

    private static long score(ItemTemplate t) {
        return t.itemLevel * 1_000_000L + t.quality * 10_000L + t.sellPrice;
    }
}
