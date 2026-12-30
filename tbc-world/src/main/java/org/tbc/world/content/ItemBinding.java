package org.tbc.world.content;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** When an item becomes soulbound (CMaNGOS Player::_StoreItem, Player::VisualizeItem and HandleUseItemOpcode). */
public final class ItemBinding {
    static final int WHEN_PICKED_UP = 1;
    static final int WHEN_EQUIPPED = 2;
    static final int WHEN_USED = 3;
    static final int QUEST_ITEM = 4;

    private ItemBinding() {
    }

    /** An item that someone gets, or that comes back from the database: worn gear may be older than the saved flag. */
    static void stored(Item it, ItemTemplate t) {
        if (t.bonding == WHEN_PICKED_UP || t.bonding == QUEST_ITEM || t.bonding == WHEN_EQUIPPED && isWorn(it)) {
            it.soulbound = true;
        }
    }

    /** Whoever puts it on can no longer sell or trade it. */
    public static boolean bindsWhenWorn(Item it, ItemTemplate t) {
        return !it.soulbound && t.bonding == WHEN_EQUIPPED;
    }

    public static boolean bindsWhenPickedUp(ItemTemplate t) {
        return t.bonding == WHEN_PICKED_UP;
    }

    /** Binds what is worn, equipped bags included. Returns the items that were not bound before. */
    public static List<Item> worn(Player p, Map<Integer, ItemTemplate> items) {
        List<Item> bound = new ArrayList<>();
        for (Item it : p.items.values()) {
            ItemTemplate t = items.get(it.entry);
            if (t != null && !it.soulbound) {
                stored(it, t);
                if (it.soulbound) {
                    bound.add(it);
                }
            }
        }
        return bound;
    }

    /** WorldSession::HandleUseItemOpcode. @return whether the client has to hear of it */
    public static boolean used(Item it, ItemTemplate t) {
        if (it.soulbound || t.bonding != WHEN_USED && t.bonding != WHEN_PICKED_UP && t.bonding != QUEST_ITEM) {
            return false;
        }
        it.soulbound = true;
        return true;
    }

    private static boolean isWorn(Item it) {
        return it.bag == 0 && (it.slot >= 0 && it.slot < Player.INVENTORY_SLOT_BAG_END
                || it.slot >= Player.BANK_SLOT_BAG_START && it.slot < Player.BANK_SLOT_BAG_END);
    }
}
