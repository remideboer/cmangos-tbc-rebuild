package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionTravel;
import org.tbc.world.content.Banker;
import org.tbc.world.content.Content;
import org.tbc.world.content.EquipRules;
import org.tbc.world.content.DurabilityCosts;
import org.tbc.world.content.ItemBinding;
import org.tbc.world.content.ItemStore;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.ReputationPrices;
import org.tbc.world.combat.GearFields;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Learning;
import org.tbc.world.spell.Gathering;
import org.tbc.world.loot.LootBag;
import org.tbc.world.spell.Unlocking;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.WeaponEnchants;
import org.tbc.world.world.SpellHits;
import org.tbc.world.world.World;

import java.util.Arrays;
import java.util.stream.IntStream;
import java.util.stream.Stream;
/**
 * What a player does with items: wear, move, split, destroy, buy, sell, and the bank. Works out where an item may go
 * and tells the client what became of each slot. Layout: spec/03-protocol/packets/inventory.md
 *
 * <p>Changes when: the rules for moving items change; also when those of vendors or of the bank do
 * (docs/split-candidates.md). Who may wear what is in {@link EquipRules}.
 * <p>Works with: {@link EquipRules} (may this be worn, and where), {@link ItemStore} (puts new items in the bags),
 * {@link Item} and {@link ItemTemplate} (what is moved), {@link SpellEngine} (casts the spell of an item),
 * {@link UpdateBuilder} (shows the slots that changed).
 */
public final class InventoryHandler {
    private InventoryHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_SWAP_INV_ITEM, InventoryHandler::swapInvItem)
                .register(Opcodes.CMSG_DESTROYITEM, InventoryHandler::destroyItem)
                .register(Opcodes.CMSG_SPLIT_ITEM, InventoryHandler::splitItem)
                .register(Opcodes.CMSG_BANKER_ACTIVATE, InventoryHandler::bankerActivate)
                .register(Opcodes.CMSG_BUY_BANK_SLOT, InventoryHandler::buyBankSlot)
                .register(Opcodes.CMSG_AUTOBANK_ITEM, (s, w, in) -> autobankItem(s, in))
                .register(Opcodes.CMSG_AUTOSTORE_BANK_ITEM, (s, w, in) -> autostoreBankItem(s, in))
                .register(Opcodes.CMSG_AUTOEQUIP_ITEM, InventoryHandler::autoequipItem)
                .register(Opcodes.CMSG_AUTOEQUIP_ITEM_SLOT, InventoryHandler::autoequipItemSlot)
                .register(Opcodes.CMSG_AUTOSTORE_BAG_ITEM, InventoryHandler::autostoreBagItem)
                .register(Opcodes.CMSG_SET_AMMO, (s, w, in) -> setAmmo(s, in))
                .register(Opcodes.CMSG_READ_ITEM, InventoryHandler::readItem)
                .register(Opcodes.CMSG_WRAP_ITEM, InventoryHandler::wrapItem)
                .register(Opcodes.CMSG_CANCEL_TEMP_ENCHANTMENT, (s, w, in) -> cancelTempEnchantment(s, in))
                .register(Opcodes.CMSG_SWAP_ITEM, InventoryHandler::swapItem)
                .register(Opcodes.CMSG_SELL_ITEM, InventoryHandler::sellItem)
                .register(Opcodes.CMSG_BUYBACK_ITEM, InventoryHandler::buybackItem)
                .register(Opcodes.CMSG_REPAIR_ITEM, InventoryHandler::repairItem)
                .register(Opcodes.CMSG_SOCKET_GEMS, SocketHandler::socketGems)
                .register(Opcodes.CMSG_USE_ITEM, InventoryHandler::useItem)
                .register(Opcodes.CMSG_OPEN_ITEM, InventoryHandler::openItem)
                .register(Opcodes.CMSG_LIST_INVENTORY, InventoryHandler::listInventory)
                .register(Opcodes.CMSG_BUY_ITEM, InventoryHandler::buyItem)
                .register(Opcodes.CMSG_BUY_ITEM_IN_SLOT, InventoryHandler::buyItemInSlot);
    }

    public static void listInventory(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.listInventory(p, world.map(p.mapId, p.instanceId), in, s::send);
    }

    public static void buyItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.buy(p, world.map(p.mapId, p.instanceId), in, false, world::nextItemGuid, s::send);
    }

    public static void buyItemInSlot(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.buy(p, world.map(p.mapId, p.instanceId), in, true, world::nextItemGuid, s::send);
    }

    /**
     * Official 8606 client sends {@link Player#INVENTORY_SLOT_BAG_0} (255) for paper-doll / backpack.
     * Server storage uses bag 0; leave real bag indices (1–4) unchanged.
     */
    static int bagIndex(int bag) {
        return bag == Player.INVENTORY_SLOT_BAG_0 ? 0 : bag;
    }

    /** Slot 0 is Battle Stance on warriors; ON_EQUIP / unequip must push later slots and attack-power mods. */
    private static int[] withAuras(Player p, int... fields) {
        return Stream.of(fields, AuraSlots.paperDollAuraFields(p), GearFields.all()).flatMapToInt(IntStream::of)
                .distinct().toArray();
    }

    /** After bag0 slot moves: refresh paper-doll visuals for any equipment slots touched. */
    private static int[] withEquipVisuals(Player p, int srcSlot, int dstSlot, int... fields) {
        boolean srcEquip = srcSlot >= 0 && srcSlot < Player.EQUIPMENT_SLOT_END;
        boolean dstEquip = dstSlot >= 0 && dstSlot < Player.EQUIPMENT_SLOT_END;
        if (srcEquip) {
            p.setVisibleItemSlot(srcSlot, p.itemAt(0, srcSlot));
        }
        if (dstEquip) {
            p.setVisibleItemSlot(dstSlot, p.itemAt(0, dstSlot));
        }
        if (!srcEquip && !dstEquip) {
            return fields;
        }
        p.refreshSheath();
        int extra = (srcEquip ? 1 : 0) + (dstEquip ? 1 : 0) + 1;
        int[] all = Arrays.copyOf(fields, fields.length + extra);
        int i = fields.length;
        if (srcEquip) {
            all[i++] = Player.visibleItemEntryField(srcSlot);
        }
        if (dstEquip) {
            all[i++] = Player.visibleItemEntryField(dstSlot);
        }
        all[i] = UpdateFields.UNIT_FIELD_BYTES_2;
        return all;
    }

    public static void swapInvItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 2) {
            return;
        }
        int src = in.getU8();
        swap(s, world, 0, src, 0, in.getU8());
    }

    /**
     * CMaNGOS Player::SwapItem merge/fill when both stacks share an entry under max stack.
     * @return true when the swap was fully handled as a merge
     */
    private static boolean tryMergeStacks(WorldSession s, World world, Item src, Item dst,
                                          int srcSlot, int dstSlot) {
        if (src == null || dst == null || src.entry != dst.entry || world == null) {
            return false;
        }
        ItemTemplate t = world.objectMgr.item(src.entry);
        if (t == null || t.stackable <= 1) {
            return false;
        }
        int max = t.stackable;
        if (src.count + dst.count <= max) {
            dst.count += src.count;
            Player p = s.player();
            p.items.remove(Guid.low(src.guid));
            int srcField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + srcSlot * 2;
            p.setGuid(srcField, 0);
            var destroyed = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, srcField, srcField + 1));
            s.send(destroyed.opcode(), destroyed.payload());
            var stack = UpdateBuilder.maybeCompress(
                    UpdateBuilder.valuesItem(dst, UpdateFields.ITEM_FIELD_STACK_COUNT));
            s.send(stack.opcode(), stack.payload());
            return true;
        }
        if (dst.count < max) {
            int move = max - dst.count;
            dst.count = max;
            src.count -= move;
            var dstStack = UpdateBuilder.maybeCompress(
                    UpdateBuilder.valuesItem(dst, UpdateFields.ITEM_FIELD_STACK_COUNT));
            s.send(dstStack.opcode(), dstStack.payload());
            var srcStack = UpdateBuilder.maybeCompress(
                    UpdateBuilder.valuesItem(src, UpdateFields.ITEM_FIELD_STACK_COUNT));
            s.send(srcStack.opcode(), srcStack.payload());
            return true;
        }
        return false;
    }
    public static void swapItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 4) {
            return;
        }
        int dstBag = bagIndex(in.getU8());
        int dstSlot = in.getU8();
        int srcBag = bagIndex(in.getU8());
        swap(s, world, srcBag, in.getU8(), dstBag, dstSlot);
    }

    private static void swap(WorldSession s, World world, int srcBag, int srcSlot, int dstBag, int dstSlot) {
        Player p = s.player();
        if (srcBag == dstBag && srcSlot == dstSlot) {
            return;
        }
        Item a = p.itemAt(srcBag, srcSlot);
        Item b = p.itemAt(dstBag, dstSlot);
        if (srcBag == 0 && dstBag == 0
                && (unequippingNonemptyBag(p, srcSlot, dstSlot) || unequippingNonemptyBag(p, dstSlot, srcSlot))) {
            sendEquipErr(s, EQUIP_ERR_NONEMPTY_BAG, a, b);
            return;
        }
        if (srcBag == 0 && dstBag == 0 && tryMergeStacks(s, world, a, b, srcSlot, dstSlot)) {
            return;
        }
        if (world != null && refused(s, world, p, a, srcBag, srcSlot, b, dstBag, dstSlot)) {
            return;
        }
        if (srcBag != 0 || dstBag != 0) {
            swapWithBag(s, p, a, b, srcBag, srcSlot, dstBag, dstSlot);
            int worn = srcBag == 0 ? srcSlot : dstBag == 0 ? dstSlot : -1;
            if (world != null && wornAt(0, worn)) {
                showWorn(s, world, p, worn);
                freeOffHand(s, world, p);
            }
            return;
        }
        exchangeBagChildren(p, srcSlot, dstSlot);
        if (a != null) {
            a.bag = dstBag;
            a.slot = dstSlot;
        }
        if (b != null) {
            b.bag = srcBag;
            b.slot = srcSlot;
        }
        int srcField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + srcSlot * 2;
        int dstField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + dstSlot * 2;
        p.setGuid(srcField, b == null ? 0 : UpdateBuilder.itemGuid(b));
        p.setGuid(dstField, a == null ? 0 : UpdateBuilder.itemGuid(a));
        if (world != null) {
            gearChanged(s, world, p);
        }
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, withAuras(p, withEquipVisuals(p, srcSlot, dstSlot,
                        srcField, srcField + 1, dstField, dstField + 1,
                        UpdateFields.UNIT_FIELD_AURA))));
        s.send(pkt.opcode(), pkt.payload());
        if (world != null && (wornAt(0, srcSlot) || wornAt(0, dstSlot))) {
            freeOffHand(s, world, p);
        }
    }

    private static boolean wornAt(int bag, int slot) {
        return bag == 0 && slot >= 0 && slot < Player.EQUIPMENT_SLOT_END;
    }

    /** What the character wears changes only as EquipRules allows; the refusal names the item it is about. */
    private static boolean refused(WorldSession s, World world, Player p, Item a, int srcBag, int srcSlot,
                                   Item b, int dstBag, int dstSlot) {
        return cannotLeave(s, world, p, a, srcBag, srcSlot, b)
                || cannotLeave(s, world, p, b, dstBag, dstSlot, a)
                || cannotEnter(s, world, p, a, dstBag, dstSlot, b)
                || cannotEnter(s, world, p, b, srcBag, srcSlot, a);
    }

    private static boolean cannotLeave(WorldSession s, World world, Player p, Item it, int bag, int slot, Item other) {
        return it != null && wornAt(bag, slot)
                && answer(s, world, p, p.alive() ? EquipRules.takeOff(p, slot, world.objectMgr::item) : EquipRules.DEAD,
                        it, other);
    }

    private static boolean cannotEnter(WorldSession s, World world, Player p, Item it, int bag, int slot, Item other) {
        if (it == null || bag != 0 || slot < 0 || slot >= Player.INVENTORY_SLOT_BAG_END) {
            return false;
        }
        int reason = p.alive() ? EquipRules.wear(p, it, slot, world.objectMgr::item) : EquipRules.DEAD;
        if (reason == EquipRules.OK && world.spells.castingSpell(p) != 0) {
            reason = EQUIP_ERR_CANT_DO_RIGHT_NOW;
        }
        // A shield or second weapon needs a place of its own in the bags before a two-handed weapon comes.
        if (reason == EquipRules.OK && slot == Player.EQUIPMENT_SLOT_MAINHAND
                && p.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND) != null
                && EquipRules.twoHander(world.objectMgr.item(it.entry)) && freeBag(p) < 0) {
            reason = EquipRules.CANT_BE_SWAPPED;
        }
        return answer(s, world, p, reason, it, other);
    }

    /** True: refused, and told so. */
    private static boolean answer(WorldSession s, World world, Player p, int reason, Item it, Item other) {
        if (reason == EquipRules.OK) {
            return false;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        sendEquipErr(s, reason, it, other, reason == EquipRules.LEVEL && t != null ? t.requiredLevel : 0);
        return true;
    }

    /** The backpack (0) or the first bag with room; -1 when all are full. */
    private static int freeBag(Player p) {
        for (int bag = 0; bag < Player.INVENTORY_SLOT_BAG_END; bag = bag == 0 ? Player.INVENTORY_SLOT_BAG_START : bag + 1) {
            if (firstFreeContainerSlot(p, bag) >= 0) {
                return bag;
            }
        }
        return -1;
    }

    private static void freeOffHand(WorldSession s, World world, Player p) {
        int bag = EquipRules.needsBothHands(p, world.objectMgr::item) ? freeBag(p) : -1;
        if (bag >= 0) {
            swapWithBag(s, p, p.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND), null, 0, Player.EQUIPMENT_SLOT_OFFHAND,
                    bag, firstFreeContainerSlot(p, bag));
            showWorn(s, world, p, Player.EQUIPMENT_SLOT_OFFHAND);
        }
    }

    /** The paper doll and the sheet after a slot of the character changed. */
    private static void showWorn(WorldSession s, World world, Player p, int slot) {
        gearChanged(s, world, p);
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, withAuras(p, withEquipVisuals(p, -1, slot,
                        UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE,
                        UpdateFields.UNIT_FIELD_BASEATTACKTIME))));
        s.send(pkt.opcode(), pkt.payload());
    }

    /**
     * CMaNGOS Player::SwapItem into an equipped bag: no position change unless the bag slot
     * update and ITEM_FIELD_CONTAINED go out on the same call.
     */
    private static void swapWithBag(WorldSession s, Player p, Item srcItem, Item dstItem,
                                    int srcBag, int srcSlot, int dstBag, int dstSlot) {
        Item srcHolder = srcBag == 0 ? null : p.itemAt(0, srcBag);
        Item dstHolder = dstBag == 0 ? null : p.itemAt(0, dstBag);
        if (srcBag != 0 && !bagAccepts(srcHolder, srcSlot)) {
            return;
        }
        if (dstBag != 0 && !bagAccepts(dstHolder, dstSlot)) {
            return;
        }
        if (srcItem != null && srcItem == dstHolder) {
            return;
        }
        if (dstItem != null && dstItem == srcHolder) {
            return;
        }
        if (srcItem != null) {
            srcItem.bag = dstBag;
            srcItem.slot = dstSlot;
        }
        if (dstItem != null) {
            dstItem.bag = srcBag;
            dstItem.slot = srcSlot;
        }
        publishSlot(s, p, srcBag, srcSlot, srcHolder, dstItem);
        publishSlot(s, p, dstBag, dstSlot, dstHolder, srcItem);
        if (srcItem != null) {
            long contained = dstBag == 0 ? p.guid : UpdateBuilder.itemGuid(dstHolder);
            sendItem(s, UpdateBuilder.valuesItemGuid(srcItem, UpdateFields.ITEM_FIELD_CONTAINED, contained));
        }
        if (dstItem != null) {
            long contained = srcBag == 0 ? p.guid : UpdateBuilder.itemGuid(srcHolder);
            sendItem(s, UpdateBuilder.valuesItemGuid(dstItem, UpdateFields.ITEM_FIELD_CONTAINED, contained));
        }
    }

    private static boolean bagAccepts(Item holder, int slot) {
        return UpdateBuilder.isContainer(holder) && holder.containerSlots > 0
                && slot >= 0 && slot < holder.containerSlots;
    }

    private static void publishSlot(WorldSession s, Player p, int bag, int slot, Item holder, Item occupant) {
        long guid = occupant == null ? 0L : UpdateBuilder.itemGuid(occupant);
        if (bag == 0) {
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2;
            p.setGuid(field, guid);
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            s.send(pkt.opcode(), pkt.payload());
            return;
        }
        int field = UpdateFields.CONTAINER_FIELD_SLOT_1 + slot * 2;
        sendItem(s, UpdateBuilder.valuesItemGuid(holder, field, guid));
    }

    private static void sendItem(WorldSession s, byte[] raw) {
        var pkt = UpdateBuilder.maybeCompress(raw);
        s.send(pkt.opcode(), pkt.payload());
    }

    /** Contents are addressed by the equipped bag's slot, so they follow that bag. */
    private static void exchangeBagChildren(Player p, int srcSlot, int dstSlot) {
        if (!bagEquipmentSlot(srcSlot) || !bagEquipmentSlot(dstSlot) || srcSlot == dstSlot) {
            return;
        }
        for (Item child : p.items.values()) {
            if (child.bag == srcSlot) {
                child.bag = -1;
            }
        }
        for (Item child : p.items.values()) {
            if (child.bag == dstSlot) {
                child.bag = srcSlot;
            }
        }
        for (Item child : p.items.values()) {
            if (child.bag == -1) {
                child.bag = dstSlot;
            }
        }
    }

    private static boolean bagEquipmentSlot(int slot) {
        return slot >= Player.INVENTORY_SLOT_BAG_START && slot < Player.INVENTORY_SLOT_BAG_END;
    }

    /** CanUnequipItem: a non-empty equipped bag may move only onto another bag slot. */
    private static boolean unequippingNonemptyBag(Player p, int from, int to) {
        if (from < Player.INVENTORY_SLOT_BAG_START || from >= Player.INVENTORY_SLOT_BAG_END) {
            return false;
        }
        if (to >= Player.INVENTORY_SLOT_BAG_START && to < Player.INVENTORY_SLOT_BAG_END) {
            return false;
        }
        return !containerEmpty(p, from);
    }

    /** True when slot is not a container, or the container has no child items. */
    private static boolean containerEmpty(Player p, int slot) {
        Item holder = p.itemAt(0, slot);
        if (holder == null || !UpdateBuilder.isContainer(holder) || holder.containerSlots <= 0) {
            return true;
        }
        for (Item child : p.items.values()) {
            if (child != holder && child.bag == slot) {
                return false;
            }
        }
        return true;
    }

    /**
     * SMSG_INVENTORY_CHANGE_FAILURE: result, two raw guids, bag. inventory.md. The client keeps an item locked until it
     * reads the guid here.
     */
    static void sendEquipErr(WorldSession s, int result, Item refused, Item other) {
        sendEquipErr(s, result, refused, other, 0);
    }

    /** {@code level}: "You must reach level %d to use that item." */
    private static void sendEquipErr(WorldSession s, int result, Item refused, Item other, int level) {
        WowBuffer b = new WowBuffer(result == EquipRules.LEVEL ? 22 : 18);
        b.putU8(result);
        b.putU64(refused == null ? 0 : UpdateBuilder.itemGuid(refused));
        b.putU64(other == null ? 0 : UpdateBuilder.itemGuid(other));
        b.putU8(0);
        if (result == EquipRules.LEVEL) {
            b.putU32(level);
        }
        s.send(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE, b.array());
    }

    /** bag, slot, count (0 = whole stack). Layout: spec/03-protocol/packets/inventory.md */
    public static void destroyItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 3) {
            return;
        }
        int bag = bagIndex(in.getU8());
        int slot = in.getU8();
        in.getU8();
        Item it = p.itemAt(bag, slot);
        if (it == null) {
            return;
        }
        if (bag == 0 && !containerEmpty(p, slot)) {
            sendEquipErr(s, EQUIP_ERR_NONEMPTY_BAG, it, null);
            return;
        }
        if (world != null && cannotLeave(s, world, p, it, bag, slot, null)) {
            return;
        }
        p.items.remove((int) it.guid);
        if (bag != 0) {
            Item holder = p.itemAt(0, bag);
            if (holder != null) {
                int field = UpdateFields.CONTAINER_FIELD_SLOT_1 + slot * 2;
                sendItem(s, UpdateBuilder.valuesItemGuid(holder, field, 0));
            }
            WowBuffer gone = new WowBuffer(8);
            gone.putU64(UpdateBuilder.itemGuid(it));
            s.send(Opcodes.SMSG_DESTROY_OBJECT, gone.array());
            return;
        }
        int destroyedSlot = it.slot;
        int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2;
        p.setGuid(field, 0);
        if (world != null) {
            gearChanged(s, world, p);
        }
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, withAuras(p, withEquipVisuals(p, destroyedSlot, -1,
                        field, field + 1,
                        UpdateFields.UNIT_FIELD_AURA))));
        s.send(pkt.opcode(), pkt.payload());
    }

    /** srcbag, srcslot, dstbag, dstslot, count. count 0 or same pos: ignore. inventory.md */
    public static void splitItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 5) {
            return;
        }
        int srcBag = bagIndex(in.getU8());
        int srcSlot = in.getU8();
        int dstBag = bagIndex(in.getU8());
        int dstSlot = in.getU8();
        int count = in.getU8();
        if (count == 0 || (srcBag == dstBag && srcSlot == dstSlot)) {
            return;
        }
        if (srcBag != 0 || dstBag != 0) {
            splitIntoContainer(s, world, p, srcBag, srcSlot, dstBag, dstSlot, count);
            return;
        }
        Item src = p.itemAt(srcBag, srcSlot);
        if (src == null || src.count <= count || p.itemAt(dstBag, dstSlot) != null) {
            return;
        }
        src.count -= count;
        Item split = new Item(world.nextItemGuid(), src.entry);
        split.ownerGuid = Guid.low(p.guid);
        split.bag = dstBag;
        split.slot = dstSlot;
        split.count = count;
        ItemStore.fill(split, world.objectMgr.item(split.entry));
        p.items.put((int) split.guid, split);
        int dstField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + dstSlot * 2;
        p.setGuid(dstField, UpdateBuilder.itemGuid(split));
        var created = UpdateBuilder.maybeCompress(UpdateBuilder.createItem(split, p.guid));
        s.send(created.opcode(), created.payload());
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, dstField, dstField + 1));
        s.send(pkt.opcode(), pkt.payload());
    }

    /**
     * CMaNGOS Player::SplitItem into or out of an equipped bag: source stack count, a new item
     * create, and the destination slot GUID. Count that empties the source is refused.
     */
    private static void splitIntoContainer(WorldSession s, World world, Player p,
                                           int srcBag, int srcSlot, int dstBag, int dstSlot, int count) {
        if (srcBag != 0 && !bagAccepts(p.itemAt(0, srcBag), srcSlot)) {
            return;
        }
        if (dstBag != 0 && !bagAccepts(p.itemAt(0, dstBag), dstSlot)) {
            return;
        }
        Item src = p.itemAt(srcBag, srcSlot);
        if (src == null || world == null || src.count <= count || p.itemAt(dstBag, dstSlot) != null) {
            return;
        }
        src.count -= count;
        Item split = new Item(world.nextItemGuid(), src.entry);
        split.ownerGuid = Guid.low(p.guid);
        split.bag = dstBag;
        split.slot = dstSlot;
        split.count = count;
        ItemStore.fill(split, world.objectMgr.item(split.entry));
        p.items.put((int) split.guid, split);
        sendItem(s, UpdateBuilder.valuesItem(src, UpdateFields.ITEM_FIELD_STACK_COUNT));
        var created = UpdateBuilder.maybeCompress(UpdateBuilder.createItem(split, p.guid, p.items.values()));
        s.send(created.opcode(), created.payload());
        publishSlot(s, p, dstBag, dstSlot, dstBag == 0 ? null : p.itemAt(0, dstBag), split);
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
        if (!bagAccepts(holder, srcSlot)) {
            return;
        }
        Item it = p.itemAt(srcBag, srcSlot);
        int dest = p.firstFreeBankSlot();
        if (it == null || dest < 0) {
            return;
        }
        swapWithBag(s, p, it, null, srcBag, srcSlot, 0, dest);
    }

    /** srcbag, srcslot. Always inventory → bank. inventory.md */
    public static void autobankItem(WorldSession s, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 2) {
            return;
        }
        int srcBag = bagIndex(in.getU8());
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
        int srcBag = bagIndex(in.getU8());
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

    /** srcbag, srcslot. CanEquipItem then equip or swap. inventory.md */
    public static void autoequipItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 2) {
            return;
        }
        int srcBag = bagIndex(in.getU8());
        int srcSlot = in.getU8();
        Item it = p.itemAt(srcBag, srcSlot);
        if (it == null) {
            return;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        int dest = t == null ? world.objectMgr.destEquipSlot(p, it.inventoryType)
                : EquipRules.slotFor(p, t, world.objectMgr::item);
        if (dest < 0) {
            sendEquipErr(s, EquipRules.NOT_EQUIPPABLE, it, null);
        } else {
            equipInto(s, world, p, it, dest);
        }
    }

    /**
     * raw item guid, slot: what {@code /equipslot} sends. CMaNGOS HandleAutoEquipItemSlotOpcode, which is a swap with a
     * slot of the character. inventory.md
     */
    public static void autoequipItemSlot(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 9) {
            return;
        }
        long guid = in.getU64();
        int dest = in.getU8();
        Item it = p.items.values().stream().filter(i -> UpdateBuilder.itemGuid(i) == guid).findFirst().orElse(null);
        if (dest >= Player.EQUIPMENT_SLOT_END || it == null) {
            return;
        }
        equipInto(s, world, p, it, dest);
    }

    /** What was worn there takes the place of {@code it}. */
    private static void equipInto(WorldSession s, World world, Player p, Item it, int dest) {
        Item occupied = p.itemAt(0, dest);
        if (it == occupied || refused(s, world, p, it, it.bag, it.slot, occupied, 0, dest)) {
            return;
        }
        if (it.bag != 0) {
            equipFromContainer(s, world, p, it, dest);
            return;
        }
        int srcSlot = it.slot;
        if (unequippingNonemptyBag(p, dest, srcSlot)) {
            sendEquipErr(s, EQUIP_ERR_NONEMPTY_BAG, it, occupied);
            return;
        }
        it.slot = dest;
        if (occupied != null) {
            occupied.slot = srcSlot;
        }
        int srcField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + srcSlot * 2;
        int dstField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + dest * 2;
        p.setGuid(srcField, occupied == null ? 0 : UpdateBuilder.itemGuid(occupied));
        p.setGuid(dstField, UpdateBuilder.itemGuid(it));
        gearChanged(s, world, p);
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, withAuras(p, withEquipVisuals(p, srcSlot, dest,
                        srcField, srcField + 1, dstField, dstField + 1,
                        UpdateFields.UNIT_FIELD_AURA))));
        s.send(pkt.opcode(), pkt.payload());
        freeOffHand(s, world, p);
        if (dest >= Player.INVENTORY_SLOT_BAG_START && dest < Player.INVENTORY_SLOT_BAG_END) {
            WowBuffer opened = new WowBuffer(8);
            opened.putU64(UpdateBuilder.itemGuid(it));
            s.send(Opcodes.SMSG_OPEN_CONTAINER, opened.array());
        }
    }

    /**
     * CMaNGOS HandleAutoEquipItem when the source is an equipped bag: RemoveItem on the bag,
     * then EquipItem. Slot GUIDs go out with the move; weapon line follows.
     */
    private static void equipFromContainer(WorldSession s, World world, Player p, Item it, int dest) {
        swapWithBag(s, p, it, p.itemAt(0, dest), it.bag, it.slot, 0, dest);
        if (it.bag != 0 || it.slot != dest) {
            return;
        }
        showWorn(s, world, p, dest);
        freeOffHand(s, world, p);
        if (dest >= Player.INVENTORY_SLOT_BAG_START && dest < Player.INVENTORY_SLOT_BAG_END) {
            WowBuffer opened = new WowBuffer(8);
            opened.putU64(UpdateBuilder.itemGuid(it));
            s.send(Opcodes.SMSG_OPEN_CONTAINER, opened.array());
        }
    }

    /**
     * CMaNGOS HandleAutoStoreBagItem: free slot in {@code dstBag} (equipped bag or backpack),
     * then the same slot and contained updates as a drag.
     */
    private static void storeIntoContainer(WorldSession s, World world, Player p,
                                           int srcBag, int srcSlot, int dstBag) {
        Item it = p.itemAt(srcBag, srcSlot);
        if (it == null) {
            return;
        }
        int dest = firstFreeContainerSlot(p, dstBag);
        if (dest < 0 || (srcBag == dstBag && dest == srcSlot)) {
            return;
        }
        if (world != null && cannotLeave(s, world, p, it, srcBag, srcSlot, null)) {
            return;
        }
        swapWithBag(s, p, it, null, srcBag, srcSlot, dstBag, dest);
        if (world != null && wornAt(srcBag, srcSlot) && it.slot != srcSlot) {
            showWorn(s, world, p, srcSlot);
        }
    }

    private static int firstFreeContainerSlot(Player p, int bag) {
        if (bag == 0) {
            return p.firstFreeBagSlot();
        }
        Item holder = p.itemAt(0, bag);
        if (holder == null || !UpdateBuilder.isContainer(holder) || holder.containerSlots <= 0) {
            return -1;
        }
        for (int slot = 0; slot < holder.containerSlots; slot++) {
            if (p.itemAt(bag, slot) == null) {
                return slot;
            }
        }
        return -1;
    }

    /** srcbag, srcslot, dstbag. Store into a free slot of dstbag. inventory.md */
    public static void autostoreBagItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 3) {
            return;
        }
        int srcBag = bagIndex(in.getU8());
        int srcSlot = in.getU8();
        int dstBag = bagIndex(in.getU8());
        if (srcBag != 0 || dstBag != 0) {
            storeIntoContainer(s, world, p, srcBag, srcSlot, dstBag);
            return;
        }
        Item it = p.itemAt(srcBag, srcSlot);
        int dest = p.firstFreeBagSlot();
        if (it == null || dest < 0 || dest == srcSlot || cannotLeave(s, world, p, it, srcBag, srcSlot, null)) {
            return;
        }
        int srcField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + srcSlot * 2;
        int dstField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + dest * 2;
        it.slot = dest;
        p.setGuid(srcField, 0);
        p.setGuid(dstField, UpdateBuilder.itemGuid(it));
        gearChanged(s, world, p);
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, withAuras(p, withEquipVisuals(p, srcSlot, dest,
                        srcField, srcField + 1, dstField, dstField + 1,
                        UpdateFields.UNIT_FIELD_AURA))));
        s.send(pkt.opcode(), pkt.payload());
    }

    /** item uint32; 0 = clear. PLAYER_AMMO_ID. inventory.md */
    public static void setAmmo(WorldSession s, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 4) {
            return;
        }
        int item = in.getU32();
        p.setInt(UpdateFields.PLAYER_AMMO_ID, item);
        // The arrows are part of the damage on the character sheet.
        p.gearStale = true;
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_AMMO_ID));
        s.send(pkt.opcode(), pkt.payload());
    }

    /** bag, slot. PageText → SMSG_READ_ITEM_OK raw guid. inventory.md */
    public static void readItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 2) {
            return;
        }
        int bag = bagIndex(in.getU8());
        int slot = in.getU8();
        Item it = p.itemAt(bag, slot);
        if (it == null) {
            return;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        if (t == null || t.pageText == 0) {
            return;
        }
        WowBuffer ok = new WowBuffer(8);
        ok.putU64(UpdateBuilder.itemGuid(it));
        s.send(Opcodes.SMSG_READ_ITEM_OK, ok.array());
    }

    /**
     * Same wrap rules as the backpack path. Paper and gift may sit in an equipped bag;
     * the slot clear then goes to that container, and the wrapped flag goes on the item.
     */
    private static void wrapFromContainer(WorldSession s, World world, Player p,
                                          int paperBag, int paperSlot, int itemBag, int itemSlot) {
        Item paper = p.itemAt(paperBag, paperSlot);
        Item gift = p.itemAt(itemBag, itemSlot);
        if (paper == null || gift == null || paper == gift) {
            return;
        }
        if (itemBag == 0 && itemSlot < Player.INVENTORY_SLOT_BAG_START) {
            return;
        }
        if (itemBag != 0 && !bagAccepts(p.itemAt(0, itemBag), itemSlot)) {
            return;
        }
        if (paperBag != 0 && !bagAccepts(p.itemAt(0, paperBag), paperSlot)) {
            return;
        }
        if (gift.count != 1 || (gift.flags & Content.ITEM_DYNFLAG_WRAPPED) != 0) {
            return;
        }
        if (gift.inventoryType == 18 || gift.soulbound) {
            return;
        }
        ItemTemplate giftTpl = world.objectMgr.item(gift.entry);
        if (giftTpl != null && giftTpl.maxCount > 0) {
            return;
        }
        ItemTemplate t = world.objectMgr.item(paper.entry);
        if (t == null || (t.flags & Content.ITEM_FLAG_IS_WRAPPER) == 0 || t.stackable <= 1) {
            return;
        }
        if (paper.count > 1) {
            paper.count--;
            sendItem(s, UpdateBuilder.valuesItem(paper, UpdateFields.ITEM_FIELD_STACK_COUNT));
        } else {
            p.items.remove((int) paper.guid);
            clearHeldSlot(s, p, paperBag, paperSlot);
        }
        gift.flags = Content.ITEM_DYNFLAG_WRAPPED;
        sendItem(s, UpdateBuilder.valuesItem(gift, UpdateFields.ITEM_FIELD_FLAGS));
    }

    private static void clearHeldSlot(WorldSession s, Player p, int bag, int slot) {
        if (bag == 0) {
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2;
            p.setGuid(field, 0);
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            s.send(pkt.opcode(), pkt.payload());
            return;
        }
        Item holder = p.itemAt(0, bag);
        if (holder != null) {
            sendItem(s, UpdateBuilder.valuesItemGuid(holder,
                    UpdateFields.CONTAINER_FIELD_SLOT_1 + slot * 2, 0));
        }
    }

    /** gift_bag, gift_slot, item_bag, item_slot. Consume 1 wrapper; ITEM_DYNFLAG_WRAPPED. inventory.md */
    public static void wrapItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 4) {
            return;
        }
        if (p.channeling) {
            return;
        }
        int giftBag = bagIndex(in.getU8());
        int giftSlot = in.getU8();
        int itemBag = bagIndex(in.getU8());
        int itemSlot = in.getU8();
        if (giftBag != 0 || itemBag != 0) {
            wrapFromContainer(s, world, p, giftBag, giftSlot, itemBag, itemSlot);
            return;
        }
        Item paper = p.itemAt(giftBag, giftSlot);
        Item gift = p.itemAt(itemBag, itemSlot);
        if (paper == null || gift == null || paper == gift) {
            return;
        }
        if (itemSlot < Player.INVENTORY_SLOT_BAG_START) {
            return;
        }
        if (gift.count != 1) {
            return;
        }
        if ((gift.flags & Content.ITEM_DYNFLAG_WRAPPED) != 0) {
            return;
        }
        if (gift.inventoryType == 18) {
            return;
        }
        if (gift.soulbound) {
            return;
        }
        ItemTemplate giftTpl = world.objectMgr.item(gift.entry);
        if (giftTpl != null && giftTpl.maxCount > 0) {
            return;
        }
        ItemTemplate t = world.objectMgr.item(paper.entry);
        if (t == null || (t.flags & Content.ITEM_FLAG_IS_WRAPPER) == 0 || t.stackable <= 1) {
            return;
        }
        int paperField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + giftSlot * 2;
        int itemField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + itemSlot * 2;
        if (paper.count > 1) {
            paper.count--;
            p.setGuid(paperField, UpdateBuilder.itemGuid(paper));
        } else {
            p.items.remove((int) paper.guid);
            p.setGuid(paperField, 0);
        }
        gift.flags = Content.ITEM_DYNFLAG_WRAPPED;
        p.setGuid(itemField, UpdateBuilder.itemGuid(gift));
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, paperField, paperField + 1, itemField, itemField + 1));
        s.send(pkt.opcode(), pkt.payload());
    }

    /** eslot uint32, bag 0 equipment. Clears TEMP_ENCHANTMENT_SLOT. No reply. inventory.md */
    public static void cancelTempEnchantment(WorldSession s, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 4) {
            return;
        }
        int eslot = in.getU32();
        if (eslot >= Player.INVENTORY_SLOT_BAG_START) {
            return;
        }
        Item it = p.itemAt(0, eslot);
        if (it == null || it.tempEnchant == 0) {
            return;
        }
        WeaponEnchants.clear(p, it, s::send);
    }

    public static final int BUYBACK_SLOT_START = 74;
    public static final int BUYBACK_SLOT_END = 86;
    /** Item.h EQUIP_ERR_CAN_ONLY_DO_WITH_EMPTY_BAGS. */
    public static final int EQUIP_ERR_NONEMPTY_BAG = 31;
    public static final int EQUIP_ERR_ITEM_LOCKED = 36;
    public static final int EQUIP_ERR_CANT_DO_RIGHT_NOW = 39;
    public static final int EQUIP_ERR_LOOT_CANT_LOOT_THAT_NOW = 66;
    public static final int SELL_ERR_CANT_FIND_ITEM = 1;
    public static final int SELL_ERR_CANT_SELL_ITEM = 2;
    public static final int SELL_ERR_CANT_FIND_VENDOR = 3;
    public static final int TEMP_ENCHANTMENT_SLOT = 1;
    public static final int ENCHANT_SLOT_FIELDS = 3;
    /** ItemPrototype.h ITEM_SPELLTRIGGER_ON_USE. */
    public static final int ITEM_SPELLTRIGGER_ON_USE = 0;
    /** ItemPrototype.h INVTYPE_NON_EQUIP. */
    public static final int INVTYPE_NON_EQUIP = 0;

    /** bag, slot. A lockbox stays shut until it is picked. Non-wrapped → SMSG_LOOT_RESPONSE. inventory.md */
    public static void openItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 2) {
            return;
        }
        int bag = bagIndex(in.getU8());
        int slot = in.getU8();
        Item it = p.itemAt(bag, slot);
        if (it == null) {
            return;
        }
        if ((it.flags & Content.ITEM_DYNFLAG_WRAPPED) != 0) {
            it.flags = 0;
            return;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        if (t != null && t.requiredLevel > p.level) {
            sendEquipErr(s, EQUIP_ERR_LOOT_CANT_LOOT_THAT_NOW, it, null);
            return;
        }
        if (t != null && t.lockId != 0 && (it.flags & Content.ITEM_DYNFLAG_UNLOCKED) == 0) {
            sendEquipErr(s, EQUIP_ERR_ITEM_LOCKED, it, null);
            return;
        }
        s.send(Opcodes.SMSG_LOOT_RESPONSE, LootBag.open(world, p, it));
    }

    /**
     * CMSG_USE_ITEM: bag, slot, spell_index, cast_count, raw item GUID, SpellCastTargets.
     * SpellHandler.cpp HandleUseItemOpcode → Player::CastItemUseSpell → Spell::cast → TakeCastItem.
     */
    public static void useItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 12) {
            return;
        }
        int bag = bagIndex(in.getU8());
        int slot = in.getU8();
        int spellIndex = in.getU8();
        int castCount = in.getU8();
        long itemGuid = in.getU64();
        Item it = p.itemAt(bag, slot);
        if (it == null || UpdateBuilder.itemGuid(it) != itemGuid) {
            return;
        }
        ItemTemplate proto = world.objectMgr.item(it.entry);
        if (proto == null) {
            return;
        }
        if (proto.inventoryType != INVTYPE_NON_EQUIP && it.slot >= Player.EQUIPMENT_SLOT_END) {
            return;
        }
        // Player::CanUseItem: a horse asks for Riding, a potion and a grimoire for a level.
        int refused = p.alive() ? EquipRules.click(p, proto) : EquipRules.DEAD;
        if (refused != EquipRules.OK) {
            sendEquipErr(s, refused, it, null, proto.requiredLevel);
            return;
        }
        if (ItemBinding.used(it, proto)) {
            // Without this the client asks again at every use whether the item may be bound.
            sendItem(s, UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_FLAGS));
        }
        for (int i = 0; i < proto.spellId.length; i++) {
            int spellId = proto.spellId[i];
            if (spellId == 0 || proto.spellTrigger[i] != ITEM_SPELLTRIGGER_ON_USE || i != spellIndex) {
                continue;
            }
            final int spellSlot = i;
            // WorldObject::IsSpellReady(spell, itemProto): the item slot's category replaces the spell's.
            if (!p.cooldowns.isSpellReady(spellId, world.spells.categories.categoryForItem(proto, spellId),
                    world.nowMs())) {
                world.spells.sendFail(s::send, spellId, SpellEngine.SPELL_FAILED_NOT_READY, castCount);
                return;
            }
            int lesson = Learning.recipe(proto, spellId);
            if (p.spells.contains(lesson)) {
                world.spells.sendFail(s::send, spellId, Learning.SPELL_FAILED_SPELL_LEARNED, castCount);
                return;
            }
            byte[] targets = in.remainingBytes();
            org.tbc.world.map.GameMap map = world.map(p.mapId, p.instanceId);
            var aimedAt = org.tbc.world.spell.SpellCastTargets.read(new WowBuffer(targets), itemGuid);
            if (Gathering.refuses(world, p, map, spellId, castCount, aimedAt, s::send)) {
                return;
            }
            Unit target = world.spells.rules.scriptTargets.aim(map, p, world.spells.catalog.info(spellId),
                    SpellEngine.resolve(p, map, aimedAt.unitGuid));
            int before = target == null ? 0 : target.health();
            p.castItemGuid = itemGuid;
            world.spells.castFromItem(p, map, world.nowMs(), spellId, castCount,
                    new WowBuffer(targets), s::send, () -> {
                        Unlocking.finished(world, map, p, aimedAt, spellId, s::send);
                        Learning.teach(world.spells, p, lesson);
                        if (spellId == SpellEngine.HEARTHSTONE) {
                            // NearTeleportTo homebind — MSG_MOVE_TELEPORT_ACK / SMSG_NEW_WORLD; the companions come along.
                            CompanionTravel.hearth(world, p);
                        }
                        // Player::AddCooldown(spell, itemProto): item_template cooldown columns override Spell.dbc.
                        SpellInfo used = world.spells.catalog.info(spellId);
                        p.cooldowns.add(world.spells.categories.forItem(proto, spellId,
                                used == null ? 0 : used.recoveryMs()), world.nowMs());
                        takeCastItem(s, world, it, proto, spellSlot);
                        if (target instanceof Creature struck) {
                            SpellHits.struck(world, map, p, struck,
                                    world.spells.rules.healthBefore(struck, before), spellId);
                        } else {
                            SpellHits.landed(world, map, p, target, spellId);
                        }
                    });
            p.castItemGuid = 0L;
            return;
        }
        if (org.tbc.world.Deviation.COIN_FROM_ORE.on() && world.coinFromOre.isAssayOre(it.entry)) {
            world.coinFromOre.craft(p, world.map(p.mapId, p.instanceId), it.entry, world.content, s::send);
        }
    }

    /** New sheet values, and Player::VisualizeItem: what is worn for the first time binds to its owner. */
    private static void gearChanged(WorldSession s, World world, Player p) {
        world.objectMgr.applyEquippedMelee(p);
        for (Item bound : ItemBinding.worn(p, world.objectMgr.items)) {
            sendItem(s, UpdateBuilder.valuesItem(bound, UpdateFields.ITEM_FIELD_FLAGS));
        }
    }

    /**
     * Spell::TakeCastItem — negative SpellCharges means expendable; after use, DestroyItemCount 1.
     * An unstackable item with more charges loses one of them.
     * Hearthstone charges 0 → no destroy. Food/drink charges −1 → consume one from the stack.
     */
    static void takeCastItem(WorldSession s, World world, Item it, ItemTemplate proto, int spellIndex) {
        if (it == null || proto == null || spellIndex < 0 || spellIndex >= proto.spellCharges.length) {
            return;
        }
        // Only expendable (negative) charges remove the item; positive-charge items later.
        if (proto.spellCharges[spellIndex] >= 0) {
            return;
        }
        Player p = s.player();
        int now = it.charges[spellIndex];
        int left = (now == 0 ? proto.spellCharges[spellIndex] : now) + 1;
        if (proto.stackable == 1 && left < 0) {
            it.charges[spellIndex] = left;
            sendItem(s, UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_SPELL_CHARGES + spellIndex));
            return;
        }
        remove(s, world, it, 1);
    }

    /** Player::DestroyItemCount: the last of a stack leaves the bag, or the hand. */
    static void remove(WorldSession s, World world, Item it, int count) {
        Player p = s.player();
        if (it.count > count) {
            it.count -= count;
            var pkt = UpdateBuilder.maybeCompress(
                    UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_STACK_COUNT));
            s.send(pkt.opcode(), pkt.payload());
            return;
        }
        p.items.remove(Guid.low(it.guid));
        if (it.bag != 0) {
            Item holder = p.itemAt(0, it.bag);
            if (holder != null) {
                int slotField = UpdateFields.CONTAINER_FIELD_SLOT_1 + it.slot * 2;
                sendItem(s, UpdateBuilder.valuesItemGuid(holder, slotField, 0));
            }
            WowBuffer gone = new WowBuffer(8);
            gone.putU64(UpdateBuilder.itemGuid(it));
            s.send(Opcodes.SMSG_DESTROY_OBJECT, gone.array());
            return;
        }
        int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2;
        p.setGuid(field, 0);
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
        s.send(pkt.opcode(), pkt.payload());
        if (world != null) {
            gearChanged(s, world, p);
        }
    }

    public static void sellItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (p == null || in.remaining() < 16) {
            return;
        }
        long vendorGuid = in.getU64();
        long itemGuid = in.getU64();
        int count = in.remaining() > 0 ? in.getU8() & 0xFF : 0;
        if (itemGuid == 0) {
            return;
        }
        Creature vendor = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), vendorGuid,
                Content.UNIT_NPC_FLAG_VENDOR);
        if (vendor == null) {
            sendSellError(s, 0, itemGuid, SELL_ERR_CANT_FIND_VENDOR);
            return;
        }
        Item it = p.items.get(Guid.low(itemGuid));
        if (it == null) {
            return;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        if (t == null) {
            sendSellError(s, vendor.guid, itemGuid, SELL_ERR_CANT_FIND_ITEM);
            return;
        }
        if (t.sellPrice <= 0) {
            sendSellError(s, vendor.guid, itemGuid, SELL_ERR_CANT_SELL_ITEM);
            return;
        }
        int sellCount = count == 0 ? Math.max(1, it.count) : count;
        if (sellCount > it.count) {
            sendSellError(s, vendor.guid, itemGuid, SELL_ERR_CANT_SELL_ITEM);
            return;
        }
        int money = t.sellPrice * sellCount;
        int sourceBag = it.bag;
        int invSlot = it.slot;
        int invField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + invSlot * 2;
        boolean fromBag = sourceBag != 0 && sellCount >= it.count;
        if (sellCount < it.count) {
            it.count -= sellCount;
            Item sold = new Item(world.nextItemGuid(), it.entry);
            sold.ownerGuid = it.ownerGuid;
            sold.count = sellCount;
            ItemStore.fill(sold, t);
            sold.displayId = it.displayId;
            sold.inventoryType = it.inventoryType;
            sold.quality = it.quality;
            sold.delay = it.delay;
            sold.dmgMin = it.dmgMin;
            sold.dmgMax = it.dmgMax;
            addToBuyback(p, sold, money);
            var created = UpdateBuilder.maybeCompress(UpdateBuilder.createItem(sold, p.guid));
            s.send(created.opcode(), created.payload());
        } else {
            p.items.remove(Guid.low(it.guid));
            if (!fromBag) {
                p.setGuid(invField, 0);
            }
            addToBuyback(p, it, money);
        }
        p.setMoney(p.money + money);
        p.dirty = true;
        int priceField = UpdateFields.PLAYER_FIELD_BUYBACK_PRICE_1;
        int backField = UpdateFields.PLAYER_FIELD_VENDORBUYBACK_SLOT_1;
        if (fromBag) {
            Item holder = p.itemAt(0, sourceBag);
            if (holder != null) {
                int slotField = UpdateFields.CONTAINER_FIELD_SLOT_1 + invSlot * 2;
                sendItem(s, UpdateBuilder.valuesItemGuid(holder, slotField, 0));
            }
            WowBuffer gone = new WowBuffer(8);
            gone.putU64(UpdateBuilder.itemGuid(it));
            s.send(Opcodes.SMSG_DESTROY_OBJECT, gone.array());
            var bagPkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(
                    p, UpdateFields.PLAYER_FIELD_COINAGE, priceField, backField, backField + 1));
            s.send(bagPkt.opcode(), bagPkt.payload());
            return;
        }
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(
                p, invField, invField + 1, UpdateFields.PLAYER_FIELD_COINAGE, priceField, backField, backField + 1));
        s.send(pkt.opcode(), pkt.payload());
    }

    private static void addToBuyback(Player p, Item it, int money) {
        it.slot = BUYBACK_SLOT_START;
        it.bag = 0;
        p.buyback.put(BUYBACK_SLOT_START, it);
        p.setInt(UpdateFields.PLAYER_FIELD_BUYBACK_PRICE_1, money);
        p.setGuid(UpdateFields.PLAYER_FIELD_VENDORBUYBACK_SLOT_1, UpdateBuilder.itemGuid(it));
    }

    private static void sendSellError(WorldSession s, long vendorGuid, long itemGuid, int result) {
        WowBuffer err = new WowBuffer(17);
        err.putU64(vendorGuid);
        err.putU64(itemGuid);
        err.putU8(result);
        s.send(Opcodes.SMSG_SELL_ITEM, err.array());
    }

    public static void buybackItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long vendor = in.remaining() >= 8 ? in.getU64() : 0;
        if (world.content.npcs.find(p, world.map(p.mapId, p.instanceId), vendor, Content.UNIT_NPC_FLAG_VENDOR) == null) {
            sendSellError(s, 0, 0, SELL_ERR_CANT_FIND_VENDOR);
            return;
        }
        int slot = in.remaining() >= 4 ? in.getU32() : BUYBACK_SLOT_START;
        Item it = p.buyback.remove(slot);
        if (it == null) {
            return;
        }
        int bag = p.firstFreeBagSlot();
        it.slot = bag < 0 ? 23 : bag;
        p.items.put((int) it.guid, it);
        p.setGuid(UpdateFields.PLAYER_FIELD_VENDORBUYBACK_SLOT_1, 0);
        p.setInt(UpdateFields.PLAYER_FIELD_BUYBACK_PRICE_1, 0);
        int inv = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2;
        p.setGuid(inv, UpdateBuilder.itemGuid(it));
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(
                p, UpdateFields.PLAYER_FIELD_BUYBACK_PRICE_1, inv, inv + 1));
        s.send(pkt.opcode(), pkt.payload());
    }

    public static void repairItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 16) {
            return;
        }
        Player p = s.player();
        long npcGuid = in.getU64();
        long itemGuid = in.getU64();
        if (in.remaining() >= 1) {
            in.getU8();
        }
        Creature npc = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), npcGuid,
                Content.UNIT_NPC_FLAG_REPAIR);
        if (npc == null) {
            return;
        }
        float discount = ReputationPrices.rate(world.objectMgr, p, npc);
        boolean charged = false;
        if (itemGuid != 0) {
            Item it = p.items.get(Guid.low(itemGuid));
            charged = repairOne(s, world, p, it, true, discount);
        } else {
            for (Item it : p.items.values()) {
                if (!repairableSlot(it)) {
                    continue;
                }
                charged |= repairOne(s, world, p, it, true, discount);
            }
        }
        if (charged) {
            var pkt = UpdateBuilder.maybeCompress(
                    UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
            s.send(pkt.opcode(), pkt.payload());
        }
    }

    static boolean repairableSlot(Item it) {
        if (it.bag >= Player.INVENTORY_SLOT_BAG_START && it.bag < Player.INVENTORY_SLOT_BAG_END) {
            return true;
        }
        return it.bag == 0 && it.slot < Player.BANK_SLOT_ITEM_START;
    }

    static boolean repairOne(WorldSession s, World world, Player p, Item it, boolean cost, float discount) {
        if (it == null) {
            return false;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        int max = it.maxDurability;
        if (max <= 0 && t != null) {
            max = t.maxDurability;
        }
        if (max <= 0) {
            return false;
        }
        int lost = max - it.durability;
        if (cost && lost > 0) {
            if (t == null) {
                return false;
            }
            int copper = DurabilityCosts.repairCopper(
                    lost, t.itemLevel, t.itemClass, t.subClass, t.quality, discount);
            if (copper <= 0) {
                return false;
            }
            if (p.money < copper) {
                return false;
            }
            p.setMoney(p.money - copper);
        }
        if (it.durability == max) {
            return cost && lost > 0;
        }
        p.gearStale |= it.broken();
        it.durability = max;
        if (it.maxDurability <= 0) {
            it.maxDurability = max;
        }
        var itemUpd = UpdateBuilder.maybeCompress(
                UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_DURABILITY));
        s.send(itemUpd.opcode(), itemUpd.payload());
        return cost && lost > 0;
    }
}
