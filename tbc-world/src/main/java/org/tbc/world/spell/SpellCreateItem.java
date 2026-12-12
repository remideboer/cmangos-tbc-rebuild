package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.StoredItemAnnounce;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/** EFFECT_CREATE_ITEM — bag store + client CREATE/INV_SLOT + ITEM_PUSH. */
final class SpellCreateItem {
    private SpellCreateItem() {}

    static Item create(Unit target, int itemId, int count, long itemGuid, BiConsumer<Integer, byte[]> send) {
        if (!(target instanceof Player p) || itemId <= 0 || count <= 0 || itemGuid == 0) {
            return null;
        }
        int slot = p.firstFreeBagSlot();
        if (slot < 0) {
            return null;
        }
        Item it = new Item(itemGuid, itemId);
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

    private static byte[] encodePush(Player p, Item it, int count) {
        WowBuffer b = new WowBuffer(48);
        b.putU64(p.guid);
        b.putU32(0);
        b.putU32(1);
        b.putU32(1);
        b.putU8(it.bag);
        b.putU32(it.slot);
        b.putU32(it.entry);
        b.putU32(0);
        b.putU32(0);
        b.putU32(count);
        b.putU32(count);
        return b.array();
    }
}
