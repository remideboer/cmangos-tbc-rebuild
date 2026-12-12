package org.tbc.world.spell;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Spell.dbc Reagent / ReagentCount — CheckItems + TakeReagents for crafts. */
final class SpellReagents {

    record Need(int itemId, int count) {}

    private final Map<Integer, List<Need>> bySpell = new HashMap<>();

    void put(int spellId, int itemId, int count) {
        if (spellId <= 0 || itemId <= 0 || count <= 0) {
            return;
        }
        bySpell.computeIfAbsent(spellId, id -> new ArrayList<>()).add(new Need(itemId, count));
    }

    List<Need> of(int spellId) {
        return bySpell.getOrDefault(spellId, List.of());
    }

    /** @return true when cast must abort (missing reagent or no bag room for CREATE_ITEM crafts). */
    boolean refuse(Player p, int spellId, int castCount, BiConsumer<Integer, byte[]> send) {
        int missing = missing(p, spellId);
        if (missing != 0) {
            SpellCastFail.send(send, spellId, SpellEngine.SPELL_FAILED_REAGENTS, castCount, missing);
            return true;
        }
        if (!of(spellId).isEmpty() && p != null && p.firstFreeBagSlot() < 0) {
            SpellCastFail.send(send, spellId, SpellEngine.SPELL_FAILED_ERROR, castCount);
            return true;
        }
        return false;
    }

    /** Missing reagent item id, or 0 when all present. */
    int missing(Player p, int spellId) {
        if (p == null) {
            return 0;
        }
        for (Need n : of(spellId)) {
            if (count(p, n.itemId()) < n.count()) {
                return n.itemId();
            }
        }
        return 0;
    }

    void take(Player p, int spellId) {
        if (p == null) {
            return;
        }
        for (Need n : of(spellId)) {
            int left = n.count();
            for (Item it : new ArrayList<>(p.items.values())) {
                if (left <= 0) {
                    break;
                }
                if (it.entry != n.itemId() || it.bag != 0) {
                    continue;
                }
                int use = Math.min(left, it.count);
                it.count -= use;
                left -= use;
                if (it.count <= 0) {
                    p.items.remove(org.tbc.world.entity.Guid.low(it.guid));
                }
            }
            p.dirty = true;
        }
    }

    static int count(Player p, int itemId) {
        int n = 0;
        for (Item it : p.items.values()) {
            if (it.entry == itemId && it.bag == 0) {
                n += it.count;
            }
        }
        return n;
    }
}
