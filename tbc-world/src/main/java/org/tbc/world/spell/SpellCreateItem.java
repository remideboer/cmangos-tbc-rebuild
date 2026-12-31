package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemStore;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.QuestPage;
import org.tbc.world.content.StoredItem;
import org.tbc.world.content.StoredItemAnnounce;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

/**
 * A spell that makes an item: puts it in the bags, on top of others where that is possible, and shows it (effect 24,
 * CMaNGOS Spell::DoCreateItem).
 *
 * <p>Changes when: making an item has another result, or fails for another reason.
 * <p>Works with: {@link SpellEngine} (calls it for the effect), {@link ItemStore} (room in the bags),
 * {@link StoredItemAnnounce} (the message), {@link SpellReagents} (checks first whether the result fits).
 */
public final class SpellCreateItem {
    private SpellCreateItem() {}

    static int amount(SpellInfo sp) {
        return Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2);
    }

    /** Why the player cannot store these: an InventoryResult, 0 when it fits. */
    static int refusal(Player p, int itemId, int count, ObjectMgr mgr) {
        if (itemId <= 0 || count <= 0) {
            return 0;
        }
        if (mgr == null) {
            return p.firstFreeBagSlot() < 0 ? ItemStore.EQUIP_ERR_INVENTORY_FULL : 0;
        }
        return ItemStore.refusal(p, mgr.items, List.of(new QuestPage.Stack(itemId, count)));
    }

    /** Player::SendEquipError without an item: the client shows "Inventory is full." or "You can't carry any more". */
    static void refused(BiConsumer<Integer, byte[]> send, int refusal) {
        if (send != null && refusal != 0) {
            send.accept(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE, Content.encodeEquipErr(refusal));
        }
    }

    public static Item create(Unit target, int itemId, int count, long itemGuid, BiConsumer<Integer, byte[]> send,
                       ObjectMgr mgr, LongSupplier nextGuid) {
        if (!(target instanceof Player p) || itemId <= 0 || count <= 0) {
            return null;
        }
        if (mgr != null) {
            LongSupplier guids = nextGuid != null ? nextGuid : () -> itemGuid;
            if (nextGuid == null && itemGuid == 0) {
                return null;
            }
            refused(send, refusal(p, itemId, count, mgr));
            List<StoredItem> stored = mgr.storeNewItem(p, itemId, count, guids);
            if (stored.isEmpty()) {
                return null;
            }
            announce(p, stored, count, send);
            return stored.get(stored.size() - 1).item();
        }
        long guid = itemGuid != 0 ? itemGuid : (nextGuid != null ? nextGuid.getAsLong() : 0L);
        if (guid == 0) {
            return null;
        }
        int slot = p.firstFreeBagSlot();
        if (slot < 0) {
            refused(send, ItemStore.EQUIP_ERR_INVENTORY_FULL);
            return null;
        }
        Item it = new Item(guid, itemId);
        it.ownerGuid = Guid.low(p.guid);
        it.bag = 0;
        it.slot = slot;
        it.count = count;
        p.items.put(Guid.low(it.guid), it);
        p.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2, UpdateBuilder.itemGuid(it));
        p.dirty = true;
        if (send != null) {
            StoredItemAnnounce.send(p, it, send);
            send.accept(Opcodes.SMSG_ITEM_PUSH_RESULT, encodePush(p, it, count));
        }
        return it;
    }

    private static void announce(Player p, List<StoredItem> stored, int count, BiConsumer<Integer, byte[]> send) {
        if (send == null) {
            return;
        }
        boolean anyCreated = false;
        for (StoredItem s : stored) {
            if (s.created()) {
                anyCreated = true;
                StoredItemAnnounce.send(p, s.item(), send);
            } else {
                var stack = UpdateBuilder.maybeCompress(
                        UpdateBuilder.valuesItem(s.item(), UpdateFields.ITEM_FIELD_STACK_COUNT));
                send.accept(stack.opcode(), stack.payload());
            }
        }
        Item pushItem = stored.get(0).item();
        int pushSlot = anyCreated ? stored.get(stored.size() - 1).item().slot : 0xFFFFFFFF;
        send.accept(Opcodes.SMSG_ITEM_PUSH_RESULT, encodePush(p, pushItem, count, pushSlot));
    }

    private static byte[] encodePush(Player p, Item it, int count) {
        return encodePush(p, it, count, it.slot);
    }

    private static byte[] encodePush(Player p, Item it, int count, int slot) {
        WowBuffer b = new WowBuffer(48);
        b.putU64(p.guid);
        b.putU32(0);
        b.putU32(1);
        b.putU32(1);
        b.putU8(it.bag);
        b.putU32(slot);
        b.putU32(it.entry);
        b.putU32(it.propertySeed);
        b.putU32(it.randomProperty);
        b.putU32(count);
        b.putU32(ItemStore.inBags(p, it.entry)); // the client shows this one: "Roasted Boar Meat: 2/4"
        return b.array();
    }
}
