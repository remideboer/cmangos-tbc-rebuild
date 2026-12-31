package org.tbc.world.companion;

import org.tbc.world.Deviation;
import org.tbc.world.companion.CompanionItemUse.Usable;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.instance.Instances;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraStacking;
import org.tbc.world.spell.EatDrink;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * When a companion takes something from its own bags, and what: a healthstone or a potion in need, and elixirs, flasks,
 * scrolls and stat food before a fight as far as they suit its role. docs/features/companion-consumables-and-upgrades.md
 *
 * <p>Changes when: a companion takes something else, or at another moment.
 * <p>Works with: {@link CompanionBehavior} (asks in and out of combat), {@link CompanionItemUse} (uses the item),
 * {@link CompanionWorth} (what a buff is worth), {@link AuraStacking} (never replaces something stronger),
 * {@link CompanionEatDrink} (sits down for the food).
 */
final class CompanionConsumables {
    /** Above the 20 percent at which a companion runs. */
    static final int HEALTH_PERCENT = 35;
    static final int MANA_PERCENT = 20;
    /** An enemy with less than this is as good as dead: the mana comes back while walking on. */
    static final int NEARLY_OVER_PERCENT = 25;
    /** Between two looks in the bags for buffs. */
    static final int LOOK_EVERY_MS = 2_000;
    /** How long the player stands still before the food comes out. */
    static final int SETTLED_MS = 3_000;

    /** ItemPrototype.h: class consumable and its subclasses. */
    private static final int CONSUMABLE = 0;
    private static final int POTION = 1;
    private static final int ELIXIR = 2;
    private static final int FLASK = 3;
    private static final int SCROLL = 4;
    /** Spell.dbc categories: the cooldown of potions, and the one that healthstones share with runes. */
    private static final int POTION_COOLDOWN = 4;
    private static final int STONE_COOLDOWN = 1153;

    /** What it remembers between two ticks. */
    static final class State {
        private long nextLookMs;
        private float x;
        private float y;
        private long standsSinceMs = -1;
    }

    private CompanionConsumables() {
    }

    // In need

    /** @return true when it drank something */
    static boolean inNeed(World world, Player owner, Companion companion) {
        Creature body = companion.worldBody();
        if (!Deviation.COMPANION_CONSUMABLES.on() || !body.alive() || !fights(body) || companion.isCasting()
                || body.channelUntilMs != 0) {
            return false;
        }
        Usable drink = below(body.health(), body.maxHealth(), HEALTH_PERCENT) ? healing(world, companion.snapshot()) : null;
        if (drink == null && usesMana(body) && below(body.power(), body.maxPower(), MANA_PERCENT) && goesOn(world, owner, body)) {
            drink = mana(world, companion.snapshot(), body.maxPower() - body.power());
        }
        if (drink == null) {
            return false;
        }
        CompanionItemUse.use(world, owner, companion, drink);
        if (CompanionBags.carried(companion.snapshot(), drink.item().entry) == 0) {
            CompanionBags.tell(owner, companion.snapshot().name + " drinks the last " + drink.template().name + ".");
        }
        return true;
    }

    /** A healthstone has a cooldown of its own, so that goes first. */
    private static Usable healing(World world, Player snap) {
        List<Usable> all = CompanionItemUse.ready(world, snap, u -> heals(world, u) > 0);
        return best(all.stream().filter(u -> !potion(world, u)).toList(), u -> heals(world, u), 0)
                instanceof Usable stone ? stone : best(all, u -> heals(world, u), 0);
    }

    private static Usable mana(World world, Player snap, int missing) {
        return best(CompanionItemUse.ready(world, snap, u -> potion(world, u) && heals(world, u) == 0
                && restores(world, u) <= missing), u -> restores(world, u), 0);
    }

    private static int heals(World world, Usable u) {
        boolean stone = u.template().spellCategory[u.index()] == STONE_COOLDOWN;
        return potion(world, u) || stone ? amount(world, u, SpellEngine.EFFECT_HEAL) : 0;
    }

    private static int restores(World world, Usable u) {
        return u.spell().misc() != Unit.POWER_MANA && u.spell().effect() == SpellEngine.EFFECT_ENERGIZE ? 0
                : amount(world, u, SpellEngine.EFFECT_ENERGIZE);
    }

    private static int amount(World world, Usable u, int effect) {
        return CompanionItemUse.effects(world, u.spell()).filter(e -> e.effect() == effect)
                .mapToInt(e -> (e.minDmg() + e.maxDmg()) / 2).sum();
    }

    private static boolean potion(World world, Usable u) {
        return u.template().itemClass == CONSUMABLE && (u.template().subClass == POTION
                || world.spells.categories.forItem(u.template(), u.spell().id(), 0).category() == POTION_COOLDOWN);
    }

    private static boolean fights(Creature body) {
        return body.inCombat || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
    }

    private static boolean goesOn(World world, Player owner, Creature body) {
        long guid = body.victim != 0 ? body.victim : owner.victim;
        Creature foe = world.map(owner.mapId, owner.instanceId).creatures.get(guid);
        return foe == null || !below(foe.health(), foe.maxHealth(), NEARLY_OVER_PERCENT);
    }

    // Before a fight

    static void outOfCombat(World world, Player owner, Companion companion) {
        Creature body = companion.worldBody();
        State state = companion.consumables;
        long now = world.nowMs();
        boolean settled = settled(state, owner, now);
        if (!Deviation.COMPANION_CONSUMABLES.on() || now < state.nextLookMs || !body.alive() || !owner.alive()
                || companion.isCasting()) {
            return;
        }
        state.nextLookMs = now + LOOK_EVERY_MS;
        CompanionWorth worth = CompanionWorth.of(world, companion);
        Usable buff = buff(world, owner, companion, worth);
        if (buff != null) {
            CompanionItemUse.use(world, owner, companion, buff);
        } else if (settled && !CompanionEatDrink.resting(world, body)
                && !CompanionEatDrink.swims(world, owner, body) && !world.spells.rules.stacking.fed(body)) {
            Usable food = best(CompanionItemUse.ready(world, companion.snapshot(), u -> EatDrink.is(world.spells, u.spell())),
                    u -> fed(world, worth, u), 0);
            if (food != null) {
                CompanionEatDrink.sitDownWith(world, owner, companion, food);
            }
        }
    }

    /** The next flask, elixir or scroll, or null when it has all that help. */
    private static Usable buff(World world, Player owner, Companion companion, CompanionWorth worth) {
        Creature body = companion.worldBody();
        Predicate<Usable> helps = u -> !body.hasAura(u.spell().id()) && worth.buff(u.spell().id()) > 0;
        Predicate<Usable> lands = u -> world.spells.rules.stacking.improves(world.spells, body, body, u.spell());
        List<Usable> all = CompanionItemUse.ready(world, companion.snapshot(), u -> u.template().itemClass == CONSUMABLE
                && u.template().subClass >= ELIXIR && u.template().subClass <= SCROLL && helps.test(u));
        ToDoubleFunction<Usable> points = u -> worth.buff(u.spell().id());
        boolean raid = Instances.isRaid(owner.mapId);
        List<Usable> flasks = raid ? kind(all, FLASK) : List.of();
        List<Usable> bottles = flasks.isEmpty() ? kind(all, ELIXIR) : flasks;
        Usable first = best(bottles.stream().filter(lands).toList(), points, 0);
        return first != null ? first : best(kind(all, SCROLL).stream().filter(lands).toList(), points, 0);
    }

    private static List<Usable> kind(List<Usable> all, int subClass) {
        return all.stream().filter(u -> u.template().subClass == subClass).toList();
    }

    private static double fed(World world, CompanionWorth worth, Usable food) {
        SpellInfo leaves = EatDrink.wellFed(world.spells, food.spell().id());
        return leaves == null ? 0 : worth.buff(leaves.id());
    }

    private static boolean settled(State state, Player owner, long now) {
        boolean moves = (owner.movement.moveFlags & MovementInfo.MOVEFLAG_MASK_MOVING_OR_TURN) != 0
                || owner.x != state.x || owner.y != state.y;
        if (moves || state.standsSinceMs < 0) {
            state.x = owner.x;
            state.y = owner.y;
            state.standsSinceMs = now;
        }
        return now - state.standsSinceMs >= SETTLED_MS;
    }

    // Shared

    /** The one with the most points above {@code floor}, or null. */
    private static Usable best(List<Usable> all, ToDoubleFunction<Usable> points, double floor) {
        return all.stream().filter(u -> points.applyAsDouble(u) > floor).max(Comparator.comparingDouble(points)).orElse(null);
    }

    static boolean usesMana(Creature body) {
        return body.maxPower() > 0 && (body.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 24 & 0xFF) == Unit.POWER_MANA;
    }

    private static boolean below(int current, int max, int percent) {
        return max > 0 && (long) current * 100 < (long) max * percent;
    }
}
