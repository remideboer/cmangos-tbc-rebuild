package org.tbc.world.loot;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What one player takes out of an item or out of the pockets of a living enemy. The contents are rolled once and stay
 * until they are taken.
 *
 * <p>Changes when: something else can be opened, or the contents are shown or taken in another way.
 * <p>Works with: {@code LootHandler} (the clicks of the player), {@code Fishing}, {@code Harvest} and
 * {@code Unlocking} (open one).
 */
public final class LootBag {
    /** Where it comes from; that decides what happens when the window closes. */
    public enum Kind { CONTAINER, DISENCHANTED, PROSPECTED, POCKETS, FISHED }

    /** loot.md clientLootType. */
    private static final int CLIENT_TYPE = 2;
    private static final int CLIENT_TYPE_FISHING = 3;

    public final Kind kind;
    public final List<LootSlot> items = new ArrayList<>();
    public int gold;

    private LootBag(World world, Player p, Kind kind, List<LootRow> rows) {
        this.kind = kind;
        world.objectMgr.loot.roll(rows, p, items);
    }

    /** SMSG_LOOT_RESPONSE for a clam, a lockbox or a satchel. */
    public static byte[] open(World world, Player p, Item it) {
        if (it.loot == null || it.loot.kind != Kind.CONTAINER) {
            it.loot = new LootBag(world, p, Kind.CONTAINER, world.objectMgr.loot.containers.get(it.entry));
            ItemTemplate t = world.objectMgr.item(it.entry);
            it.loot.gold = t == null || t.maxMoney <= 0 ? 0 : between(Math.min(t.minMoney, t.maxMoney), t.maxMoney);
        }
        return it.loot.show(p, UpdateBuilder.itemGuid(it));
    }

    public static byte[] disenchant(World world, Player p, Item it) {
        if (it.loot == null || it.loot.kind != Kind.DISENCHANTED) {
            int table = world.objectMgr.item(it.entry).disenchantId;
            it.loot = new LootBag(world, p, Kind.DISENCHANTED, world.objectMgr.loot.disenchanted.get(table));
        }
        return it.loot.show(p, UpdateBuilder.itemGuid(it));
    }

    public static byte[] prospect(World world, Player p, Item it) {
        it.loot = new LootBag(world, p, Kind.PROSPECTED, world.objectMgr.loot.prospected.get(it.entry));
        return it.loot.show(p, UpdateBuilder.itemGuid(it));
    }

    /** Some copper that grows with both levels comes with it. */
    public static byte[] pickPockets(World world, Player p, Creature c) {
        if (c.pockets == null) {
            int table = world.objectMgr.loot.pocketsOf.getOrDefault(c.entry, 0);
            c.pockets = new LootBag(world, p, Kind.POCKETS, world.objectMgr.loot.pockets.get(table));
            c.pockets.gold = 10 * (between(0, c.level / 2) + between(0, p.level / 2));
        }
        return c.pockets.show(p, c.guid);
    }

    /** Not shown yet: it comes out of the bobber or out of a school. */
    public static LootBag fish(World world, Player p, List<LootRow> rows) {
        return new LootBag(world, p, Kind.FISHED, rows);
    }

    private static int between(int low, int high) {
        return ThreadLocalRandom.current().nextInt(low, high + 1);
    }

    public byte[] show(Player p, long guid) {
        p.lootGuid = guid;
        WowBuffer b = new WowBuffer(16 + items.size() * 26);
        b.putU64(guid);
        b.putU8(kind == Kind.FISHED ? CLIENT_TYPE_FISHING : CLIENT_TYPE);
        b.putU32(gold);
        b.putU8(items.size());
        for (LootSlot slot : items) {
            slot.write(b);
        }
        return b.array();
    }

    /** The open bag behind {@code guid}, or null when that is a corpse, a chest or nothing. */
    public static LootBag of(World world, Player p, long guid) {
        if (p.caught != null && p.lootGuid == guid) {
            return p.caught;
        }
        Item it = holder(p, guid);
        if (it != null) {
            return it.loot;
        }
        Creature c = world.map(p.mapId, p.instanceId).creatures.get(guid);
        return c != null && c.alive() ? c.pockets : null;
    }

    /** The item of this player that was opened, or null when {@code guid} is something else. */
    public static Item holder(Player p, long guid) {
        for (Item it : p.items.values()) {
            if (it.loot != null && UpdateBuilder.itemGuid(it) == guid) {
                return it;
            }
        }
        return null;
    }

    public List<StoredItem> take(World world, Player p, int index) {
        for (LootSlot slot : items) {
            if (slot.slot() == index) {
                List<StoredItem> stored = world.objectMgr.storeNewItem(p, slot.itemId(), slot.count(),
                        world::nextItemGuid, slot.property());
                if (!stored.isEmpty()) {
                    items.remove(slot);
                }
                return stored;
            }
        }
        return List.of();
    }

    public void takeMoney(Player p) {
        p.setMoney(p.money + gold);
        gold = 0;
    }

    public boolean empty() {
        return items.isEmpty() && gold == 0;
    }
}
