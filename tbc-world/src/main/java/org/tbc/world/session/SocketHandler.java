package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.RangedGear;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Gems;
import org.tbc.world.world.World;

/**
 * CMSG_SOCKET_GEMS: puts gems in the sockets of an item. CMaNGOS WorldSession::HandleSocketOpcode.
 *
 * <p>Changes when: the rules for putting in gems change. What a gem does is in {@link Gems}.
 * <p>Works with: {@link Gems} (which gem fits where, and the bonus), {@link InventoryHandler} (says why it cannot be
 * done), {@link UpdateBuilder} (shows the item).
 */
public final class SocketHandler {
    static final int EQUIP_ERR_UNIQUE_EQUIPPABLE = 67;
    static final int EQUIP_ERR_UNIQUE_EQUIPPABLE_SOCKETED = 76;
    private static final int FLAG_UNIQUE_EQUIPPABLE = 0x80000;
    private static final int PACKET = 32;

    private SocketHandler() {
    }

    public static void socketGems(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < PACKET) {
            return;
        }
        Item item = p.items.get((int) in.getU64());
        ItemTemplate t = item == null ? null : world.objectMgr.item(item.entry);
        Item[] put = new Item[item == null ? 0 : item.gems.length];
        for (int i = 0; i < put.length; i++) {
            put[i] = p.items.get((int) in.getU64());
            if (put[i] != null && (put[i] == put[(i + 1) % put.length] || put[i] == put[(i + 2) % put.length])) {
                return;
            }
        }
        if (t == null || !fit(world, t, put) || !unique(s, world, p, item, put)) {
            return;
        }
        Gems gems = world.spells.rules.gems;
        for (int i = 0; i < put.length; i++) {
            if (put[i] != null) {
                item.gems[i] = gems.of(world.objectMgr.item(put[i].entry)).enchant();
                p.items.remove((int) put[i].guid);
                RangedGear.publishGone(p, put[i], s::send);
            }
        }
        item.socketBonus = gems.fitSockets(item, t, world.objectMgr::item) ? t.socketBonus : 0;
        p.dirty = true;
        show(s, p, item);
    }

    /** Every gem is one, has a socket, and only a meta gem goes in a meta socket. */
    private static boolean fit(World world, ItemTemplate t, Item[] put) {
        boolean any = false;
        for (int i = 0; i < put.length; i++) {
            if (put[i] == null) {
                continue;
            }
            Gems.Gem gem = world.spells.rules.gems.of(world.objectMgr.item(put[i].entry));
            if (gem == null || t.socketColor[i] == 0
                    || (t.socketColor[i] == Gems.META) != (gem.color() == Gems.META)) {
                return false;
            }
            any = true;
        }
        return any;
    }

    /** Some gems may be worn once. */
    private static boolean unique(WorldSession s, World world, Player p, Item item, Item[] put) {
        for (int i = 0; i < put.length; i++) {
            if (put[i] == null || (world.objectMgr.item(put[i].entry).flags & FLAG_UNIQUE_EQUIPPABLE) == 0) {
                continue;
            }
            for (int j = 0; j < put.length; j++) {
                int other = put[j] != null ? put[j].entry : world.spells.rules.gems.itemOf(item.gems[j]);
                if (i != j && other == put[i].entry) {
                    InventoryHandler.sendEquipErr(s, EQUIP_ERR_UNIQUE_EQUIPPABLE_SOCKETED, item, null);
                    return false;
                }
            }
            if (worn(item) && wornElsewhere(world, p, item, put[i].entry)) {
                InventoryHandler.sendEquipErr(s, EQUIP_ERR_UNIQUE_EQUIPPABLE, item, null);
                return false;
            }
        }
        return true;
    }

    private static boolean wornElsewhere(World world, Player p, Item item, int gem) {
        return p.items.values().stream().filter(i -> i != item && worn(i)).anyMatch(i -> {
            for (int enchant : i.gems) {
                if (world.spells.rules.gems.itemOf(enchant) == gem) {
                    return true;
                }
            }
            return false;
        });
    }

    private static boolean worn(Item item) {
        return item.bag == 0 && item.slot < Player.EQUIPMENT_SLOT_END;
    }

    private static void show(WorldSession s, Player p, Item item) {
        int first = UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1;
        int[] fields = new int[item.gems.length + 1];
        for (int i = 0; i < fields.length; i++) {
            fields[i] = first + (Item.FIRST_SOCKET + i) * Item.ENCHANT_FIELDS;
        }
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItem(item, fields));
        s.send(upd.opcode(), upd.payload());
        if (worn(item)) {
            p.outfit.setVisibleItemSlot(item.slot, item);
            p.gearStale = true;
        }
    }
}
