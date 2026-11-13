package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Both branches of {@link StoredItemAnnounce#send}: backpack INV slot, or the bag's container slot. */
class ContentSendCreatedItemTest {
    @Test
    void sendCreatedItemWhenBackpackSlotShouldUpdatePlayerInvSlot() throws Exception {
        Player p = new Player();
        p.guid = 0x100;
        Item it = new Item(7, 25);
        it.bag = 0;
        it.slot = Player.INVENTORY_SLOT_ITEM_START;
        p.items.put(7, it);
        List<Integer> opcodes = new ArrayList<>();
        List<byte[]> payloads = new ArrayList<>();
        StoredItemAnnounce.send(p, it, (op, bytes) -> {
            opcodes.add(op);
            payloads.add(bytes);
        });
        assertEquals(p.guid, valuesGuid(opcodes.get(1), payloads.get(1)));
    }

    @Test
    void sendCreatedItemWhenInsideBagShouldUpdateContainerSlot() throws Exception {
        Player p = new Player();
        p.guid = 0x100;
        Item sack = new Item(3, 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        Item it = new Item(7, 25);
        it.bag = Player.INVENTORY_SLOT_BAG_START;
        it.slot = 0;
        p.items.put(3, sack);
        p.items.put(7, it);
        List<Integer> opcodes = new ArrayList<>();
        List<byte[]> payloads = new ArrayList<>();
        StoredItemAnnounce.send(p, it, (op, bytes) -> {
            opcodes.add(op);
            payloads.add(bytes);
        });
        assertEquals(UpdateBuilder.itemGuid(sack), valuesGuid(opcodes.get(1), payloads.get(1)));
    }

    private static long valuesGuid(int opcode, byte[] payload) throws Exception {
        byte[] raw = payload;
        if (opcode == Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT) {
            int size = raw[0] & 0xFF | (raw[1] & 0xFF) << 8 | (raw[2] & 0xFF) << 16 | (raw[3] & 0xFF) << 24;
            Inflater inf = new Inflater();
            inf.setInput(raw, 4, raw.length - 4);
            byte[] out = new byte[size];
            inf.inflate(out);
            inf.end();
            raw = out;
        }
        WowBuffer b = new WowBuffer(raw);
        b.getU32();
        b.getU8();
        b.getU8();
        return b.getPackedGuid();
    }
}
