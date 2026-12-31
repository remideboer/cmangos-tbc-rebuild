package org.tbc.world.session;

import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionPartyAddon;
import org.tbc.world.companion.CompanionSpeech;
import org.tbc.world.companion.CompanionUpgrades;
import org.tbc.world.content.ItemStore;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

/**
 * An item goes from the bags of the player to those of a companion: at once when it is dropped on the companion, or as
 * a part of a trade. The companion says so when it cannot take it.
 *
 * <p>Changes when: it changes what a companion takes from its owner, or what it says when it does not.
 * <p>Works with: {@link ItemStore} (room, and the place in the bags), {@link ItemHandover} (out of the bags of the
 * owner), {@link CompanionSpeech} (the refusal), {@link TradeHandler} (reach, and saving both sides together),
 * {@link CompanionUpgrades} (looks whether the item is better gear).
 */
public final class CompanionGift {
    static final String NO_ROOM = "No room in my bags for that.";
    static final String TOO_FAR = "I'm too far away for that.";

    private CompanionGift() {
    }

    /**
     * Dropped on the companion.
     *
     * @param count how many of the stack, 0 for all of it
     */
    public static void drop(WorldSession s, World world, Companion companion, int bag, int slot, int count) {
        Player owner = s.player();
        Item it = owner.itemAt(bag, slot);
        Creature body = companion.worldBody();
        if (it == null || body == null || !inBags(it) || offered(owner, it)) {
            return;
        }
        if (owner.distance2d(body) > TradeHandler.TRADE_DISTANCE) {
            CompanionSpeech.say(owner, companion, TOO_FAR);
            return;
        }
        Player snap = companion.snapshot();
        // Its own count goes down when it melts into the stacks of the companion.
        int given = count > 0 && count < it.count ? count : it.count;
        boolean taken = given < it.count
                ? passPart(s, world, snap, it, count) : pass(world, owner, snap, it);
        if (!taken) {
            CompanionSpeech.say(owner, companion, NO_ROOM);
            return;
        }
        TradeHandler.saveTraders(world, owner, snap);
        CompanionPartyAddon.pushGiven(s, bag, slot, given);
    }

    /** The whole stack. False, and nothing changed, when the companion has no room for all of it. */
    static boolean pass(World world, Player owner, Player snap, Item it) {
        if (!ItemStore.hasRoomForNewItem(snap, world.objectMgr.items, it.entry, it.count)) {
            return false;
        }
        ItemHandover.leave(owner, it);
        ItemStore.storeHanded(snap, world.objectMgr.items, it);
        CompanionUpgrades.got(owner, snap, it);
        return true;
    }

    private static boolean passPart(WorldSession s, World world, Player snap, Item it, int count) {
        if (!ItemStore.hasRoomForNewItem(snap, world.objectMgr.items, it.entry, count)) {
            return false;
        }
        int passed = 0;
        for (StoredItem stored : world.objectMgr.storeNewItem(snap, it.entry, count, world::nextItemGuid,
                it.randomProperty)) {
            passed += stored.added();
            stored.item().soulbound |= it.soulbound;
            CompanionUpgrades.got(s.player(), snap, stored.item());
        }
        s.player().dirty = true;
        InventoryHandler.remove(s, world, it, passed);
        return passed > 0;
    }

    /** In the backpack or a carried bag: not worn, not a bag that is in use, not in the bank. */
    static boolean inBags(Item it) {
        return it.bag == 0
                ? it.slot >= Player.INVENTORY_SLOT_ITEM_START && it.slot < Player.INVENTORY_SLOT_ITEM_END
                : it.bag >= Player.INVENTORY_SLOT_BAG_START && it.bag < Player.INVENTORY_SLOT_BAG_END;
    }

    private static boolean offered(Player owner, Item it) {
        if (owner.trade != null) {
            for (Item other : owner.trade.slots) {
                if (other == it) {
                    return true;
                }
            }
        }
        return false;
    }
}
