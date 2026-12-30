package org.tbc.world.content;

import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellReagents;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

import static org.tbc.world.content.Content.*;

/**
 * Items that go in and out of the bags for a quest: what a player and the companions carry, what the giver hands over,
 * what is taken at the end (CMaNGOS Player::DestroyItemCount, CanGiveQuestSourceItemIfNeed).
 *
 * <p>Changes when: items for a quest are counted, given or taken in another way.
 * <p>Works with: {@link ObjectMgr} (room for new items), {@link SpellReagents} (empties a slot), {@link StoredItemAnnounce}
 * (shows a new item), {@link Companion} (carries a part of them).
 */
class QuestItems {
    private final ObjectMgr mgr;

    QuestItems(ObjectMgr mgr) {
        this.mgr = mgr;
    }

    static boolean hasCompanion(Player p) {
        for (Companion c : p.companions) {
            if (c != null) {
                return true;
            }
        }
        return false;
    }

    /** Owner bags plus every summoned companion. Item objectives use this sum. */
    static int groupItemCount(Player owner, int entry) {
        int has = itemCount(owner, entry);
        for (Companion c : owner.companions) {
            if (c != null) {
                has += itemCount(c.snapshot(), entry);
            }
        }
        return has;
    }

    /**
     * Take the required count once, starting with the owner, then companions.
     * A companion who holds 2 of 8 loses those 2, not another full 8.
     */
    void consumeSharedQuestItems(Player owner, QuestTemplate q, BiConsumer<Integer, byte[]> send) {
        BiConsumer<Integer, byte[]> quiet = (op, bytes) -> { };
        for (int i = 0; i < 4; i++) {
            int reqId = q.reqItemId(i);
            int left = q.reqItemCount(i);
            if (reqId <= 0) {
                continue;
            }
            left = destroyUpTo(owner, reqId, left, send);
            for (Companion c : owner.companions) {
                if (c == null || left <= 0) {
                    continue;
                }
                left = destroyUpTo(c.snapshot(), reqId, left, quiet);
            }
        }
    }

    private int destroyUpTo(Player p, int itemId, int count, BiConsumer<Integer, byte[]> send) {
        int before = itemCount(p, itemId);
        destroyItemCount(p, itemId, count, send);
        int removed = Math.max(0, before - itemCount(p, itemId));
        return count - removed;
    }

    static int itemCount(Player p, int entry) {
        int has = 0;
        for (Item it : p.items.values()) {
            if (it != null && it.entry == entry && it.count > 0) {
                has += it.count;
            }
        }
        return has;
    }

    /** Player::CanGiveQuestSourceItemIfNeed — only the shortfall is created. */
    static int sourceItemsToGive(Player p, QuestTemplate q) {
        int count = q.sourceItemCount();
        if (count <= 0) {
            return 0;
        }
        int has = 0;
        for (Item it : p.items.values()) {
            if (it.entry == q.srcItemId()) {
                has += it.count;
            }
        }
        return Math.max(0, count - has);
    }

    void storeRewardItem(Player p, int itemId, int count, LongSupplier nextItemGuid,
                                 BiConsumer<Integer, byte[]> send) {
        if (count <= 0) {
            return;
        }
        long firstGuid = nextItemGuid.getAsLong();
        if (firstGuid == 0) {
            return;
        }
        List<StoredItem> stored = mgr.storeNewItem(p, itemId, count, new LongSupplier() {
            private boolean first = true;

            @Override
            public long getAsLong() {
                if (first) {
                    first = false;
                    return firstGuid;
                }
                return nextItemGuid.getAsLong();
            }
        });
        p.dirty = true;
        for (StoredItem s : stored) {
            if (s.created()) {
                StoredItemAnnounce.send(p, s.item(), send);
            } else {
                var stack = UpdateBuilder.maybeCompress(
                        UpdateBuilder.valuesItem(s.item(), UpdateFields.ITEM_FIELD_STACK_COUNT));
                send.accept(stack.opcode(), stack.payload());
            }
        }
        stored.stream().findFirst()
                .ifPresent(s -> send.accept(Opcodes.SMSG_ITEM_PUSH_RESULT, encodePush(p, s.item(), count)));
    }

    /**
     * Player::DestroyItemCount(entry, count, update=true). Walks the carried stacks matching
     * {@code itemId}, reducing or removing until {@code count} is consumed.
     */
    public void destroyItemCount(Player p, int itemId, int count, BiConsumer<Integer, byte[]> send) {
        if (itemId <= 0 || count <= 0) {
            return;
        }
        int left = count;
        List<Item> stacks = new ArrayList<>();
        for (Item it : p.items.values()) {
            if (ItemStore.carried(it, itemId)) {
                stacks.add(it);
            }
        }
        for (Item it : stacks) {
            if (left <= 0) {
                break;
            }
            if (it.count <= left) {
                left -= it.count;
                p.items.remove(Guid.low(it.guid));
                p.dirty = true;
                SpellReagents.clearSlot(p, it, send);
            } else {
                it.count -= left;
                left = 0;
                p.dirty = true;
                var stack = UpdateBuilder.maybeCompress(
                        UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_STACK_COUNT));
                send.accept(stack.opcode(), stack.payload());
            }
        }
    }
}
