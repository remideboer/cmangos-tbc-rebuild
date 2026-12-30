package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Banker;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * The bank of a player: opening it, buying a slot for a bag, and moving items in and out. Layout:
 * spec/03-protocol/packets/inventory.md
 *
 * <p>Changes when: the rules of the bank change.
 * <p>Works with: {@link Banker} (shows the bank), {@link InventoryHandler} (moves an item out of a bag), {@link Content} (what a
 * slot costs, and whether the banker is near).
 */
public final class BankHandler {
    private BankHandler() {
    }

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_BANKER_ACTIVATE, BankHandler::bankerActivate)
                .register(Opcodes.CMSG_BUY_BANK_SLOT, BankHandler::buyBankSlot)
                .register(Opcodes.CMSG_AUTOBANK_ITEM, (s, w, in) -> autobankItem(s, in))
                .register(Opcodes.CMSG_AUTOSTORE_BANK_ITEM, (s, w, in) -> autostoreBankItem(s, in));
    }

    /** guid raw banker. Layout: spec/03-protocol/packets/inventory.md */
    public static void bankerActivate(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature npc = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), guid,
                Content.UNIT_NPC_FLAG_BANKER);
        if (npc == null) {
            return;
        }
        Banker.sendShowBank(npc, s::send);
    }

    /** guid raw banker. CMaNGOS HandleBuyBankSlotOpcode. inventory.md */
    public static void buyBankSlot(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature npc = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), guid,
                Content.UNIT_NPC_FLAG_BANKER);
        if (npc == null) {
            return;
        }
        int slot = p.bankBagSlotCount() + 1;
        if (slot > Player.BANK_SLOT_BAG_END - Player.BANK_SLOT_BAG_START) {
            return;
        }
        int price = Content.BANK_BAG_SLOT_PRICES[slot];
        if (p.money < price) {
            sendBuyBankSlotResult(s, Content.ERR_BANKSLOT_INSUFFICIENT_FUNDS);
            return;
        }
        p.setBankBagSlotCount(slot);
        p.setMoney(p.money - price);
        sendBuyBankSlotResult(s, Content.ERR_BANKSLOT_OK);
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(
                p, UpdateFields.PLAYER_BYTES_2, UpdateFields.PLAYER_FIELD_COINAGE));
        s.send(pkt.opcode(), pkt.payload());
    }

    private static void sendBuyBankSlotResult(WorldSession s, int result) {
        WowBuffer out = new WowBuffer(4);
        out.putU32(result);
        s.send(Opcodes.SMSG_BUY_BANK_SLOT_RESULT, out.array());
    }

    /** CMaNGOS CanBankItem from an equipped bag: clear the bag slot, fill the bank slot. */
    private static void bankFromContainer(WorldSession s, Player p, int srcBag, int srcSlot) {
        Item holder = p.itemAt(0, srcBag);
        if (!InventoryHandler.bagAccepts(holder, srcSlot)) {
            return;
        }
        Item it = p.itemAt(srcBag, srcSlot);
        int dest = p.firstFreeBankSlot();
        if (it == null || dest < 0) {
            return;
        }
        InventoryHandler.swapWithBag(s, p, it, null, srcBag, srcSlot, 0, dest);
    }

    /** srcbag, srcslot. Always inventory → bank. inventory.md */
    public static void autobankItem(WorldSession s, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 2) {
            return;
        }
        int srcBag = InventoryHandler.bagIndex(in.getU8());
        int srcSlot = in.getU8();
        if (srcBag != 0) {
            bankFromContainer(s, p, srcBag, srcSlot);
            return;
        }
        if (srcSlot >= Player.BANK_SLOT_ITEM_START) {
            return;
        }
        Item it = p.itemAt(srcBag, srcSlot);
        int dst = p.firstFreeBankSlot();
        if (it == null || dst < 0) {
            return;
        }
        int srcField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + srcSlot * 2;
        int dstField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + dst * 2;
        it.slot = dst;
        p.setGuid(srcField, 0);
        p.setGuid(dstField, UpdateBuilder.itemGuid(it));
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, srcField, srcField + 1, dstField, dstField + 1));
        s.send(pkt.opcode(), pkt.payload());
    }

    /** srcbag, srcslot. Bank pos → inventory; else → bank. inventory.md */
    public static void autostoreBankItem(WorldSession s, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 2) {
            return;
        }
        int srcBag = InventoryHandler.bagIndex(in.getU8());
        int srcSlot = in.getU8();
        if (srcBag != 0) {
            bankFromContainer(s, p, srcBag, srcSlot);
            return;
        }
        int dst;
        if (srcSlot >= Player.BANK_SLOT_ITEM_START && srcSlot < Player.BANK_SLOT_ITEM_END) {
            dst = p.firstFreeBagSlot();
        } else {
            dst = p.firstFreeBankSlot();
        }
        Item it = p.itemAt(srcBag, srcSlot);
        if (it == null || dst < 0) {
            return;
        }
        int srcField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + srcSlot * 2;
        int dstField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + dst * 2;
        it.slot = dst;
        p.setGuid(srcField, 0);
        p.setGuid(dstField, UpdateBuilder.itemGuid(it));
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, srcField, srcField + 1, dstField, dstField + 1));
        s.send(pkt.opcode(), pkt.payload());
    }
}
