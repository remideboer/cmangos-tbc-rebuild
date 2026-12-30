package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.EquipRules;
import org.tbc.world.content.ItemBinding;
import org.tbc.world.content.ItemStore;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.combat.GearFields;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Outfit;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.WeaponEnchants;
import org.tbc.world.world.World;

import java.util.Arrays;
import java.util.stream.IntStream;
import java.util.stream.Stream;
/**
 * What a player does with items in the bags and on the body: wear, move, split and destroy. Works out where an item may go
 * and tells the client what became of each slot. Layout: spec/03-protocol/packets/inventory.md
 *
 * <p>Changes when: the rules for moving items change. Who may wear what is in {@link EquipRules}; vendors, the bank and
 * using an item are in {@link VendorHandler}, {@link BankHandler} and {@link ItemUseHandler}.
 * <p>Works with: {@link EquipRules} (may this be worn, and where), {@link ItemStore} (puts new items in the bags),
 * {@link WeaponEnchants} (an oil or poison that is taken off), {@link Item} (what is moved),
 * {@link UpdateBuilder} (shows the slots that changed).
 */
public final class InventoryHandler {
    private InventoryHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_SWAP_INV_ITEM, InventoryHandler::swapInvItem)
                .register(Opcodes.CMSG_DESTROYITEM, InventoryHandler::destroyItem)
                .register(Opcodes.CMSG_SPLIT_ITEM, InventoryHandler::splitItem)
                .register(Opcodes.CMSG_AUTOEQUIP_ITEM, InventoryHandler::autoequipItem)
                .register(Opcodes.CMSG_AUTOEQUIP_ITEM_SLOT, InventoryHandler::autoequipItemSlot)
                .register(Opcodes.CMSG_AUTOSTORE_BAG_ITEM, InventoryHandler::autostoreBagItem)
                .register(Opcodes.CMSG_SET_AMMO, (s, w, in) -> setAmmo(s, in))
                .register(Opcodes.CMSG_CANCEL_TEMP_ENCHANTMENT, (s, w, in) -> cancelTempEnchantment(s, in))
                .register(Opcodes.CMSG_SWAP_ITEM, InventoryHandler::swapItem)
                .register(Opcodes.CMSG_SOCKET_GEMS, SocketHandler::socketGems);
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
            p.outfit.setVisibleItemSlot(srcSlot, p.itemAt(0, srcSlot));
        }
        if (dstEquip) {
            p.outfit.setVisibleItemSlot(dstSlot, p.itemAt(0, dstSlot));
        }
        if (!srcEquip && !dstEquip) {
            return fields;
        }
        p.outfit.refreshSheath();
        int extra = (srcEquip ? 1 : 0) + (dstEquip ? 1 : 0) + 1;
        int[] all = Arrays.copyOf(fields, fields.length + extra);
        int i = fields.length;
        if (srcEquip) {
            all[i++] = Outfit.visibleItemEntryField(srcSlot);
        }
        if (dstEquip) {
            all[i++] = Outfit.visibleItemEntryField(dstSlot);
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
    static void swapWithBag(WorldSession s, Player p, Item srcItem, Item dstItem,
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

    static boolean bagAccepts(Item holder, int slot) {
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

    static void sendItem(WorldSession s, byte[] raw) {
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
    static void sendEquipErr(WorldSession s, int result, Item refused, Item other, int level) {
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
    /** Item.h EQUIP_ERR_CAN_ONLY_DO_WITH_EMPTY_BAGS. */
    public static final int EQUIP_ERR_NONEMPTY_BAG = 31;
    public static final int EQUIP_ERR_ITEM_LOCKED = 36;
    public static final int EQUIP_ERR_CANT_DO_RIGHT_NOW = 39;
    public static final int TEMP_ENCHANTMENT_SLOT = 1;
    public static final int ENCHANT_SLOT_FIELDS = 3;

    /** New sheet values, and Player::VisualizeItem: what is worn for the first time binds to its owner. */
    private static void gearChanged(WorldSession s, World world, Player p) {
        world.objectMgr.applyEquippedMelee(p);
        for (Item bound : ItemBinding.worn(p, world.objectMgr.items)) {
            sendItem(s, UpdateBuilder.valuesItem(bound, UpdateFields.ITEM_FIELD_FLAGS));
        }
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
}
