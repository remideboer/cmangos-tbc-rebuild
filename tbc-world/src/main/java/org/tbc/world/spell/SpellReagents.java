package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Unit;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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

    private static final Logger log = LoggerFactory.getLogger(SpellReagents.class);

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
    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM spell_template WHERE Reagent1 > 0 OR Reagent2 > 0"
                     + " OR Reagent3 > 0 OR Reagent4 > 0 OR Reagent5 > 0 OR Reagent6 > 0 OR Reagent7 > 0"
                     + " OR Reagent8 > 0")) {
            while (rs.next()) {
                int spellId = rs.getInt("Id");
                bySpell.remove(spellId);
                if (spellId == CreateSecondaries.SPELL_BASIC_CAMPFIRE) {
                    continue;
                }
                for (int i = 1; i <= 8; i++) {
                    put(spellId, rs.getInt("Reagent" + i), (int) rs.getLong("ReagentCount" + i));
                }
            }
        } catch (SQLException e) {
            log.warn("spell_template reagents not loaded: {}", e.getMessage());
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
