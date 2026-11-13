package org.tbc.world.content;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/** Create packet for a StoreNewItem result, plus the slot GUID the 8606 bag UI reads. */
public final class StoredItemAnnounce {
    private StoredItemAnnounce() {}

    /**
     * Backpack writes the player INV slot. An equipped bag writes that bag's
     * {@code CONTAINER_FIELD_SLOT} so the head slot is left alone.
     */
    public static void send(Player p, Item it, BiConsumer<Integer, byte[]> sink) {
        var created = UpdateBuilder.maybeCompress(UpdateBuilder.createItem(it, p.guid, p.items.values()));
        sink.accept(created.opcode(), created.payload());
        if (it.bag == 0) {
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2;
            var inv = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            sink.accept(inv.opcode(), inv.payload());
            return;
        }
        Item holder = p.itemAt(0, it.bag);
        int field = UpdateFields.CONTAINER_FIELD_SLOT_1 + it.slot * 2;
        var slot = UpdateBuilder.maybeCompress(
                UpdateBuilder.valuesItemGuid(holder, field, UpdateBuilder.itemGuid(it)));
        sink.accept(slot.opcode(), slot.payload());
    }
}
