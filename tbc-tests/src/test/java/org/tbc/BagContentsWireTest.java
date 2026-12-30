package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.LoginBurst;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Equipped bag slot 19 is a container. Moving a backpack item into it must update the bag's
 * slot GUID and the item's contained GUID on the wire, and login must recreate those slots.
 */
class BagContentsWireTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int QUEST_REPORT_TO_GOLDSHIRE = 54;
    private static final int ITEM_MCBRIDE_DOCUMENTS = 745;

    @Test
    void swapItemWhenBackpackToBagSlot19ShouldWriteContainerSlotAndContained() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Sack", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = 0;
        bread.slot = Player.INVENTORY_SLOT_ITEM_START;
        int backpack = bread.slot;
        p.items.put((int) bread.guid, bread);
        p.setGuid(invSlot(backpack), UpdateBuilder.itemGuid(bread));

        client.clear();
        WowBuffer swap = new WowBuffer(4);
        swap.putU8(Player.INVENTORY_SLOT_BAG_START);
        swap.putU8(0);
        swap.putU8(Player.INVENTORY_SLOT_BAG_0);
        swap.putU8(Player.INVENTORY_SLOT_ITEM_START);
        client.handle(world, Opcodes.CMSG_SWAP_ITEM, swap.array());

        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        long breadGuid = UpdateBuilder.itemGuid(bread);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        assertEquals(0, client.valuesField(p.guid, invSlot(backpack)));
        assertEquals(0, client.valuesField(p.guid, invSlot(backpack) + 1));
        assertEquals((int) breadGuid, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals((int) (breadGuid >>> 32), client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) sackGuid, client.valuesField(breadGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (sackGuid >>> 32), client.valuesField(breadGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
    }

    @Test
    void sendInventoryWhenItemInsideBagShouldCreateContainerSlotAndContained() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackLoad", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = Player.INVENTORY_SLOT_BAG_START;
        bread.slot = 0;
        p.items.put((int) sack.guid, sack);
        p.items.put((int) bread.guid, bread);

        client.clear();
        LoginBurst.sendInventory(client.session(), p, world);

        long breadGuid = UpdateBuilder.itemGuid(bread);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        assertEquals((int) breadGuid, createField(client, sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals((int) (breadGuid >>> 32), createField(client, sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) sackGuid, createField(client, breadGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (sackGuid >>> 32), createField(client, breadGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
    }

    @Test
    void destroyItemWhenInsideEquippedBagShouldClearContainerSlotAndKeepPlayerHead() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackDel", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item helm = new Item(world.nextItemGuid(), 25);
        helm.bag = 0;
        helm.slot = 0;
        p.items.put((int) helm.guid, helm);
        p.setGuid(invSlot(0), UpdateBuilder.itemGuid(helm));

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = Player.INVENTORY_SLOT_BAG_START;
        bread.slot = 0;
        p.items.put((int) bread.guid, bread);

        client.clear();
        WowBuffer destroy = new WowBuffer(3);
        destroy.putU8(Player.INVENTORY_SLOT_BAG_START);
        destroy.putU8(0);
        destroy.putU8(0);
        client.handle(world, Opcodes.CMSG_DESTROYITEM, destroy.array());

        long sackGuid = UpdateBuilder.itemGuid(sack);
        long helmGuid = UpdateBuilder.itemGuid(helm);
        assertEquals(0, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals(0, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        int head = helmStillThere(client, p.guid, helmGuid);
        assertEquals((int) helmGuid, head);
        WowBuffer gone = new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT));
        assertEquals(UpdateBuilder.itemGuid(bread), gone.getU64());
    }

    @Test
    void autoequipItemWhenInsideEquippedBagShouldMoveToMainhandAndClearContainerSlot() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackEquip", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item sword = new Item(world.nextItemGuid(), Content.ITEM_WORN_SHORTSWORD);
        sword.bag = Player.INVENTORY_SLOT_BAG_START;
        sword.slot = 0;
        p.items.put((int) sword.guid, sword);
        Item previous = p.itemAt(0, Player.EQUIPMENT_SLOT_MAINHAND);
        long previousGuid = previous == null ? 0L : UpdateBuilder.itemGuid(previous);

        client.clear();
        WowBuffer equip = new WowBuffer(2);
        equip.putU8(Player.INVENTORY_SLOT_BAG_START);
        equip.putU8(0);
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM, equip.array());

        long swordGuid = UpdateBuilder.itemGuid(sword);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        assertEquals((int) swordGuid, client.valuesField(p.guid, invSlot(Player.EQUIPMENT_SLOT_MAINHAND)));
        assertEquals((int) (swordGuid >>> 32), client.valuesField(p.guid, invSlot(Player.EQUIPMENT_SLOT_MAINHAND) + 1));
        assertEquals((int) previousGuid, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals((int) (previousGuid >>> 32), client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) p.guid, client.valuesField(swordGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (p.guid >>> 32), client.valuesField(swordGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
    }

    @Test
    void autostoreBagItemWhenBackpackToBagSlot19ShouldWriteContainerSlotAndContained() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackStore", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = 0;
        bread.slot = Player.INVENTORY_SLOT_ITEM_START;
        int backpack = bread.slot;
        p.items.put((int) bread.guid, bread);
        p.setGuid(invSlot(backpack), UpdateBuilder.itemGuid(bread));

        client.clear();
        WowBuffer store = new WowBuffer(3);
        store.putU8(Player.INVENTORY_SLOT_BAG_0);
        store.putU8(backpack);
        store.putU8(Player.INVENTORY_SLOT_BAG_START);
        client.handle(world, Opcodes.CMSG_AUTOSTORE_BAG_ITEM, store.array());

        long breadGuid = UpdateBuilder.itemGuid(bread);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        assertEquals(0, client.valuesField(p.guid, invSlot(backpack)));
        assertEquals(0, client.valuesField(p.guid, invSlot(backpack) + 1));
        assertEquals((int) breadGuid, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals((int) (breadGuid >>> 32), client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) sackGuid, client.valuesField(breadGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (sackGuid >>> 32), client.valuesField(breadGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
    }

    @Test
    void splitItemWhenBackpackStackToBagSlotShouldWriteStackCountAndContainerSlot() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackSplit", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = 0;
        bread.slot = Player.INVENTORY_SLOT_ITEM_START;
        bread.count = 5;
        p.items.put((int) bread.guid, bread);
        p.setGuid(invSlot(bread.slot), UpdateBuilder.itemGuid(bread));

        client.clear();
        WowBuffer split = new WowBuffer(5);
        split.putU8(Player.INVENTORY_SLOT_BAG_0);
        split.putU8(bread.slot);
        split.putU8(Player.INVENTORY_SLOT_BAG_START);
        split.putU8(0);
        split.putU8(1);
        client.handle(world, Opcodes.CMSG_SPLIT_ITEM, split.array());

        Item part = p.itemAt(Player.INVENTORY_SLOT_BAG_START, 0);
        assertEquals(4, client.valuesField(UpdateBuilder.itemGuid(bread), UpdateFields.ITEM_FIELD_STACK_COUNT));
        long partGuid = UpdateBuilder.itemGuid(part);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        assertEquals((int) partGuid, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals((int) (partGuid >>> 32), client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) sackGuid, createField(client, partGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (sackGuid >>> 32), createField(client, partGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
    }

    @Test
    void useItemWhenLastStackInsideEquippedBagShouldClearContainerSlotAndKeepPlayerHead() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackDrink", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item helm = new Item(world.nextItemGuid(), 25);
        helm.bag = 0;
        helm.slot = 0;
        p.items.put((int) helm.guid, helm);
        p.setGuid(invSlot(0), UpdateBuilder.itemGuid(helm));

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item water = new Item(world.nextItemGuid(), Content.ITEM_REFRESHING_SPRING_WATER);
        water.bag = Player.INVENTORY_SLOT_BAG_START;
        water.slot = 0;
        water.count = 1;
        p.items.put((int) water.guid, water);

        client.clear();
        WowBuffer use = new WowBuffer(20);
        use.putU8(Player.INVENTORY_SLOT_BAG_START);
        use.putU8(0);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(water));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());

        long sackGuid = UpdateBuilder.itemGuid(sack);
        long helmGuid = UpdateBuilder.itemGuid(helm);
        assertEquals(0, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals(0, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) helmGuid, helmStillThere(client, p.guid, helmGuid));
        WowBuffer gone = new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT));
        assertEquals(UpdateBuilder.itemGuid(water), gone.getU64());
    }

    @Test
    void sellItemWhenInsideEquippedBagShouldClearContainerSlotAndKeepPlayerHead() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackSell", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item helm = new Item(world.nextItemGuid(), 25);
        helm.bag = 0;
        helm.slot = 0;
        p.items.put((int) helm.guid, helm);
        p.setGuid(invSlot(0), UpdateBuilder.itemGuid(helm));

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item sword = new Item(world.nextItemGuid(), Content.ITEM_WORN_SHORTSWORD);
        sword.bag = Player.INVENTORY_SLOT_BAG_START;
        sword.slot = 0;
        sword.count = 1;
        p.items.put((int) sword.guid, sword);

        Creature vendor = world.objectMgr.spawnCreature(Content.NPC_CORINA_STEELE,
                0, p.x, p.y, p.z, p.o, world.scripts);
        vendor.npcFlags |= Content.UNIT_NPC_FLAG_VENDOR;
        world.map(p.mapId, p.instanceId).add(vendor);

        client.clear();
        WowBuffer sell = new WowBuffer(17);
        sell.putU64(vendor.guid);
        sell.putU64(UpdateBuilder.itemGuid(sword));
        sell.putU8(0);
        client.handle(world, Opcodes.CMSG_SELL_ITEM, sell.array());

        long sackGuid = UpdateBuilder.itemGuid(sack);
        long helmGuid = UpdateBuilder.itemGuid(helm);
        assertEquals(0, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals(0, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) helmGuid, helmStillThere(client, p.guid, helmGuid));
    }

    @Test
    void destroyItemWhenEquippedBagStillHoldsAnItemShouldRefuseAndLeaveTheBag() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackFull", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = Player.INVENTORY_SLOT_BAG_START;
        bread.slot = 0;
        p.items.put((int) bread.guid, bread);

        client.clear();
        WowBuffer destroy = new WowBuffer(3);
        destroy.putU8(Player.INVENTORY_SLOT_BAG_0);
        destroy.putU8(Player.INVENTORY_SLOT_BAG_START);
        destroy.putU8(0);
        client.handle(world, Opcodes.CMSG_DESTROYITEM, destroy.array());

        assertEquals(31, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0] & 0xFF);
        assertEquals((int) UpdateBuilder.itemGuid(sack),
                slotStillThere(client, p.guid, invSlot(Player.INVENTORY_SLOT_BAG_START), UpdateBuilder.itemGuid(sack)));
        assertFalse(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
    }

    @Test
    void swapItemWhenEquippedBagStillHoldsAnItemShouldRefuseAndLeaveTheBag() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackDrag", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = Player.INVENTORY_SLOT_BAG_START;
        bread.slot = 0;
        p.items.put((int) bread.guid, bread);

        client.clear();
        WowBuffer swap = new WowBuffer(4);
        swap.putU8(Player.INVENTORY_SLOT_BAG_0);
        swap.putU8(Player.INVENTORY_SLOT_ITEM_START);
        swap.putU8(Player.INVENTORY_SLOT_BAG_0);
        swap.putU8(Player.INVENTORY_SLOT_BAG_START);
        client.handle(world, Opcodes.CMSG_SWAP_ITEM, swap.array());

        long sackGuid = UpdateBuilder.itemGuid(sack);
        assertEquals(31, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0] & 0xFF);
        assertEquals((int) sackGuid,
                slotStillThere(client, p.guid, invSlot(Player.INVENTORY_SLOT_BAG_START), sackGuid));
    }

    @Test
    void autoequipItemWhenAllBagSlotsFullShouldRefuseToDisplaceNonemptyBag() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackEquipAll", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item full = null;
        for (int slot = Player.INVENTORY_SLOT_BAG_START; slot < Player.INVENTORY_SLOT_BAG_END; slot++) {
            Item sack = new Item(world.nextItemGuid(), 5576);
            sack.bag = 0;
            sack.slot = slot;
            sack.itemClass = 1;
            sack.containerSlots = 10;
            sack.inventoryType = 18;
            p.items.put((int) sack.guid, sack);
            p.setGuid(invSlot(slot), UpdateBuilder.itemGuid(sack));
            if (slot == Player.INVENTORY_SLOT_BAG_START) {
                full = sack;
            }
        }
        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = Player.INVENTORY_SLOT_BAG_START;
        bread.slot = 0;
        p.items.put((int) bread.guid, bread);

        Item extra = new Item(world.nextItemGuid(), 5576);
        extra.bag = 0;
        extra.slot = Player.INVENTORY_SLOT_ITEM_START;
        extra.itemClass = 1;
        extra.containerSlots = 10;
        extra.inventoryType = 18;
        p.items.put((int) extra.guid, extra);
        p.setGuid(invSlot(extra.slot), UpdateBuilder.itemGuid(extra));

        client.clear();
        WowBuffer equip = new WowBuffer(2);
        equip.putU8(Player.INVENTORY_SLOT_BAG_0);
        equip.putU8(Player.INVENTORY_SLOT_ITEM_START);
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM, equip.array());

        long fullGuid = UpdateBuilder.itemGuid(full);
        assertEquals(31, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0] & 0xFF);
        assertEquals((int) fullGuid,
                slotStillThere(client, p.guid, invSlot(Player.INVENTORY_SLOT_BAG_START), fullGuid));
    }

    @Test
    void swapItemWhenTwoEquippedBagsShouldKeepContentsWithTheMovedBag() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackSwap", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item left = new Item(world.nextItemGuid(), 5576);
        left.bag = 0;
        left.slot = Player.INVENTORY_SLOT_BAG_START;
        left.itemClass = 1;
        left.containerSlots = 10;
        p.items.put((int) left.guid, left);
        p.setGuid(invSlot(left.slot), UpdateBuilder.itemGuid(left));

        Item right = new Item(world.nextItemGuid(), 5576);
        right.bag = 0;
        right.slot = Player.INVENTORY_SLOT_BAG_START + 1;
        right.itemClass = 1;
        right.containerSlots = 10;
        p.items.put((int) right.guid, right);
        p.setGuid(invSlot(right.slot), UpdateBuilder.itemGuid(right));

        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = Player.INVENTORY_SLOT_BAG_START;
        bread.slot = 0;
        p.items.put((int) bread.guid, bread);

        WowBuffer swap = new WowBuffer(4);
        swap.putU8(Player.INVENTORY_SLOT_BAG_0);
        swap.putU8(Player.INVENTORY_SLOT_BAG_START + 1);
        swap.putU8(Player.INVENTORY_SLOT_BAG_0);
        swap.putU8(Player.INVENTORY_SLOT_BAG_START);
        client.handle(world, Opcodes.CMSG_SWAP_ITEM, swap.array());

        client.clear();
        WowBuffer destroy = new WowBuffer(3);
        destroy.putU8(Player.INVENTORY_SLOT_BAG_START + 1);
        destroy.putU8(0);
        destroy.putU8(0);
        client.handle(world, Opcodes.CMSG_DESTROYITEM, destroy.array());

        long leftGuid = UpdateBuilder.itemGuid(left);
        assertEquals(0, client.valuesField(leftGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals(0, client.valuesField(leftGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
    }

    @Test
    void wrapItemWhenGiftInsideEquippedBagShouldSetWrappedFlagAndKeepPlayerHead() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackWrap", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        ItemTemplate paperTpl = new ItemTemplate();
        paperTpl.entry = Content.ITEM_RED_RIBBONED_WRAPPING_PAPER;
        paperTpl.flags = Content.ITEM_FLAG_IS_WRAPPER;
        paperTpl.stackable = 20;
        world.objectMgr.items.put(paperTpl.entry, paperTpl);

        Item helm = new Item(world.nextItemGuid(), 25);
        helm.bag = 0;
        helm.slot = 0;
        p.items.put((int) helm.guid, helm);
        p.setGuid(invSlot(0), UpdateBuilder.itemGuid(helm));

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item sword = new Item(world.nextItemGuid(), Content.ITEM_WORN_SHORTSWORD);
        sword.bag = Player.INVENTORY_SLOT_BAG_START;
        sword.slot = 0;
        sword.count = 1;
        p.items.put((int) sword.guid, sword);

        int paperSlot = Player.INVENTORY_SLOT_ITEM_START;
        Item paper = new Item(world.nextItemGuid(), Content.ITEM_RED_RIBBONED_WRAPPING_PAPER);
        paper.bag = 0;
        paper.slot = paperSlot;
        paper.count = 1;
        p.items.put((int) paper.guid, paper);
        p.setGuid(invSlot(paperSlot), UpdateBuilder.itemGuid(paper));

        client.clear();
        WowBuffer wrap = new WowBuffer(4);
        wrap.putU8(Player.INVENTORY_SLOT_BAG_0);
        wrap.putU8(paperSlot);
        wrap.putU8(Player.INVENTORY_SLOT_BAG_START);
        wrap.putU8(0);
        client.handle(world, Opcodes.CMSG_WRAP_ITEM, wrap.array());

        long swordGuid = UpdateBuilder.itemGuid(sword);
        long helmGuid = UpdateBuilder.itemGuid(helm);
        assertEquals(Content.ITEM_DYNFLAG_WRAPPED, client.valuesField(swordGuid, UpdateFields.ITEM_FIELD_FLAGS));
        assertEquals(0, client.valuesField(p.guid, invSlot(paperSlot)));
        assertEquals((int) helmGuid, helmStillThere(client, p.guid, helmGuid));
    }

    @Test
    void autobankItemWhenInsideEquippedBagShouldClearContainerSlotAndFillBankSlot() throws Exception {
        bankFromBag(Opcodes.CMSG_AUTOBANK_ITEM, "SackBank");
    }

    @Test
    void autostoreBankItemWhenInsideEquippedBagShouldClearContainerSlotAndFillBankSlot() throws Exception {
        bankFromBag(Opcodes.CMSG_AUTOSTORE_BANK_ITEM, "SackBankStore");
    }

    private static void bankFromBag(int opcode, String name) throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Item bread = new Item(world.nextItemGuid(), 4540);
        bread.bag = Player.INVENTORY_SLOT_BAG_START;
        bread.slot = 0;
        p.items.put((int) bread.guid, bread);

        client.clear();
        WowBuffer bank = new WowBuffer(2);
        bank.putU8(Player.INVENTORY_SLOT_BAG_START);
        bank.putU8(0);
        client.handle(world, opcode, bank.array());

        long breadGuid = UpdateBuilder.itemGuid(bread);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        int bankSlot = Player.BANK_SLOT_ITEM_START;
        assertEquals(0, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals(0, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) breadGuid, client.valuesField(p.guid, invSlot(bankSlot)));
        assertEquals((int) (breadGuid >>> 32), client.valuesField(p.guid, invSlot(bankSlot) + 1));
        assertEquals((int) p.guid, client.valuesField(breadGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (p.guid >>> 32), client.valuesField(breadGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
    }

    @Test
    void buyItemWhenBackpackFullShouldWriteContainerSlotAndContained() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackBuy", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();
        p.setMoney(50);

        Item helm = new Item(world.nextItemGuid(), 25);
        helm.bag = 0;
        helm.slot = 0;
        p.items.put((int) helm.guid, helm);
        p.setGuid(invSlot(0), UpdateBuilder.itemGuid(helm));

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            Item junk = new Item(world.nextItemGuid(), 117);
            junk.bag = 0;
            junk.slot = slot;
            p.items.put((int) junk.guid, junk);
        }

        Creature vendor = world.objectMgr.spawnCreature(
                Content.NPC_CORINA_STEELE, 0, p.x, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(vendor);
        java.util.Set<Integer> before = new java.util.HashSet<>(p.items.keySet());
        client.clear();
        client.buyItem(world, vendor.guid, Content.ITEM_WORN_SHORTSWORD, 1);

        Item bought = null;
        for (java.util.Map.Entry<Integer, Item> e : p.items.entrySet()) {
            if (!before.contains(e.getKey())) {
                bought = e.getValue();
                break;
            }
        }
        if (bought == null) {
            throw new AssertionError("shortsword was not stored");
        }
        long boughtGuid = UpdateBuilder.itemGuid(bought);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        long helmGuid = UpdateBuilder.itemGuid(helm);
        assertEquals((int) boughtGuid, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals((int) (boughtGuid >>> 32), client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) sackGuid, createField(client, boughtGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (sackGuid >>> 32), createField(client, boughtGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
        assertEquals((int) helmGuid, helmStillThere(client, p.guid, helmGuid));
    }

    @Test
    void chooseRewardWhenBackpackFullShouldWriteContainerSlotAndContained() throws Exception {
        World world = World.inMemory();
        world.objectMgr.questGivers.put(Content.NPC_INNKEEPER_FARLEY,
                new java.util.ArrayList<>(java.util.List.of(Content.QUEST_REST_AND_RELAXATION)));
        world.objectMgr.questInvolved.put(Content.NPC_INNKEEPER_FARLEY,
                new java.util.ArrayList<>(java.util.List.of(Content.QUEST_REST_AND_RELAXATION)));
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackRew", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item helm = new Item(world.nextItemGuid(), 35);
        helm.bag = 0;
        helm.slot = 0;
        p.items.put((int) helm.guid, helm);
        p.setGuid(invSlot(0), UpdateBuilder.itemGuid(helm));

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Creature farley = world.objectMgr.spawnCreature(
                Content.NPC_INNKEEPER_FARLEY, 0, p.x, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(farley);
        WowBuffer accept = new WowBuffer(12);
        accept.putU64(farley.guid);
        accept.putU32(Content.QUEST_REST_AND_RELAXATION);
        client.handle(world, Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, accept.array());

        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            Item junk = new Item(world.nextItemGuid(), 117);
            junk.bag = 0;
            junk.slot = slot;
            p.items.put((int) junk.guid, junk);
        }

        java.util.Set<Integer> before = new java.util.HashSet<>(p.items.keySet());
        client.clear();
        WowBuffer choose = new WowBuffer(16);
        choose.putU64(farley.guid);
        choose.putU32(Content.QUEST_REST_AND_RELAXATION);
        choose.putU32(0);
        p.setMoney(5);
        client.handle(world, Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, choose.array());
        // TP-SL34-358 (D-39)
        assertEquals(p.money, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_COINAGE));

        Item water = null;
        for (java.util.Map.Entry<Integer, Item> e : p.items.entrySet()) {
            if (!before.contains(e.getKey()) && e.getValue().entry == Content.ITEM_REFRESHING_SPRING_WATER) {
                water = e.getValue();
                break;
            }
        }
        if (water == null) {
            throw new AssertionError("spring water was not stored");
        }
        long waterGuid = UpdateBuilder.itemGuid(water);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        long helmGuid = UpdateBuilder.itemGuid(helm);
        assertEquals((int) waterGuid, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals((int) (waterGuid >>> 32), client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) sackGuid, createField(client, waterGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (sackGuid >>> 32), createField(client, waterGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
        assertEquals((int) helmGuid, helmStillThere(client, p.guid, helmGuid));
    }

    @Test
    void acceptQuestWhenBackpackFullShouldWriteContainerSlotAndContained() throws Exception {
        World world = World.inMemory();
        world.objectMgr.quests.put(QUEST_REPORT_TO_GOLDSHIRE, new org.tbc.world.content.QuestTemplate(
                QUEST_REPORT_TO_GOLDSHIRE, "Report to Goldshire", 1, 0, 0, "", "",
                0, 0, 0, 0, 5, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                21, 1101, 0,
                ITEM_MCBRIDE_DOCUMENTS, 1));
        world.objectMgr.questGivers.computeIfAbsent(Content.NPC_MARSHAL_MCBRIDE, k -> new java.util.ArrayList<>())
                .add(QUEST_REPORT_TO_GOLDSHIRE);
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackSrc", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();
        p.rewardedQuests.add(21);

        Item helm = new Item(world.nextItemGuid(), 35);
        helm.bag = 0;
        helm.slot = 0;
        p.items.put((int) helm.guid, helm);
        p.setGuid(invSlot(0), UpdateBuilder.itemGuid(helm));

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            Item junk = new Item(world.nextItemGuid(), 117);
            junk.bag = 0;
            junk.slot = slot;
            p.items.put((int) junk.guid, junk);
        }

        Creature mcbride = world.objectMgr.spawnCreature(
                Content.NPC_MARSHAL_MCBRIDE, 0, p.x, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(mcbride);
        java.util.Set<Integer> before = new java.util.HashSet<>(p.items.keySet());
        client.clear();
        WowBuffer accept = new WowBuffer(12);
        accept.putU64(mcbride.guid);
        accept.putU32(QUEST_REPORT_TO_GOLDSHIRE);
        client.handle(world, Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, accept.array());

        Item docs = null;
        for (java.util.Map.Entry<Integer, Item> e : p.items.entrySet()) {
            if (!before.contains(e.getKey()) && e.getValue().entry == ITEM_MCBRIDE_DOCUMENTS) {
                docs = e.getValue();
                break;
            }
        }
        if (docs == null) {
            throw new AssertionError("documents were not stored");
        }
        long docsGuid = UpdateBuilder.itemGuid(docs);
        long sackGuid = UpdateBuilder.itemGuid(sack);
        long helmGuid = UpdateBuilder.itemGuid(helm);
        assertEquals((int) docsGuid, client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1));
        assertEquals((int) (docsGuid >>> 32), client.valuesField(sackGuid, UpdateFields.CONTAINER_FIELD_SLOT_1 + 1));
        assertEquals((int) sackGuid, createField(client, docsGuid, UpdateFields.ITEM_FIELD_CONTAINED));
        assertEquals((int) (sackGuid >>> 32), createField(client, docsGuid, UpdateFields.ITEM_FIELD_CONTAINED + 1));
        assertEquals((int) helmGuid, helmStillThere(client, p.guid, helmGuid));
    }

    @Test
    void chooseRewardWhenBagStackHasRoomShouldGrowThatStack() throws Exception {
        World world = World.inMemory();
        ItemTemplate proto = world.objectMgr.items.get(Content.ITEM_REFRESHING_SPRING_WATER);
        if (proto == null) {
            proto = new ItemTemplate();
            proto.entry = Content.ITEM_REFRESHING_SPRING_WATER;
            world.objectMgr.items.put(proto.entry, proto);
        }
        proto.stackable = 20;
        world.objectMgr.questGivers.put(Content.NPC_INNKEEPER_FARLEY,
                new java.util.ArrayList<>(java.util.List.of(Content.QUEST_REST_AND_RELAXATION)));
        world.objectMgr.questInvolved.put(Content.NPC_INNKEEPER_FARLEY,
                new java.util.ArrayList<>(java.util.List.of(Content.QUEST_REST_AND_RELAXATION)));
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "SackStack", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();

        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));

        Creature farley = world.objectMgr.spawnCreature(
                Content.NPC_INNKEEPER_FARLEY, 0, p.x, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(farley);
        WowBuffer accept = new WowBuffer(12);
        accept.putU64(farley.guid);
        accept.putU32(Content.QUEST_REST_AND_RELAXATION);
        client.handle(world, Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, accept.array());

        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            Item junk = new Item(world.nextItemGuid(), 117);
            junk.bag = 0;
            junk.slot = slot;
            p.items.put((int) junk.guid, junk);
        }
        Item water = new Item(world.nextItemGuid(), Content.ITEM_REFRESHING_SPRING_WATER);
        water.bag = sack.slot;
        water.slot = 0;
        water.count = 1;
        p.items.put((int) water.guid, water);
        for (int slot = 1; slot < sack.containerSlots; slot++) {
            Item junk = new Item(world.nextItemGuid(), 117);
            junk.bag = sack.slot;
            junk.slot = slot;
            p.items.put((int) junk.guid, junk);
        }

        int before = p.items.size();
        client.clear();
        WowBuffer choose = new WowBuffer(16);
        choose.putU64(farley.guid);
        choose.putU32(Content.QUEST_REST_AND_RELAXATION);
        choose.putU32(0);
        client.handle(world, Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, choose.array());

        assertEquals(6, water.count);
        assertEquals(before, p.items.size());
        assertEquals(6, client.valuesField(UpdateBuilder.itemGuid(water), UpdateFields.ITEM_FIELD_STACK_COUNT));
    }

    /**
     * TP-SL14-029. The quest asks for two waters and the player already holds one, so one more
     * must merge into that stack. No backpack or pouch slot is free.
     */
    @Test
    void acceptQuestWhenOnlyPartialStackHasRoomShouldGrowThatStack() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = loginWithWaterSource(world, client, "SackSrcRoom", 2);
        Item water = fillBagsAroundWater(world, p, 1);
        int before = p.items.size();

        client.clear();
        acceptRestAndRelaxation(world, client, p);

        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        assertEquals(Content.QUEST_REST_AND_RELAXATION,
                client.valuesField(p.guid, UpdateFields.PLAYER_QUEST_LOG_1_1));
        assertEquals(2, water.count);
        assertEquals(before, p.items.size());
        assertEquals(2, client.valuesField(UpdateBuilder.itemGuid(water), UpdateFields.ITEM_FIELD_STACK_COUNT));
    }

    /** TP-SL14-029. A full water stack and no empty slot still answers inventory-full. */
    @Test
    void acceptQuestWhenBagStackIsFullShouldSendInventoryFull() throws Exception {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = loginWithWaterSource(world, client, "SackSrcFull", 21);
        Item water = fillBagsAroundWater(world, p, 20);

        client.clear();
        acceptRestAndRelaxation(world, client, p);

        assertEquals(50, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0] & 0xFF);
        assertEquals(20, water.count);
        for (int id : p.questLogId) {
            assertFalse(id == Content.QUEST_REST_AND_RELAXATION);
        }
    }

    /** Source count is the quest total. The player already holds {@code held}, so the shortfall is the rest. */
    private static Player loginWithWaterSource(World world, WowClientDouble client, String name, int sourceCount)
            throws Exception {
        ItemTemplate proto = world.objectMgr.items.get(Content.ITEM_REFRESHING_SPRING_WATER);
        if (proto == null) {
            proto = new ItemTemplate();
            proto.entry = Content.ITEM_REFRESHING_SPRING_WATER;
            world.objectMgr.items.put(proto.entry, proto);
        }
        proto.stackable = 20;
        world.objectMgr.quests.put(Content.QUEST_REST_AND_RELAXATION, new org.tbc.world.content.QuestTemplate(
                Content.QUEST_REST_AND_RELAXATION, "Rest and Relaxation", 1, 0, 0, "", "",
                0, 0, 0, 0, 5, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0,
                Content.ITEM_REFRESHING_SPRING_WATER, sourceCount));
        world.objectMgr.questGivers.put(Content.NPC_INNKEEPER_FARLEY,
                new java.util.ArrayList<>(java.util.List.of(Content.QUEST_REST_AND_RELAXATION)));
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        return client.session().player();
    }

    /** Backpack 23–38 and pouch 19 are full. Slot 0 of the pouch is water at {@code waterCount}. */
    private static Item fillBagsAroundWater(World world, Player p, int waterCount) {
        Item sack = new Item(world.nextItemGuid(), 5576);
        sack.bag = 0;
        sack.slot = Player.INVENTORY_SLOT_BAG_START;
        sack.itemClass = 1;
        sack.containerSlots = 10;
        p.items.put((int) sack.guid, sack);
        p.setGuid(invSlot(sack.slot), UpdateBuilder.itemGuid(sack));
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            Item junk = new Item(world.nextItemGuid(), 117);
            junk.bag = 0;
            junk.slot = slot;
            p.items.put((int) junk.guid, junk);
        }
        Item water = new Item(world.nextItemGuid(), Content.ITEM_REFRESHING_SPRING_WATER);
        water.bag = sack.slot;
        water.slot = 0;
        water.count = waterCount;
        p.items.put((int) water.guid, water);
        for (int slot = 1; slot < sack.containerSlots; slot++) {
            Item junk = new Item(world.nextItemGuid(), 117);
            junk.bag = sack.slot;
            junk.slot = slot;
            p.items.put((int) junk.guid, junk);
        }
        return water;
    }

    private static void acceptRestAndRelaxation(World world, WowClientDouble client, Player p) {
        Creature farley = world.objectMgr.spawnCreature(
                Content.NPC_INNKEEPER_FARLEY, 0, p.x, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(farley);
        WowBuffer accept = new WowBuffer(12);
        accept.putU64(farley.guid);
        accept.putU32(Content.QUEST_REST_AND_RELAXATION);
        client.handle(world, Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, accept.array());
    }

    /** A missing player-slot update means the head slot was left alone. A zero would be the bag-slot mixup. */
    private static int helmStillThere(WowClientDouble client, long playerGuid, long helmGuid) {
        return slotStillThere(client, playerGuid, invSlot(0), helmGuid);
    }

    /** A missing update means the slot was left alone. A zero would be a cleared bag. */
    private static int slotStillThere(WowClientDouble client, long playerGuid, int field, long still) {
        try {
            return client.valuesField(playerGuid, field);
        } catch (AssertionError missing) {
            if (missing.getMessage() != null && missing.getMessage().startsWith("no VALUES update")) {
                return (int) still;
            }
            throw missing;
        }
    }

    private static int invSlot(int slot) {
        return UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2;
    }

    private static int createField(WowClientDouble client, long guid, int field) throws Exception {
        for (int i = 0; i < client.opcodes.size(); i++) {
            byte[] raw = inflate(client.opcodes.get(i), client.payloads.get(i));
            Integer v = readCreateField(raw, guid, field);
            if (v != null) {
                return v;
            }
        }
        throw new AssertionError("no create field " + field + " for " + Long.toHexString(guid));
    }

    private static Integer readCreateField(byte[] raw, long guid, int field) {
        if (raw == null || raw.length < 8) {
            return null;
        }
        WowBuffer b = new WowBuffer(raw);
        b.getU32();
        b.getU8();
        if (b.remaining() == 0 || b.getU8() != UpdateBuilder.UPDATETYPE_CREATE_OBJECT) {
            return null;
        }
        if (b.getPackedGuid() != guid) {
            return null;
        }
        b.getU8();
        b.getU8();
        b.getU32();
        b.getU32();
        int nblocks = b.getU8();
        int[] mask = new int[nblocks];
        for (int i = 0; i < nblocks; i++) {
            mask[i] = b.getU32();
        }
        for (int i = 0; i < nblocks * 32; i++) {
            if ((mask[i / 32] & (1 << (i % 32))) == 0) {
                continue;
            }
            int v = b.getU32();
            if (i == field) {
                return v;
            }
        }
        return null;
    }

    private static byte[] inflate(int opcode, byte[] payload) throws Exception {
        if (opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT) {
            return payload;
        }
        int size = WowClientDouble.u32le(payload, 0);
        Inflater inf = new Inflater();
        inf.setInput(payload, 4, payload.length - 4);
        byte[] out = new byte[size];
        inf.inflate(out);
        inf.end();
        return out;
    }
}
