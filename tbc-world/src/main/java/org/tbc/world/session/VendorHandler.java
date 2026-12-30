package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionJunk;
import org.tbc.world.content.Content;
import org.tbc.world.content.DurabilityCosts;
import org.tbc.world.content.ItemStore;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.ReputationPrices;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.function.BiConsumer;

/**
 * Trading with a vendor: the list, buying, selling, buying back, and having gear repaired. Layout:
 * spec/03-protocol/packets/inventory.md
 *
 * <p>Changes when: what a player may buy, sell or have repaired changes, or its packets do.
 * <p>Works with: {@code Content} (the list and the purchase), {@link DurabilityCosts} and {@link ReputationPrices} (what a
 * repair costs), {@link ItemStore} (a part of a stack that is sold becomes an item of its own).
 */
public final class VendorHandler {
    public static final int BUYBACK_SLOT_START = 74;
    public static final int BUYBACK_SLOT_END = 86;
    public static final int SELL_ERR_CANT_FIND_ITEM = 1;
    public static final int SELL_ERR_CANT_SELL_ITEM = 2;
    public static final int SELL_ERR_CANT_FIND_VENDOR = 3;

    private VendorHandler() {
    }

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_SELL_ITEM, VendorHandler::sellItem)
                .register(Opcodes.CMSG_BUYBACK_ITEM, VendorHandler::buybackItem)
                .register(Opcodes.CMSG_REPAIR_ITEM, VendorHandler::repairItem)
                .register(Opcodes.CMSG_LIST_INVENTORY, VendorHandler::listInventory)
                .register(Opcodes.CMSG_BUY_ITEM, VendorHandler::buyItem)
                .register(Opcodes.CMSG_BUY_ITEM_IN_SLOT, VendorHandler::buyItemInSlot);
    }

    public static void listInventory(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.listInventory(p, world.map(p.mapId, p.instanceId), in, window(s, world));
    }

    /** What goes to the client, and once that opens a vendor's window, the companions sell their junk there. */
    static BiConsumer<Integer, byte[]> window(WorldSession s, World world) {
        return (opcode, payload) -> {
            s.send(opcode, payload);
            if (opcode == Opcodes.SMSG_LIST_INVENTORY) {
                CompanionJunk.sell(world, s.player());
            }
        };
    }

    public static void buyItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.buy(p, world.map(p.mapId, p.instanceId), in, false, world::nextItemGuid, s::send);
    }

    public static void buyItemInSlot(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        world.content.buy(p, world.map(p.mapId, p.instanceId), in, true, world::nextItemGuid, s::send);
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
                InventoryHandler.sendItem(s, UpdateBuilder.valuesItemGuid(holder, slotField, 0));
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
