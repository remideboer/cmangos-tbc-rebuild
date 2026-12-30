package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.gamedata.SpellTemplates;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The materials that a spell uses up: whether the player has them, and taking them (Spell.dbc Reagent; CMaNGOS
 * Spell::CheckItems, TakeReagents).
 *
 * <p>Changes when: materials are checked or taken in another way.
 * <p>Works with: {@link SpellEngine} (asks and takes), {@link SpellCreateItem} (whether the result fits in the bags),
 * {@code ItemHandover} and {@link PetCare} (take items out of the bags with it), {@link SpellCastFail} (says what is
 * missing).
 */
public final class SpellReagents {

    record Need(int itemId, int count) {}

    private final Map<Integer, List<Need>> bySpell = new HashMap<>();

    public void put(int spellId, int itemId, int count) {
        if (spellId <= 0 || itemId <= 0 || count <= 0) {
            return;
        }
        bySpell.computeIfAbsent(spellId, id -> new ArrayList<>()).add(new Need(itemId, count));
    }

    /**
     * spell_template Reagent1-8. Own query, so an export without these columns still loads every spell.
     * Basic Campfire is free on this server, as content/spells/basic-campfire.yaml shows it in the client.
     */
    void load(SpellTemplates spells) {
        for (SpellTemplate s : spells) {
            if (s.cost().reagents().isEmpty()) {
                continue;
            }
            bySpell.remove(s.id());
            if (s.id() != CreateSecondaries.SPELL_BASIC_CAMPFIRE) {
                s.cost().reagents().forEach(r -> put(s.id(), r.item(), r.count()));
            }
        }
    }

    List<Need> of(int spellId) {
        return bySpell.getOrDefault(spellId, List.of());
    }

    /** Spell::CheckItems: true when the cast must stop, for a missing reagent or because what it makes has no room. */
    boolean refuse(Player p, SpellInfo sp, Unit target, int castCount, BiConsumer<Integer, byte[]> send,
                   ObjectMgr mgr) {
        int missing = missing(p, sp.id());
        if (missing != 0) {
            SpellCastFail.send(send, sp.id(), SpellEngine.SPELL_FAILED_REAGENTS, castCount, missing);
            return true;
        }
        int refusal = sp.effect() == SpellEngine.EFFECT_CREATE_ITEM && target instanceof Player maker
                ? SpellCreateItem.refusal(maker, sp.misc(), SpellCreateItem.amount(sp), mgr) : 0;
        if (refusal == 0) {
            return false;
        }
        SpellCreateItem.refused(send, refusal);
        SpellCastFail.send(send, sp.id(), HunterTame.SPELL_FAILED_DONT_REPORT, castCount);
        return true;
    }

    /** Missing reagent item id, or 0 when all present. */
    public int missing(Player p, int spellId) {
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

    public void take(Player p, int spellId, BiConsumer<Integer, byte[]> send) {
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
            if (it.entry == itemId && carried(it)) {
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
                p.dirty = true;
                clearSlot(p, it, send);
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

    /** One of this very stack, whatever other stacks there are. */
    public static void takeOne(Player p, Item it, BiConsumer<Integer, byte[]> send) {
        p.dirty = true;
        it.count--;
        if (it.count <= 0) {
            p.items.remove(Guid.low(it.guid));
            clearSlot(p, it, send);
        } else if (send != null) {
            var stack = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_STACK_COUNT));
            send.accept(stack.opcode(), stack.payload());
        }
    }

    public static void clearSlot(Player p, Item it, BiConsumer<Integer, byte[]> send) {
        Item holder = it.bag == 0 ? null : p.itemAt(0, it.bag);
        int field = it.bag == 0 ? UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2
                : UpdateFields.CONTAINER_FIELD_SLOT_1 + it.slot * 2;
        if (it.bag == 0) {
            p.setGuid(field, 0);
        }
        if (send == null) {
            return;
        }
        if (it.bag == 0) {
            var inv = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            send.accept(inv.opcode(), inv.payload());
        } else if (holder != null) {
            var bag = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItemGuid(holder, field, 0L));
            send.accept(bag.opcode(), bag.payload());
        }
        WowBuffer destroy = new WowBuffer(8);
        destroy.putU64(UpdateBuilder.itemGuid(it));
        send.accept(Opcodes.SMSG_DESTROY_OBJECT, destroy.array());
    }

    /** Player::HasItemCount without the bank: backpack and the four carried bags. */
    private static boolean carried(Item it) {
        return it.bag == 0 ? it.slot < Player.BANK_SLOT_ITEM_START
                : it.bag < Player.BANK_SLOT_BAG_START;
    }

    static int count(Player p, int itemId) {
        int n = 0;
        for (Item it : p.items.values()) {
            if (it.entry == itemId && carried(it)) {
                n += it.count;
            }
        }
        return n;
    }
}
