package org.tbc.world.content;

import java.util.Map;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

/** Copy display, quality, weapon proto, and template max durability onto carried items. */
public final class ItemVisuals {

    private ItemVisuals() {
    }

    public static void fill(Map<Integer, ItemTemplate> items, Player p) {
        if (p == null) {
            return;
        }
        for (Item it : p.items.values()) {
            ItemTemplate t = items.get(it.entry);
            if (t == null) {
                continue;
            }
            it.displayId = t.displayId > 0 && t.displayId != it.entry ? t.displayId : 0;
            it.quality = t.quality;
            applyProto(it, t);
        }
    }

    /** Everything an item object takes from its template. */
    static void applyProto(Item it, ItemTemplate t) {
        EquippedItemBonuses.applyWeaponProto(it, t);
        applyDurability(it, t);
        ItemBinding.stored(it, t);
        RandomProperties.apply(it, t);
        // Item::Create copies the charges of all five spells. Without them the client takes the item for used up.
        for (int i = 0; i < it.charges.length; i++) {
            if (it.charges[i] == 0) {
                it.charges[i] = t.spellCharges[i];
            }
        }
    }

    /** CMaNGOS Item::CreateFromItemEntry — proto MaxDurability; clamp current into [0, max]. */
    public static void applyDurability(Item it, ItemTemplate t) {
        it.maxDurability = t.maxDurability;
        if (it.maxDurability <= 0) {
            it.durability = 0;
            return;
        }
        if (it.durability < 0) {
            it.durability = 0;
        } else if (it.durability > it.maxDurability) {
            it.durability = it.maxDurability;
        }
    }
}
