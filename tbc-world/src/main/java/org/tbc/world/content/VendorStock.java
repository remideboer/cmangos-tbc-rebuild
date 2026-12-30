package org.tbc.world.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.tbc.world.entity.Creature;

/**
 * What one vendor sells: its own rows first, then those of its template that it does not have yet (CMaNGOS
 * SendListInventory).
 */
public final class VendorStock {

    private VendorStock() {
    }

    public static List<Integer> items(Map<Integer, List<Integer>> vendorItems,
            Map<Integer, Integer> vendorTemplateId, Map<Integer, List<Integer>> vendorTemplateItems, int entry) {
        List<Integer> direct = vendorItems.getOrDefault(entry, List.of());
        int tmpl = vendorTemplateId.getOrDefault(entry, 0);
        List<Integer> fromTemplate = tmpl == 0
                ? List.of()
                : vendorTemplateItems.getOrDefault(tmpl, List.of());
        if (direct.isEmpty()) {
            return fromTemplate;
        }
        if (fromTemplate.isEmpty()) {
            return direct;
        }
        List<Integer> merged = new ArrayList<>(direct.size() + fromTemplate.size());
        for (int item : direct) {
            if (!merged.contains(item)) {
                merged.add(item);
            }
        }
        for (int item : fromTemplate) {
            if (!merged.contains(item)) {
                merged.add(item);
            }
        }
        return merged;
    }

    public static boolean hasStock(ObjectMgr mgr, Creature c) {
        return c != null && !mgr.itemsForVendor(c.entry).isEmpty();
    }
}
