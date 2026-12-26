package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Guid;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.InventoryHandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-382 and 383: /equipslot puts an item in the slot the player names. */
class EquipSlotTest extends NpcScriptFixture {
    private static final int RING = 70_801;
    private static final int SWORD = 70_802;
    private static final int SHIELD = 70_803;
    private static final int SACK = 70_804;
    private static final int FINGER_1 = 10;
    private static final int FINGER_2 = 11;
    private static final int MAIN_HAND = Player.EQUIPMENT_SLOT_MAINHAND;
    private static final int OFF_HAND = Player.EQUIPMENT_SLOT_OFFHAND;
    private static final int BACKPACK = 30;

    @BeforeEach
    void items() {
        template(RING, 11);
        template(SWORD, 13);
        template(SHIELD, 14);
        p.items.clear();
    }

    /** TP-SL34-382 */
    @Test
    void aRingGoesOnTheSecondFingerWhileTheFirstIsFree() {
        Item ring = carry(RING, BACKPACK);
        equip(ring, FINGER_2);
        assertShown(ring, FINGER_2);
        assertEquals(0, client.valuesField(p.guid, field(BACKPACK)));
        assertEquals(RING, client.valuesField(p.guid, Player.visibleItemEntryField(FINGER_2)));

        equip(ring, FINGER_1);
        assertShown(ring, FINGER_1);
    }

    /** TP-SL34-382 */
    @Test
    void whatWasWornTakesThePlaceInTheBag() {
        Item sack = carry(SACK, Player.INVENTORY_SLOT_BAG_START);
        sack.itemClass = 1;
        sack.containerSlots = 10;
        Item worn = carry(RING, FINGER_2);
        Item ring = carry(RING, 3);
        ring.bag = Player.INVENTORY_SLOT_BAG_START;
        equip(ring, FINGER_2);
        assertShown(ring, FINGER_2);
        assertEquals((int) UpdateBuilder.itemGuid(worn),
                client.valuesField(UpdateBuilder.itemGuid(sack), UpdateFields.CONTAINER_FIELD_SLOT_1 + 3 * 2));
    }

    /** TP-SL34-383 */
    @Test
    void theOffHandAsksForDualWield() {
        Item sword = carry(SWORD, BACKPACK);
        equip(sword, OFF_HAND);
        assertRefused(InventoryHandler.EQUIP_ERR_ITEM_CANT_BE_EQUIPPED, sword);
        assertEquals(BACKPACK, sword.slot);
        p.setCanDualWield(true);
        equip(sword, OFF_HAND);
        assertShown(sword, OFF_HAND);
    }

    /** TP-SL34-383 */
    @Test
    void whatDoesNotFitStaysWhereItIs() {
        Item ring = carry(RING, BACKPACK);
        Item sword = carry(SWORD, MAIN_HAND);
        Item shield = carry(SHIELD, OFF_HAND);
        p.setCanDualWield(true);
        equip(ring, MAIN_HAND);
        assertRefused(InventoryHandler.EQUIP_ERR_ITEM_CANT_BE_EQUIPPED, ring);
        equip(sword, OFF_HAND);
        assertRefused(InventoryHandler.EQUIP_ERR_ITEM_CANT_BE_EQUIPPED, sword);
        assertEquals(OFF_HAND, shield.slot, "a shield does not go in the main hand");
        equip(ring, Player.INVENTORY_SLOT_BAG_START);
        equip(new Item(world.nextItemGuid(), RING), FINGER_1);
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM_SLOT, new byte[] {1});
        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE), "no client asks for these");
        assertEquals(BACKPACK, ring.slot);
        p.setHealth(0);
        equip(ring, FINGER_1);
        assertRefused(InventoryHandler.EQUIP_ERR_YOU_ARE_DEAD, ring);
    }

    private void template(int entry, int inventoryType) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.name = "Item " + entry;
        t.inventoryType = inventoryType;
        world.objectMgr.items.put(entry, t);
    }

    private Item carry(int entry, int slot) {
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = slot;
        p.items.put(Guid.low(item.guid), item);
        p.setGuid(field(slot), UpdateBuilder.itemGuid(item));
        return item;
    }

    private void equip(Item item, int slot) {
        client.clear();
        WowBuffer b = new WowBuffer(9);
        b.putU64(UpdateBuilder.itemGuid(item));
        b.putU8(slot);
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM_SLOT, b.array());
    }

    private void assertShown(Item item, int slot) {
        assertEquals((int) UpdateBuilder.itemGuid(item), client.valuesField(p.guid, field(slot)));
        assertEquals(slot, item.slot);
        assertEquals(0, item.bag);
        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
    }

    private void assertRefused(int reason, Item item) {
        assertTrue(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        assertEquals(reason, b.getU8());
        assertEquals(UpdateBuilder.itemGuid(item), b.getU64(), "the client lets go of the item it names");
    }

    private static int field(int slot) {
        return UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2;
    }
}
