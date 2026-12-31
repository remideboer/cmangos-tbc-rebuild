package org.tbc.world.companion;

import org.tbc.world.Deviation;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.Liquid;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.EatDrink;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.LinkedHashMap;
import java.util.function.BiConsumer;

/**
 * Out of combat, a companion sits and uses food or drink from its own bags.
 * Health under 40% starts food. Mana under 25% starts a drink when the body has a mana pool.
 * Where it swims it does neither, as for a player: Spell.dbc lets water end food and drink.
 *
 * <p>Changes when: a companion has to eat or drink in another situation.
 * <p>Works with: {@link CompanionBehavior} (asks it out of combat), {@link CompanionRiding} (stands up for a fight),
 * {@link ItemTemplate} (what food and drink restore), {@link SpellEngine} (ends what standing up ends),
 * {@link Liquid} (whether it can stand in the water).
 */
public final class CompanionEatDrink {
    static final int HEALTH_PERCENT = 40;
    static final int MANA_PERCENT = 25;
    /** This close to a player who swims, what is no higher is in the same water. */
    private static final float SAME_WATER_YARDS = 20f;

    private CompanionEatDrink() {
    }

    /** Start a meal, or stay seated while one is already running. */
    public static void outOfCombat(World world, Player owner, Companion companion, Creature body) {
        Player snap = companion.snapshot();
        if (world == null || owner == null || snap == null || body == null || !body.alive()) {
            return;
        }
        if (companion.isCasting()) {
            return;
        }
        if (swims(world, owner, body)) {
            getUp(world, owner, body);
            return;
        }
        if (Deviation.COMPANION_CONSUMABLES.on() && full(world, body)) {
            getUp(world, owner, body);
        }
        if (!resting(world, body) && body.posture.isSitState()) {
            body.posture.stand();
            broadcastStance(world, owner, body);
        }
        if (below(body.health(), body.maxHealth(), HEALTH_PERCENT) && !hasKind(world, body, true)) {
            start(world, owner, snap, body, true);
        }
        if (canDrink(snap, body) && below(body.power(), body.maxPower(), MANA_PERCENT) && !hasKind(world, body, false)) {
            start(world, owner, snap, body, false);
        }
        if (resting(world, body)) {
            body.motion.moveIdle();
        }
    }

    /** Food for its buff: it gets up again as soon as that has landed and it is whole. */
    static void sitDownWith(World world, Player owner, Companion companion, CompanionItemUse.Usable food) {
        Creature body = companion.worldBody();
        CompanionItemUse.use(world, owner, companion, food);
        body.motion.moveIdle();
        broadcastStance(world, owner, body);
    }

    /** Eating on gives nothing more. */
    private static boolean full(World world, Creature body) {
        return body.health() >= body.maxHealth() && !hasKind(world, body, false) && world.spells.rules.stacking.fed(body)
                && body.auras.stream().anyMatch(a -> EatDrink.wellFed(world.spells, a.spellId()) != null);
    }

    /**
     * In water too deep to stand in, on the bottom as well. The maps do not know the water inside buildings and caves;
     * there the client of the player tells.
     */
    static boolean swims(World world, Player owner, Creature body) {
        Liquid liquid = world.terrain.liquid(body.mapId, body.x, body.y);
        if (liquid != null && liquid.reaches(body.z)) {
            return liquid.swimmable(body.z);
        }
        return (owner.movement.moveFlags & MovementInfo.MOVEFLAG_SWIMMING) != 0 && body.z <= owner.z
                && Math.hypot(body.x - owner.x, body.y - owner.y) <= SAME_WATER_YARDS;
    }

    /** Combat ends the meal so the pet can fight. */
    public static void breakForCombat(World world, Player owner, Creature body) {
        if (world != null && owner != null && body != null) {
            getUp(world, owner, body);
        }
    }

    private static void getUp(World world, Player owner, Creature body) {
        if (!resting(world, body) && !body.posture.isSitState()) {
            return;
        }
        AuraRemoval.removeWithInterruptFlags(world.spells, body, SpellEngine.AURA_INTERRUPT_FLAG_STANDING_CANCELS,
                emit(world, owner, body));
        if (body.posture.isSitState()) {
            body.posture.stand();
            broadcastStance(world, owner, body);
        }
    }

    /** True while a food or drink aura is on the pet body. */
    public static boolean resting(World world, Creature body) {
        return hasKind(world, body, true) || hasKind(world, body, false);
    }

    private static void start(World world, Player owner, Player snap, Creature body, boolean food) {
        Item it = best(world, snap, food, food && Deviation.COMPANION_CONSUMABLES.on());
        if (it == null) {
            it = best(world, snap, food, false);
        }
        if (it == null) {
            return;
        }
        ItemTemplate proto = world.objectMgr.item(it.entry);
        SpellInfo sp = mealSpell(world, proto, food, snap.level);
        long now = world.nowMs();
        // Same item-use cooldown gate and registration as ItemUseHandler.useItem for players.
        if (sp == null || !snap.cooldowns.isSpellReady(sp.id(), world.spells.categories.categoryForItem(proto, sp.id()),
                now)) {
            return;
        }
        world.spells.apply(body, body, sp, now);
        snap.cooldowns.add(world.spells.categories.forItem(proto, sp.id(), sp.recoveryMs()), now);
        consumeOne(snap, it);
        broadcastStance(world, owner, body);
    }

    /** {@code plain}: leaves food that gives Well Fed for when it is needed. */
    private static Item best(World world, Player snap, boolean food, boolean plain) {
        Choice choice = new Choice(plain);
        consider(world, snap, 0, Player.INVENTORY_SLOT_ITEM_START, Player.INVENTORY_SLOT_ITEM_END, food, choice);
        for (int bagSlot = Player.INVENTORY_SLOT_BAG_START; bagSlot < Player.INVENTORY_SLOT_BAG_END; bagSlot++) {
            Item holder = snap.itemAt(0, bagSlot);
            if (holder == null || holder.containerSlots <= 0) {
                continue;
            }
            consider(world, snap, bagSlot, 0, holder.containerSlots, food, choice);
        }
        return choice.item;
    }

    private static void consider(World world, Player snap, int bag, int from, int to, boolean food, Choice choice) {
        for (int slot = from; slot < to; slot++) {
            Item it = snap.itemAt(bag, slot);
            if (it == null || it.count <= 0) {
                continue;
            }
            SpellInfo sp = mealSpell(world, world.objectMgr.item(it.entry), food, snap.level);
            if (sp == null || choice.plain && EatDrink.wellFed(world.spells, sp.id()) != null) {
                continue;
            }
            int amount = (sp.minDmg() + sp.maxDmg()) / 2;
            if (amount > choice.amount) {
                choice.item = it;
                choice.amount = amount;
            }
        }
    }

    /** Expendable ON_USE eat/drink the companion is high enough to use. */
    private static SpellInfo mealSpell(World world, ItemTemplate tpl, boolean food, int level) {
        if (tpl == null || level < tpl.requiredLevel) {
            return null;
        }
        SpellInfo best = null;
        int bestAmount = -1;
        for (int i = 0; i < tpl.spellId.length; i++) {
            if (tpl.spellId[i] == 0 || tpl.spellTrigger[i] != 0 || tpl.spellCharges[i] >= 0) {
                continue;
            }
            SpellInfo sp = world.spells.catalog.info(tpl.spellId[i]);
            if (sp == null || !EatDrink.is(world.spells, sp) || food != isFood(sp)) {
                continue;
            }
            int amount = (sp.minDmg() + sp.maxDmg()) / 2;
            if (amount > bestAmount) {
                best = sp;
                bestAmount = amount;
            }
        }
        return best;
    }

    private static boolean isFood(SpellInfo sp) {
        return sp.aura() == AuraEngine.SPELL_AURA_MOD_REGEN;
    }

    private static boolean canDrink(Player snap, Creature body) {
        if (snap.clazz == Player.CLASS_WARRIOR || body.maxPower() <= 0) {
            return false;
        }
        int power = (body.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 24) & 0xFF;
        return power == Unit.POWER_MANA;
    }

    private static boolean hasKind(World world, Creature body, boolean food) {
        if (world == null || body == null) {
            return false;
        }
        for (Unit.Aura aura : body.auras) {
            SpellInfo sp = world.spells.catalog.info(aura.spellId());
            if (sp != null && EatDrink.is(world.spells, sp) && food == isFood(sp)) {
                return true;
            }
        }
        return false;
    }

    private static boolean below(int current, int max, int percent) {
        return max > 0 && (long) current * 100L < (long) max * percent;
    }

    private static void consumeOne(Player snap, Item it) {
        if (it.count > 1) {
            it.count--;
        } else {
            it.count = 0;
            snap.items.remove(Guid.low(it.guid));
            if (it.bag == 0) {
                snap.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2, 0);
            }
        }
        snap.dirty = true;
    }

    private static void broadcastStance(World world, Player owner, Creature body) {
        int[] aura = AuraSlots.paperDollAuraFields(body);
        int[] fields = new int[aura.length + 1];
        fields[0] = UpdateFields.UNIT_FIELD_BYTES_1;
        System.arraycopy(aura, 0, fields, 1, aura.length);
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, fields));
        emit(world, owner, body).accept(vis.opcode(), vis.payload());
    }

    private static BiConsumer<Integer, byte[]> emit(World world, Player owner, Creature body) {
        return (opcode, payload) -> {
            LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
            if (owner.session != null) {
                viewers.put(owner.guid, owner);
            }
            GameMap map = world.map(owner.mapId, owner.instanceId);
            for (Player pl : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
                if (pl.session != null) {
                    viewers.putIfAbsent(pl.guid, pl);
                }
            }
            for (Player pl : viewers.values()) {
                pl.session.send(opcode, payload);
            }
        };
    }

    private static final class Choice {
        private Item item;
        private int amount = -1;
        private final boolean plain;

        private Choice(boolean plain) {
            this.plain = plain;
        }
    }
}
