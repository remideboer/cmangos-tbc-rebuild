package org.tbc.world.content;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Race/class start kits and equip-slot placement for create / named loadouts. */
final class CreateItemApplier {
    private final Map<Integer, ItemTemplate> items;
    private final Map<Integer, List<Integer>> startOutfit;
    private final Map<Integer, List<CreateItem>> createItems;
    private final ItemStore itemStore;
    private final Consumer<Player> applyEquippedMelee;

    CreateItemApplier(Map<Integer, ItemTemplate> items,
                      Map<Integer, List<Integer>> startOutfit,
                      Map<Integer, List<CreateItem>> createItems,
                      ItemStore itemStore,
                      Consumer<Player> applyEquippedMelee) {
        this.items = items;
        this.startOutfit = startOutfit;
        this.createItems = createItems;
        this.itemStore = itemStore;
        this.applyEquippedMelee = applyEquippedMelee;
    }

    void giveStartItems(Player p, LongSupplier nextGuid) {
        if (p == null || nextGuid == null) {
            return;
        }
        int rcg = (p.race & 0xFF) | ((p.clazz & 0xFF) << 8) | ((p.gender & 0xFF) << 16);
        List<Integer> outfit = startOutfit.get(rcg);
        if (outfit != null) {
            for (int itemId : outfit) {
                storeCreateItem(p, itemId, 1, nextGuid);
            }
        }
        List<CreateItem> extra = createItems.get((int) ObjectMgr.key(p.race, p.clazz));
        if (extra != null) {
            for (CreateItem ci : extra) {
                storeCreateItem(p, ci.itemId(), ci.amount(), nextGuid);
            }
        }
        if (p.clazz == 3) {
            storeCreateItem(p, Content.ITEM_SKINNING_KNIFE, 1, nextGuid);
        }
        applyEquippedMelee.accept(p);
    }

    /** Classless / custom start kits — equip or backpack listed item ids then recalc melee. */
    void giveNamedStartItems(Player p, int[] itemIds, LongSupplier nextGuid) {
        if (p == null || nextGuid == null || itemIds == null) {
            return;
        }
        for (int itemId : itemIds) {
            storeCreateItem(p, itemId, 1, nextGuid);
        }
        applyEquippedMelee.accept(p);
    }

    private void storeCreateItem(Player p, int itemId, int amount, LongSupplier nextGuid) {
        ItemTemplate t = items.get(itemId);
        if (t == null || amount <= 0) {
            return;
        }
        int left = amount;
        while (left > 0) {
            int slot = firstFreeEquipSlot(p, t.inventoryType);
            if (slot < 0) {
                break;
            }
            addCreateItem(p, t, 1, slot, nextGuid);
            left--;
        }
        if (left > 0) {
            itemStore.storeNewItem(p, itemId, left, nextGuid);
        }
    }

    /** First free viable equipment slot, else the first viable slot (swap). */
    int destEquipSlot(Player p, int inventoryType) {
        int free = firstFreeEquipSlot(p, inventoryType);
        if (free >= 0) {
            return free;
        }
        int[] slots = equipSlots(inventoryType);
        return slots.length == 0 ? -1 : slots[0];
    }

    private static void addCreateItem(Player p, ItemTemplate t, int count, int slot, LongSupplier nextGuid) {
        Item it = new Item(nextGuid.getAsLong(), t.entry);
        it.ownerGuid = Guid.low(p.guid);
        it.bag = 0;
        it.slot = slot;
        it.count = Math.max(1, count);
        it.displayId = t.displayId;
        it.quality = t.quality;
        EquippedItemBonuses.applyWeaponProto(it, t);
        ItemVisuals.applyDurability(it, t);
        it.durability = t.maxDurability;
        p.items.put(Guid.low(it.guid), it);
    }

    private static int firstFreeEquipSlot(Player p, int inventoryType) {
        for (int slot : equipSlots(inventoryType)) {
            if (p.itemAt(0, slot) == null) {
                return slot;
            }
        }
        return -1;
    }

    /** InventoryType → equipment/bag slots. Player.cpp ViableEquipSlots; no dual-wield at create. */
    private static int[] equipSlots(int inventoryType) {
        return switch (inventoryType) {
            case 1 -> new int[]{0};
            case 2 -> new int[]{1};
            case 3 -> new int[]{2};
            case 4 -> new int[]{3};
            case 5, 20 -> new int[]{4};
            case 6 -> new int[]{5};
            case 7 -> new int[]{6};
            case 8 -> new int[]{7};
            case 9 -> new int[]{8};
            case 10 -> new int[]{9};
            case 11 -> new int[]{10, 11};
            case 12 -> new int[]{12, 13};
            case 13, 17, 21 -> new int[]{15};
            case 14, 22, 23 -> new int[]{16};
            case 15, 25, 26, 28 -> new int[]{17};
            case 16 -> new int[]{14};
            case 18 -> new int[]{19, 20, 21, 22};
            case 19 -> new int[]{18};
            default -> new int[0];
        };
    }
}
