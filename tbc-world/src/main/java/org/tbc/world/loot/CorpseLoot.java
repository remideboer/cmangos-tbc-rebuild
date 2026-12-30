package org.tbc.world.loot;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;
import java.util.function.LongSupplier;

/**
 * What is taken from a corpse: who may loot it, the items and the money, and the packets that show them. Layout:
 * spec/03-protocol/packets/loot.md
 *
 * <p>Changes when: loot is shown or taken in another way. What a creature drops is made elsewhere.
 * <p>Works with: {@link LootSlot} (one line of the loot), {@link SharedLoot} (who of a party may take what),
 * {@link ObjectMgr} (puts an item in the bags), {@link Creature} (holds its loot).
 */
public final class CorpseLoot {
    public static final int LOOT_CORPSE = 1;
    /** UNIT_DYNFLAG_LOOTABLE (UnitDynFlags). */
    public static final int UNIT_DYNFLAG_LOOTABLE = 0x0001;

    public static byte[] lootResponse(Player p, Creature c) {
        if (!canLoot(p, c)) {
            return null;
        }
        return encodeLoot(c.guid, c.lootGold, c.lootItems);
    }

    public static Item takeItem(Player p, Creature c, int lootSlot, long itemGuid) {
        if (itemGuid == 0) {
            return null;
        }
        List<StoredItem> stored = takeItem(p, c, lootSlot, () -> itemGuid, null);
        return stored.isEmpty() ? null : stored.get(0).item();
    }

    /**
     * Loot::SendItem → CanStore/StoreNewItem. When {@code mgr} is set, merges into existing stacks
     * up to ItemTemplate.stackable before opening a new bag slot.
     */
    public static List<StoredItem> takeItem(Player p, Creature c, int lootSlot, LongSupplier nextGuid,
                                               ObjectMgr mgr) {
        if (!canLoot(p, c) || nextGuid == null) {
            return List.of();
        }
        int idx = -1;
        org.tbc.world.loot.LootSlot found = null;
        for (int i = 0; i < c.lootItems.size(); i++) {
            if (c.lootItems.get(i).slot() == lootSlot) {
                found = c.lootItems.get(i);
                idx = i;
                break;
            }
        }
        if (found == null) {
            return List.of();
        }
        List<StoredItem> stored;
        if (mgr != null) {
            stored = mgr.storeNewItem(p, found.itemId(), found.count(), nextGuid, found.property());
            if (stored.isEmpty()) {
                return List.of();
            }
        } else {
            int bagSlot = p.firstFreeBagSlot();
            if (bagSlot < 0) {
                return List.of();
            }
            Item it = new Item(nextGuid.getAsLong(), found.itemId());
            it.ownerGuid = Guid.low(p.guid);
            it.bag = 0;
            it.slot = bagSlot;
            it.count = found.count();
            it.displayId = found.displayId();
            p.items.put(Guid.low(it.guid), it);
            p.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + bagSlot * 2,
                    Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL));
            p.dirty = true;
            stored = List.of(new StoredItem(it, it.count, true));
        }
        c.lootItems.remove(idx);
        finishLootIfEmpty(c);
        return stored;
    }

    public static boolean takeMoney(Player p, Creature c) {
        if (!canLoot(p, c)) {
            return false;
        }
        int gold = c.lootGold;
        c.lootGold = 0;
        if (gold > 0) {
            p.setMoney(p.money + gold);
        }
        finishLootIfEmpty(c);
        return true;
    }

    /** Loot::IsLootedForAll → Creature::SetLootStatus(LOOTED): sparkle off when nothing remains. */
    static void finishLootIfEmpty(Creature c) {
        if (c.lootItems.isEmpty() && c.lootGold == 0) {
            c.lootable = false;
        }
    }

    public static byte[] encodeLootRemoved(int lootIndex) {
        WowBuffer b = new WowBuffer(1);
        b.putU8(lootIndex);
        return b.array();
    }

    private static boolean canLoot(Player p, Creature c) {
        if (p == null || c == null) {
            return false;
        }
        // Corpse meat uses lootable. Skinning opens after that flag is already off.
        if (!c.lootable && !(c.skinned && !c.lootItems.isEmpty())) {
            return false;
        }
        return c.shared != null ? c.shared.canLoot(p) : c.taggedBy == 0 || c.taggedBy == p.guid;
    }

    /**
     * Object::BuildValuesUpdate for UNIT_DYNAMIC_FLAGS: a dead creature shows LOOTABLE only to a viewer
     * whose loot it is (m_loot->CanLoot); alive → never lootable.
     */
    public static int dynamicFlagsFor(Creature c, Player viewer) {
        int flags = c.getInt(UpdateFields.UNIT_DYNAMIC_FLAGS) & ~UNIT_DYNFLAG_LOOTABLE;
        if (!c.alive() && canLoot(viewer, c)) {
            flags |= UNIT_DYNFLAG_LOOTABLE;
        }
        return flags;
    }

    public static byte[] encodeLoot(long guid, int gold, int itemCount) {
        return encodeLoot(guid, gold, java.util.List.of());
    }

    public static byte[] encodeLoot(long guid, int gold, java.util.List<org.tbc.world.loot.LootSlot> items) {
        if (items == null) {
            items = java.util.List.of();
        }
        WowBuffer b = new WowBuffer(16 + items.size() * 26);
        b.putU64(guid);
        b.putU8(LOOT_CORPSE);
        b.putU32(gold);
        b.putU8(items.size());
        for (org.tbc.world.loot.LootSlot it : items) {
            it.write(b);
        }
        return b.array();
    }

    public static byte[] encodeLootRelease(long guid) {
        WowBuffer b = new WowBuffer(9);
        b.putU64(guid);
        b.putU8(1);
        return b.array();
    }

    private CorpseLoot() {
    }
}
