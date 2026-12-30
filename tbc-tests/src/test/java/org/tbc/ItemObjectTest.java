package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.effects.ItemEffects;
import org.tbc.world.world.Account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-167..168: what the client reads from an item object: the charges of its spells and whether it is soulbound. */
class ItemObjectTest extends NpcScriptFixture {
    private static final int HEALTHSTONE = 990_401;
    private static final int SWORD = 990_402;
    private static final int NO_BINDING = 0;
    private static final int WHEN_PICKED_UP = 1;
    private static final int WHEN_EQUIPPED = 2;
    private static final int MAIL_ERR_EQUIP = 1;
    private static final int ERR_MAIL_BOUND_ITEM = 72;

    /** D-21: the use spell of a Healthstone stands on the second place; with 0 charges the client shows no cooldown. */
    @Test
    void aNewHealthstoneCarriesTheChargeOfItsSecondSpell() {
        ItemTemplate t = template(HEALTHSTONE, NO_BINDING);
        t.spellId[1] = 27235;
        t.spellCharges[1] = -1;

        Item stone = receive(HEALTHSTONE);

        assertEquals(0, created(stone, UpdateFields.ITEM_FIELD_SPELL_CHARGES));
        assertEquals(-1, created(stone, UpdateFields.ITEM_FIELD_SPELL_CHARGES + 1));
        assertEquals(0, created(stone, UpdateFields.ITEM_FIELD_FLAGS));
    }

    @Test
    void anItemThatBindsWhenPickedUpArrivesSoulbound() {
        template(SWORD, WHEN_PICKED_UP);

        assertEquals(1, created(receive(SWORD), UpdateFields.ITEM_FIELD_FLAGS));
    }

    @Test
    void anItemThatBindsWhenEquippedBecomesSoulboundOnceWorn() {
        template(SWORD, WHEN_EQUIPPED);
        Item sword = receive(SWORD);
        assertEquals(0, created(sword, UpdateFields.ITEM_FIELD_FLAGS));

        client.clear();
        equip(sword);

        assertEquals(Player.EQUIPMENT_SLOT_MAINHAND, sword.slot);
        assertEquals(1, sent(sword, UpdateFields.ITEM_FIELD_FLAGS));
    }

    @Test
    void anItemWithoutBindingStaysFree() {
        template(SWORD, NO_BINDING);
        Item sword = receive(SWORD);

        equip(sword);

        assertEquals(Player.EQUIPMENT_SLOT_MAINHAND, sword.slot);
        assertFalse(sword.soulbound);
    }

    @Test
    void aSoulboundItemCannotBeMailedToAnotherPlayer() {
        world.characters.create(77, "Receiver", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        template(SWORD, WHEN_PICKED_UP);
        Item sword = receive(SWORD);
        p.setMoney(10_000);

        client.sendMail(world, 1, "Receiver", "sword", "", sword.guid);

        byte[] result = client.payload(Opcodes.SMSG_SEND_MAIL_RESULT);
        assertEquals(MAIL_ERR_EQUIP, WowClientDouble.u32le(result, 8));
        assertEquals(ERR_MAIL_BOUND_ITEM, WowClientDouble.u32le(result, 12));
        assertTrue(p.items.containsValue(sword));
    }

    @Test
    void aSoulboundItemCannotBeTradedToAnotherPlayer() {
        WowClientDouble other = new WowClientDouble();
        other.connect(new Account(77, "OTHER", new byte[40], 0, 1, "Win", "x86"));
        other.login(world, world.characters.create(77, "Receiver", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        Player receiver = other.session().player();
        receiver.relocate(p.x, p.y, p.z, 0);
        template(SWORD, WHEN_PICKED_UP);
        Item sword = receive(SWORD);
        client.initiateTrade(world, receiver.guid);
        other.beginTrade(world);
        assertTrue(p.trade != null);

        client.setTradeItem(world, 0, 0, sword.slot);

        assertEquals(null, p.trade, "the trade ends");
    }

    private ItemTemplate template(int entry, int bonding) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.name = "Test item";
        t.stackable = 1;
        t.itemClass = Player.ITEM_CLASS_WEAPON;
        t.subClass = 7;
        t.inventoryType = 13;
        t.delay = 2_000;
        t.bonding = bonding;
        world.objectMgr.items.put(entry, t);
        return t;
    }

    private Item receive(int entry) {
        return ItemEffects.createItem(world.spells, p, entry, 1, 0L, client.session()::send);
    }

    private void equip(Item it) {
        WowBuffer equip = new WowBuffer(2);
        equip.putU8(255);
        equip.putU8(it.slot);
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM, equip.array());
    }

    private int sent(Item it, int field) {
        return client.valuesField(UpdateBuilder.itemGuid(it), field);
    }

    /** A field of the last create block of this item; what the block leaves out is 0 (update-object.md). */
    private int created(Item it, int field) {
        for (int i = client.opcodes.size() - 1; i >= 0; i--) {
            byte[] raw = inflated(client.opcodes.get(i), client.payloads.get(i));
            if (raw == null) {
                continue;
            }
            WowBuffer b = new WowBuffer(raw);
            b.getU32();
            b.getU8();
            if (b.getU8() != UpdateBuilder.UPDATETYPE_CREATE_OBJECT || b.getPackedGuid() != UpdateBuilder.itemGuid(it)) {
                continue;
            }
            b.getU8();
            b.getU8();
            b.getU64();
            int[] mask = new int[b.getU8()];
            for (int k = 0; k < mask.length; k++) {
                mask[k] = b.getU32();
            }
            for (int f = 0; f < field; f++) {
                if ((mask[f / 32] & (1 << (f % 32))) != 0) {
                    b.getU32();
                }
            }
            return (mask[field / 32] & (1 << (field % 32))) == 0 ? 0 : b.getU32();
        }
        throw new AssertionError("the client never saw the item");
    }

    private static byte[] inflated(int opcode, byte[] payload) {
        if (opcode == Opcodes.SMSG_UPDATE_OBJECT) {
            return payload;
        }
        if (opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT) {
            return null;
        }
        try (var in = new java.util.zip.InflaterInputStream(
                new java.io.ByteArrayInputStream(payload, 4, payload.length - 4))) {
            return in.readAllBytes();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
