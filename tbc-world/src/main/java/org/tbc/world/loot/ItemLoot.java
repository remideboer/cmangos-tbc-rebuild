package org.tbc.world.loot;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Items with something in them: clams, lockboxes, satchels. The contents are rolled once and stay until taken. */
public final class ItemLoot {
    /** loot.md clientLootType for an item. */
    private static final int CLIENT_TYPE = 2;

    private ItemLoot() {}

    /** SMSG_LOOT_RESPONSE. */
    public static byte[] open(World world, Player p, Item it) {
        if (it.loot == null) {
            it.loot = new ArrayList<>();
            ItemTemplate t = world.objectMgr.item(it.entry);
            it.lootGold = t == null || t.maxMoney <= 0 ? 0
                    : ThreadLocalRandom.current().nextInt(Math.min(t.minMoney, t.maxMoney), t.maxMoney + 1);
            world.objectMgr.loot.roll(world.objectMgr.loot.containers.get(it.entry), p, it.loot);
        }
        p.lootGuid = UpdateBuilder.itemGuid(it);
        WowBuffer b = new WowBuffer(16 + it.loot.size() * 26);
        b.putU64(p.lootGuid);
        b.putU8(CLIENT_TYPE);
        b.putU32(it.lootGold);
        b.putU8(it.loot.size());
        for (LootSlot slot : it.loot) {
            slot.write(b);
        }
        return b.array();
    }

    /** The item of this player that was opened, or null when {@code guid} is something else. */
    public static Item opened(Player p, long guid) {
        for (Item it : p.items.values()) {
            if (it.loot != null && UpdateBuilder.itemGuid(it) == guid) {
                return it;
            }
        }
        return null;
    }

    public static List<StoredItem> take(World world, Player p, Item from, int index) {
        for (LootSlot slot : from.loot) {
            if (slot.slot() == index) {
                List<StoredItem> stored = world.objectMgr.storeNewItem(p, slot.itemId(), slot.count(),
                        world::nextItemGuid, slot.property());
                if (!stored.isEmpty()) {
                    from.loot.remove(slot);
                }
                return stored;
            }
        }
        return List.of();
    }

    public static void takeMoney(Player p, Item from) {
        p.setMoney(p.money + from.lootGold);
        from.lootGold = 0;
    }

    /** Loot::Release: an empty one is thrown away. The next of a stack is rolled again. */
    public static boolean emptied(Item it) {
        if (!it.loot.isEmpty() || it.lootGold > 0) {
            return false;
        }
        it.loot = null;
        return true;
    }
}
