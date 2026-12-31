package org.tbc.world.content;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Puts items in the bags of a player: first on top of what is there, then in an empty place, and says why when it
 * does not fit (CMaNGOS Player::CanStoreNewItem, StoreNewItem).
 *
 * <p>Changes when: it changes where an item ends up, or how many of it somebody may have.
 * <p>Works with: {@link ItemTemplate} (stack size and maximum), {@link StoredItem} (what became of it),
 * {@link RandomProperties} (rolls "of the Bear"), {@link ItemVisuals} (fills in the item).
 */
public final class ItemStore {
    private static final int EQUIP_ERR_CANT_CARRY_MORE_OF_THIS = 17;
    public static final int EQUIP_ERR_INVENTORY_FULL = 50;

    private final Map<Integer, ItemTemplate> templates;

    ItemStore(Map<Integer, ItemTemplate> templates) {
        this.templates = templates;
    }

    /**
     * CMaNGOS CanStoreNewItem / StoreNewItem: fill existing stacks up to {@code stackable}, then
     * new backpack slots, then an equipped bag. Returns each touched stack (merged or created). Missing templates are
     * treated as non-stackable (loot rows may reference entries before a seed exists).
     */
    List<StoredItem> storeNewItem(Player p, int itemId, int count, LongSupplier nextGuid) {
        return storeNewItem(p, itemId, count, nextGuid, RandomProperties.roll(templates.get(itemId)));
    }

    List<StoredItem> storeNewItem(Player p, int itemId, int count, LongSupplier nextGuid, int randomProperty) {
        List<StoredItem> out = new ArrayList<>();
        if (p == null || nextGuid == null || count <= 0) {
            return out;
        }
        ItemTemplate t = templates.get(itemId);
        int left = count;
        if (t != null && t.maxCount > 0) {
            left = Math.min(left, Math.max(0, t.maxCount - carried(p, itemId)));
        }
        if (left <= 0) {
            return out;
        }
        int maxStack = t == null ? 1 : Math.max(1, t.stackable);
        if (maxStack > 1) {
            left = mergeIntoAll(p, itemId, maxStack, left, out);
        }
        while (left > 0) {
            Dest dest = firstFree(p);
            if (dest == null) {
                break;
            }
            int stack = Math.min(left, maxStack);
            Item it = new Item(nextGuid.getAsLong(), itemId);
            it.ownerGuid = Guid.low(p.guid);
            it.bag = dest.bag;
            it.slot = dest.slot;
            it.count = stack;
            it.randomProperty = randomProperty;
            fill(it, t);
            p.items.put(Guid.low(it.guid), it);
            if (dest.bag == 0) {
                p.setGuid(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + dest.slot * 2,
                        Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL));
            }
            out.add(new StoredItem(it, stack, true));
            left -= stack;
        }
        if (!out.isEmpty()) {
            p.dirty = true;
        }
        return out;
    }

    /**
     * CMaNGOS StoreItem: an item that comes from somebody else keeps what it is (enchants, gems, wear), but fills up
     * stacks first and disappears when nothing is left of it. The caller has asked {@link #hasRoomForNewItem}.
     */
    public static void storeHanded(Player p, Map<Integer, ItemTemplate> templates, Item it) {
        ItemTemplate t = templates.get(it.entry);
        p.dirty = true;
        if (t != null && t.stackable > 1) {
            it.count = mergeIntoAll(p, it.entry, t.stackable, it.count, new ArrayList<>());
        }
        if (it.count <= 0) {
            return;
        }
        Dest dest = firstFree(p);
        it.ownerGuid = Guid.low(p.guid);
        it.bag = dest.bag;
        it.slot = dest.slot;
        p.items.put(Guid.low(it.guid), it);
        if (dest.bag == 0) {
            p.setGuid(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + dest.slot * 2,
                    Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL));
        }
    }

    /** What an item takes from its template, undamaged. */
    public static void fill(Item it, ItemTemplate t) {
        if (t != null) {
            it.displayId = t.displayId;
            it.quality = t.quality;
            ItemVisuals.applyProto(it, t);
            it.durability = t.maxDurability;
        }
    }

    public static int carried(Player p, int itemId) {
        int n = count(p, itemId);
        for (org.tbc.world.companion.Companion c : p.companions) {
            Player bag = c == null ? null : c.snapshot();
            if (bag != null) {
                n += count(bag, itemId);
            }
        }
        return n;
    }

    private static int count(Player p, int itemId) {
        int n = 0;
        for (Item it : p.items.values()) {
            if (it != null && it.entry == itemId && it.count > 0) {
                n += it.count;
            }
        }
        return n;
    }

    /** Fill matching stacks in the backpack and the carried bags. Returns the count still unstored. */
    private static int mergeIntoAll(Player p, int itemId, int maxStack, int count, List<StoredItem> out) {
        int left = mergeInto(p, 0, Player.INVENTORY_SLOT_ITEM_START, Player.INVENTORY_SLOT_ITEM_END,
                itemId, maxStack, count, out);
        for (int bagSlot = Player.INVENTORY_SLOT_BAG_START;
             bagSlot < Player.INVENTORY_SLOT_BAG_END && left > 0; bagSlot++) {
            Item holder = p.itemAt(0, bagSlot);
            if (holder == null || holder.containerSlots <= 0) {
                continue;
            }
            left = mergeInto(p, bagSlot, 0, holder.containerSlots, itemId, maxStack, left, out);
        }
        return left;
    }

    /** Fill matching stacks in one container. Returns the count still unstored. */
    private static int mergeInto(Player p, int bag, int from, int to, int itemId, int maxStack, int left,
                                 List<StoredItem> out) {
        for (int slot = from; slot < to && left > 0; slot++) {
            Item existing = p.itemAt(bag, slot);
            if (existing == null || existing.entry != itemId || existing.count >= maxStack) {
                continue;
            }
            int room = maxStack - existing.count;
            int add = Math.min(room, left);
            existing.count += add;
            left -= add;
            out.add(new StoredItem(existing, add, false));
        }
        return left;
    }

    /** Player::GetItemCount without the bank. */
    public static int inBags(Player p, int itemId) {
        int n = 0;
        for (Item it : p.items.values()) {
            if (carried(it, itemId)) {
                n += it.count;
            }
        }
        return n;
    }

    /** One of these, worn, in the backpack or in one of the four carried bags. */
    static boolean carried(Item it, int itemId) {
        return it != null && it.entry == itemId && inReach(it);
    }

    private static boolean inReach(Item it) {
        return it.bag == 0 ? it.slot < Player.BANK_SLOT_ITEM_START
                : it.bag >= Player.INVENTORY_SLOT_BAG_START && it.bag < Player.INVENTORY_SLOT_BAG_END;
    }

    /** Why these cannot all be stored: an InventoryResult, 0 when they can. */
    public static int refusal(Player p, Map<Integer, ItemTemplate> templates, List<QuestPage.Stack> items) {
        for (QuestPage.Stack s : items) {
            ItemTemplate t = templates.get(s.item());
            if (t != null && t.maxCount > 0 && carried(p, s.item()) + s.count() > t.maxCount) {
                return EQUIP_ERR_CANT_CARRY_MORE_OF_THIS;
            }
        }
        return hasRoomForAll(p, templates, items) ? 0 : EQUIP_ERR_INVENTORY_FULL;
    }

    /** All of these at once, each in the room that the others leave. */
    static boolean hasRoomForAll(Player p, Map<Integer, ItemTemplate> templates, List<QuestPage.Stack> items) {
        int slots = 0;
        for (QuestPage.Stack s : items) {
            ItemTemplate t = templates.get(s.item());
            int maxStack = t == null ? 1 : Math.max(1, t.stackable);
            int left = s.count() - (maxStack > 1 ? stackRoom(p, s.item(), maxStack) : 0);
            slots += left <= 0 ? 0 : (left + maxStack - 1) / maxStack;
        }
        return slots <= freeSlots(p);
    }

    /**
     * Unused stack space for {@code itemId} in the backpack and equipped bags, then free slots
     * for whatever is still left. A missing template is non-stackable, same as {@link #storeNewItem}.
     */
    public static boolean hasRoomForNewItem(Player p, Map<Integer, ItemTemplate> templates, int itemId, int count) {
        if (count <= 0) {
            return true;
        }
        ItemTemplate t = templates == null ? null : templates.get(itemId);
        int maxStack = t == null ? 1 : Math.max(1, t.stackable);
        int left = count;
        if (maxStack > 1) {
            left -= stackRoom(p, itemId, maxStack);
        }
        if (left <= 0) {
            return true;
        }
        return left <= (long) freeSlots(p) * maxStack;
    }

    /** Room left in existing stacks of {@code itemId}. Bank bags are not scanned. */
    private static int stackRoom(Player p, int itemId, int maxStack) {
        int room = roomIn(p, 0, Player.INVENTORY_SLOT_ITEM_START, Player.INVENTORY_SLOT_ITEM_END, itemId, maxStack);
        for (int bagSlot = Player.INVENTORY_SLOT_BAG_START; bagSlot < Player.INVENTORY_SLOT_BAG_END; bagSlot++) {
            Item holder = p.itemAt(0, bagSlot);
            if (holder == null || holder.containerSlots <= 0) {
                continue;
            }
            room += roomIn(p, bagSlot, 0, holder.containerSlots, itemId, maxStack);
        }
        return room;
    }

    private static int roomIn(Player p, int bag, int from, int to, int itemId, int maxStack) {
        int room = 0;
        for (int slot = from; slot < to; slot++) {
            Item existing = p.itemAt(bag, slot);
            if (existing != null && existing.entry == itemId && existing.count < maxStack) {
                room += maxStack - existing.count;
            }
        }
        return room;
    }

    /** Empty places in the backpack and the carried bags. */
    public static int freeSlots(Player p) {
        int slots = 0;
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            if (p.itemAt(0, slot) == null) {
                slots++;
            }
        }
        for (int bagSlot = Player.INVENTORY_SLOT_BAG_START; bagSlot < Player.INVENTORY_SLOT_BAG_END; bagSlot++) {
            Item holder = p.itemAt(0, bagSlot);
            if (holder == null || holder.containerSlots <= 0) {
                continue;
            }
            for (int slot = 0; slot < holder.containerSlots; slot++) {
                if (p.itemAt(bagSlot, slot) == null) {
                    slots++;
                }
            }
        }
        return slots;
    }

    void ensureStackable(int entry, int minStack) {
        ItemTemplate t = templates.get(entry);
        if (t != null && t.stackable < minStack) {
            t.stackable = minStack;
        }
    }

    /** Backpack first, then the first free slot of an equipped bag. CMaNGOS CanStoreItem. */
    private static Dest firstFree(Player p) {
        int backpack = firstFreeBackpack(p);
        if (backpack >= 0) {
            return new Dest(0, backpack);
        }
        for (int bagSlot = Player.INVENTORY_SLOT_BAG_START; bagSlot < Player.INVENTORY_SLOT_BAG_END; bagSlot++) {
            Item holder = p.itemAt(0, bagSlot);
            if (holder == null || holder.containerSlots <= 0) {
                continue;
            }
            for (int slot = 0; slot < holder.containerSlots; slot++) {
                if (p.itemAt(bagSlot, slot) == null) {
                    return new Dest(bagSlot, slot);
                }
            }
        }
        return null;
    }

    private static int firstFreeBackpack(Player p) {
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            if (p.itemAt(0, slot) == null) {
                return slot;
            }
        }
        return -1;
    }

    private record Dest(int bag, int slot) {}
}
