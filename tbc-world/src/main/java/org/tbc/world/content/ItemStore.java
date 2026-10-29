package org.tbc.world.content;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/** CMaNGOS CanStoreNewItem / StoreNewItem — stack then backpack. */
final class ItemStore {
    private final Map<Integer, ItemTemplate> templates;

    ItemStore(Map<Integer, ItemTemplate> templates) {
        this.templates = templates;
    }

    /**
     * CMaNGOS CanStoreNewItem / StoreNewItem: fill existing stacks up to {@code stackable}, then
     * new backpack slots. Returns each touched stack (merged or created). Missing templates are
     * treated as non-stackable (loot rows may reference entries before a seed exists).
     */
    List<StoredItem> storeNewItem(Player p, int itemId, int count, LongSupplier nextGuid) {
        List<StoredItem> out = new ArrayList<>();
        if (p == null || nextGuid == null || count <= 0) {
            return out;
        }
        ItemTemplate t = templates.get(itemId);
        int left = count;
        int maxStack = t == null ? 1 : Math.max(1, t.stackable);
        if (maxStack > 1) {
            for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END && left > 0; slot++) {
                Item existing = p.itemAt(0, slot);
                if (existing == null || existing.entry != itemId || existing.count >= maxStack) {
                    continue;
                }
                int room = maxStack - existing.count;
                int add = Math.min(room, left);
                existing.count += add;
                left -= add;
                out.add(new StoredItem(existing, add, false));
            }
        }
        while (left > 0) {
            int bagSlot = firstFreeBackpack(p);
            if (bagSlot < 0) {
                break;
            }
            int stack = Math.min(left, maxStack);
            Item it = new Item(nextGuid.getAsLong(), itemId);
            it.ownerGuid = Guid.low(p.guid);
            it.bag = 0;
            it.slot = bagSlot;
            it.count = stack;
            if (t != null) {
                it.displayId = t.displayId;
                it.quality = t.quality;
                EquippedItemBonuses.applyWeaponProto(it, t);
                it.durability = t.maxDurability;
            }
            p.items.put(Guid.low(it.guid), it);
            p.setGuid(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + bagSlot * 2,
                    Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL));
            out.add(new StoredItem(it, stack, true));
            left -= stack;
        }
        if (!out.isEmpty()) {
            p.dirty = true;
        }
        return out;
    }

    void ensureStackable(int entry, int minStack) {
        ItemTemplate t = templates.get(entry);
        if (t != null && t.stackable < minStack) {
            t.stackable = minStack;
        }
    }

    private static int firstFreeBackpack(Player p) {
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            if (p.itemAt(0, slot) == null) {
                return slot;
            }
        }
        return -1;
    }
}
