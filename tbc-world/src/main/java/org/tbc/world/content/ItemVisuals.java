package org.tbc.world.content;

import java.util.Map;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

/** Copy display, quality, weapon proto, and a missing durability from item_template onto carried items. */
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
            ObjectMgr.applyWeaponProto(it, t);
            if (it.durability <= 0) {
                it.durability = t.maxDurability;
            }
        }
    }
}
