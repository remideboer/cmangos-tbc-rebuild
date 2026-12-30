package org.tbc.world.companion;

import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.ChatHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * The backpack and bags of a character that has no client of its own: what is in them, using something up, and moving
 * something. The bank and what is worn do not count.
 *
 * <p>Changes when: items of a companion are kept in another way.
 * <p>Works with: {@link CompanionItemUse}, {@link CompanionUpgrades} and {@link CompanionJunk} (take from the bags).
 */
final class CompanionBags {

    private CompanionBags() {
    }

    static List<Item> items(Player snap) {
        List<Item> all = new ArrayList<>();
        add(snap, 0, Player.INVENTORY_SLOT_ITEM_START, Player.INVENTORY_SLOT_ITEM_END, all);
        for (int bag = Player.INVENTORY_SLOT_BAG_START; bag < Player.INVENTORY_SLOT_BAG_END; bag++) {
            Item holder = snap.itemAt(0, bag);
            if (holder != null) {
                add(snap, bag, 0, holder.containerSlots, all);
            }
        }
        return all;
    }

    private static void add(Player snap, int bag, int from, int to, List<Item> all) {
        for (int slot = from; slot < to; slot++) {
            Item it = snap.itemAt(bag, slot);
            if (it != null && it.count > 0) {
                all.add(it);
            }
        }
    }

    static int carried(Player snap, int entry) {
        return items(snap).stream().filter(it -> it.entry == entry).mapToInt(it -> it.count).sum();
    }

    /** Spell::TakeCastItem: one of the stack, or one of the charges of something that has more. */
    static void useUp(Player snap, Item it, ItemTemplate t, int spellIndex) {
        int charges = t == null ? -1 : t.spellCharges[spellIndex];
        if (charges >= 0) {
            return;
        }
        int left = (it.charges[spellIndex] == 0 ? charges : it.charges[spellIndex]) + 1;
        if (t != null && t.stackable == 1 && left < 0) {
            it.charges[spellIndex] = left;
        } else if (it.count > 1) {
            it.count--;
        } else {
            remove(snap, it);
        }
        snap.dirty = true;
    }

    static void remove(Player snap, Item it) {
        it.count = 0;
        snap.items.remove(Guid.low(it.guid));
        if (it.bag == 0) {
            snap.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2, 0);
        }
        snap.dirty = true;
    }

    /** Puts items in each other's places at once; {@code bags} and {@code slots} say where each one goes. */
    static void place(Player snap, List<Item> moved, int[] bags, int[] slots) {
        for (Item it : moved) {
            showSlot(snap, it, 0);
        }
        for (int i = 0; i < bags.length; i++) {
            moved.get(i).bag = bags[i];
            moved.get(i).slot = slots[i];
            showSlot(snap, moved.get(i), moved.get(i).guid);
        }
        snap.dirty = true;
    }

    private static void showSlot(Player snap, Item it, long guid) {
        if (it.bag == 0) {
            snap.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2, guid);
        }
    }

    /** A line in the chat of the player, as for loot. */
    static void tell(Player owner, String text) {
        if (owner.session != null) {
            owner.session.send(Opcodes.SMSG_MESSAGECHAT, ChatHandler.chatPacket(0, 0, 0, 0, text, 0));
        }
    }
}
