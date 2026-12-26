package org.tbc.world.companion.role;

import org.tbc.world.companion.CompanionHealPolicy;
import org.tbc.world.companion.role.CompanionCombatContext.BarSpell;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.DummySpells;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;
import java.util.Optional;

/**
 * Which heal a companion uses without an order: a group heal when it helps two friends, otherwise the heal for
 * one friend that fits the wound best. Whoever is next and in danger gets the heal for one.
 */
final class HealChoice {
    private static final int GROUP_MIN_WOUNDED = 2;
    /** A heal that leaves a wound ranks behind every heal that closes it. */
    private static final int TOO_SMALL = 10_000;

    private HealChoice() {
    }

    private record Choice(BarSpell heal, Unit ally) {
        /** A spell without a range starts from the companion, whoever needs it. */
        CompanionAction action(CompanionCombatContext ctx) {
            boolean aroundItself = heal.spell().maxRange() <= 0f && area(ctx, heal);
            return new CompanionAction(CompanionAction.Kind.HEAL, heal.spellId(), heal.spell(),
                    aroundItself ? ctx.body().guid : ally.guid);
        }
    }

    static Optional<CompanionAction> best(CompanionCombatContext ctx, List<BarSpell> heals) {
        List<BarSpell> forGroup = heals.stream().filter(bs -> area(ctx, bs)).toList();
        List<BarSpell> forOne = heals.stream().filter(bs -> !area(ctx, bs)).toList();
        Optional<Choice> one = fitting(ctx, forOne);
        Optional<Choice> group = one.filter(c -> CompanionHealPolicy.inDanger(c.ally())).isPresent() ? Optional.empty()
                : forGroup.stream().flatMap(bs -> on(ctx, bs).map(ally -> new Choice(bs, ally)).stream())
                        .filter(c -> wounded(ctx, c) >= GROUP_MIN_WOUNDED).findFirst();
        return group.or(() -> one).or(() -> fitting(ctx, forGroup)).map(c -> c.action(ctx));
    }

    /** The friend that {@code bs} should heal now. */
    static Optional<Unit> on(CompanionCombatContext ctx, BarSpell bs) {
        // Holy Shock is quick, but dear: outside a fight a slow heal does.
        if (DummySpells.healOf(bs.spellId()) != 0 && !ctx.inCombat()) {
            return Optional.empty();
        }
        return Optional.ofNullable(CompanionHealPolicy.decide(bs.spell(), amount(ctx, bs), reach(ctx, bs), ctx.body(),
                ctx.owner(), ctx.mana(), ctx.inCombat(), ctx.nearbyHostiles(), ctx.groupMembers()));
    }

    /** Covering the wound counts first, then the least waste. */
    private static Optional<Choice> fitting(CompanionCombatContext ctx, List<BarSpell> heals) {
        Choice best = null;
        int bestScore = Integer.MAX_VALUE;
        for (BarSpell bs : heals) {
            Unit ally = on(ctx, bs).orElse(null);
            if (ally == null) {
                continue;
            }
            int over = amount(ctx, bs) - (ally.maxHealth() - ally.health());
            int score = over < 0 ? TOO_SMALL - over : over;
            if (score < bestScore) {
                bestScore = score;
                best = new Choice(bs, ally);
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean area(CompanionCombatContext ctx, BarSpell bs) {
        return ctx.world() != null && ctx.world().spells.rules.area.covers(bs.spellId());
    }

    private static int amount(CompanionCombatContext ctx, BarSpell bs) {
        int healer = DummySpells.healOf(bs.spellId());
        SpellEngine.SpellInfo heal = healer == 0 || ctx.world() == null ? bs.spell() : ctx.world().spells.info(healer);
        return heal == null ? 0 : CompanionHealPolicy.expectedHeal(heal);
    }

    /** Prayer of Healing has no range, but a radius. */
    private static float reach(CompanionCombatContext ctx, BarSpell bs) {
        float range = bs.spell().maxRange();
        return range <= 0f && area(ctx, bs) ? ctx.world().spells.rules.area.radius(bs.spellId()) : range;
    }

    private static long wounded(CompanionCombatContext ctx, Choice c) {
        var spells = ctx.world().spells;
        return spells.rules.area.of(spells, ctx.world().mapOf(ctx.body()), ctx.body(), c.ally(), c.heal().spell(),
                        SpellCastTargets.unit(c.ally().guid)).stream()
                .filter(hit -> !hit.silent()
                        && CompanionHealPolicy.worthHealing(c.heal().spell(), amount(ctx, c.heal()), hit.unit()))
                .count();
    }
}
