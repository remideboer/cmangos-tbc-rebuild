package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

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
        return refuse(p, spellId, castCount, send, 0, null);
    }

    /**
     * @param productId CREATE_ITEM EffectItemType / misc; 0 → free-slot-only check
     * @param mgr catalog for CanStoreNewItem stack-room (null → free-slot-only)
     */
    boolean refuse(Player p, int spellId, int castCount, BiConsumer<Integer, byte[]> send,
                   int productId, org.tbc.world.content.ObjectMgr mgr) {
        int missing = missing(p, spellId);
        if (missing != 0) {
            SpellCastFail.send(send, spellId, SpellEngine.SPELL_FAILED_REAGENTS, castCount, missing);
            return true;
        }
        if (of(spellId).isEmpty() || p == null) {
            return false;
        }
        boolean noRoom = productId > 0 && mgr != null
                ? !org.tbc.world.content.ItemStore.hasRoomForNewItem(p, mgr.items, productId, 1)
                : p.firstFreeBagSlot() < 0;
        if (noRoom) {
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

    void take(Player p, int spellId, BiConsumer<Integer, byte[]> send) {
        if (p == null) {
            return;
        }
        for (Need n : of(spellId)) {
            destroyCount(p, n.itemId(), n.count(), send);
        }
    }

    /** QuestGiver.destroyItemCount wire — INV clear + DESTROY or stack VALUES. */
    private static void destroyCount(Player p, int itemId, int count, BiConsumer<Integer, byte[]> send) {
        if (itemId <= 0 || count <= 0) {
            return;
        }
        int left = count;
        List<Item> stacks = new ArrayList<>();
        for (Item it : p.items.values()) {
            if (it.entry == itemId && it.bag == 0) {
                stacks.add(it);
            }
        }
        for (Item it : stacks) {
            if (left <= 0) {
                break;
            }
            if (it.count <= left) {
                left -= it.count;
                p.items.remove(Guid.low(it.guid));
                int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2;
                p.setGuid(field, 0);
                p.dirty = true;
                if (send != null) {
                    var inv = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
                    send.accept(inv.opcode(), inv.payload());
                    WowBuffer destroy = new WowBuffer(8);
                    destroy.putU64(UpdateBuilder.itemGuid(it));
                    send.accept(Opcodes.SMSG_DESTROY_OBJECT, destroy.array());
                }
            } else {
                it.count -= left;
                left = 0;
                p.dirty = true;
                if (send != null) {
                    var stack = UpdateBuilder.maybeCompress(
                            UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_STACK_COUNT));
                    send.accept(stack.opcode(), stack.payload());
                }
            }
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
