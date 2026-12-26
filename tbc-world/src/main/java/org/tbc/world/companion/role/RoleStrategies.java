package org.tbc.world.companion.role;

import org.tbc.world.combat.Combat;
import org.tbc.world.companion.CompanionHealPolicy;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.SpellEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Built-in Tank / Healer / DPS strategies. */
public final class RoleStrategies {
    private static final List<AbilityTag> STOPS_A_CAST = List.of(AbilityTag.INTERRUPT, AbilityTag.STUN);

    private RoleStrategies() {}

    public static CompanionRoleStrategy forRole(CompanionRole role) {
        return switch (role == null ? CompanionRole.DPS : role) {
            case TANK -> TANK;
            case HEALER -> HEALER;
            case DPS -> DPS;
        };
    }

    static final CompanionRoleStrategy HEALER = new CompanionRoleStrategy() {
        @Override
        public CompanionRole role() {
            return CompanionRole.HEALER;
        }

        @Override
        public Optional<CompanionAction> decideHeal(CompanionCombatContext ctx) {
            return bestHeal(ctx);
        }

        @Override
        public Optional<CompanionAction> decideDamage(CompanionCombatContext ctx) {
            if (!ctx.profile().dpsWhenIdle()) {
                return Optional.empty();
            }
            return firstDamageByPriority(ctx);
        }
    };

    static final CompanionRoleStrategy DPS = new CompanionRoleStrategy() {
        @Override
        public CompanionRole role() {
            return CompanionRole.DPS;
        }

        @Override
        public Optional<CompanionAction> decideHeal(CompanionCombatContext ctx) {
            // Emergency self only — never top off owner while DPSing.
            return selfCriticalHeal(ctx);
        }

        @Override
        public Optional<CompanionAction> decideDamage(CompanionCombatContext ctx) {
            return firstDamageByPriority(ctx);
        }
    };

    static final CompanionRoleStrategy TANK = new CompanionRoleStrategy() {
        @Override
        public CompanionRole role() {
            return CompanionRole.TANK;
        }

        @Override
        public Optional<CompanionAction> decideHeal(CompanionCombatContext ctx) {
            return selfCriticalHeal(ctx);
        }

        @Override
        public Optional<CompanionAction> decideDamage(CompanionCombatContext ctx) {
            return firstDamageByPriority(ctx);
        }
    };

    static Optional<CompanionAction> selfCriticalHeal(CompanionCombatContext ctx) {
        Creature body = ctx.body();
        if (body == null || body.maxHealth() <= 0) {
            return Optional.empty();
        }
        float crit = ctx.profile().selfCriticalPct() > 0
                ? ctx.profile().selfCriticalPct()
                : CompanionHealPolicy.SELF_CRITICAL_PCT;
        if ((float) body.health() / (float) body.maxHealth() > crit) {
            return Optional.empty();
        }
        Optional<CompanionCombatContext.BarSpell> heal = taggedSpells(ctx, ctx.profile().healPriority()).stream()
                .filter(bs -> !CompanionAbilityTags.isEmergencyHeal(bs.spell()))
                .findFirst();
        if (heal.isEmpty()) {
            return Optional.empty();
        }
        Unit ally = CompanionHealPolicy.decide(heal.get().spell(), body, ctx.owner(), ctx.mana(),
                ctx.inCombat(), ctx.nearbyHostiles(), ctx.groupMembers());
        if (ally == null || ally.guid != body.guid) {
            return Optional.empty();
        }
        return Optional.of(new CompanionAction(CompanionAction.Kind.HEAL, heal.get().spellId(),
                heal.get().spell(), body.guid));
    }

    /**
     * Every role: a long-cooldown heal (Gift of the Naaru) on self → owner → lowest other when that
     * unit is below the profile's {@code emergencyHealPct}. Runs after the role's own heal choice.
     */
    static Optional<CompanionAction> emergencyHeal(CompanionCombatContext ctx) {
        float below = ctx.profile().emergencyHealPct() > 0
                ? ctx.profile().emergencyHealPct()
                : CompanionHealPolicy.EMERGENCY_HEAL_BELOW_PCT;
        for (CompanionCombatContext.BarSpell bs : ctx.enabledSpells()) {
            if (!CompanionAbilityTags.isEmergencyHeal(bs.spell())) {
                continue;
            }
            Unit ally = CompanionHealPolicy.decideEmergency(bs.spell(), ctx.body(), ctx.owner(), ctx.mana(),
                    ctx.groupMembers(), below);
            if (ally != null) {
                return Optional.of(new CompanionAction(CompanionAction.Kind.HEAL, bs.spellId(), bs.spell(),
                        ally.guid));
            }
        }
        return Optional.empty();
    }

    static Optional<CompanionAction> bestHeal(CompanionCombatContext ctx) {
        List<CompanionCombatContext.BarSpell> heals = taggedSpells(ctx, ctx.profile().healPriority());
        if (heals.isEmpty()) {
            return Optional.empty();
        }
        // Prefer heal whose expected size is closest above the chosen ally's missing HP.
        CompanionCombatContext.BarSpell bestSpell = null;
        Unit bestAlly = null;
        int bestWaste = Integer.MAX_VALUE;
        for (CompanionCombatContext.BarSpell bs : heals) {
            Unit ally = CompanionHealPolicy.decide(bs.spell(), ctx.body(), ctx.owner(), ctx.mana(),
                    ctx.inCombat(), ctx.nearbyHostiles(), ctx.groupMembers());
            if (ally == null) {
                continue;
            }
            int expected = CompanionHealPolicy.expectedHeal(bs.spell());
            int missing = ally.maxHealth() - ally.health();
            int waste = Math.max(0, expected - missing);
            // Prefer covering the deficit; among those, least overheal.
            int score = expected < missing ? (missing - expected) + 10_000 : waste;
            if (score < bestWaste) {
                bestWaste = score;
                bestSpell = bs;
                bestAlly = ally;
            }
        }
        if (bestSpell == null || bestAlly == null) {
            return Optional.empty();
        }
        return Optional.of(new CompanionAction(CompanionAction.Kind.HEAL, bestSpell.spellId(),
                bestSpell.spell(), bestAlly.guid));
    }

    static Optional<CompanionAction> firstDamageByPriority(CompanionCombatContext ctx) {
        if (ctx.prey() == null) {
            return Optional.empty();
        }
        int requested = ctx.requestedSpellId();
        if (requested != 0 && ctx.requestedSpellTarget() == ctx.prey().guid) {
            // Honor explicit pet-bar cast (Mana Tap etc.) even when not damage-tagged.
            for (CompanionCombatContext.BarSpell bs : ctx.enabledSpells()) {
                if (bs.spellId() == requested) {
                    return Optional.of(new CompanionAction(CompanionAction.Kind.DAMAGE, bs.spellId(),
                            bs.spell(), ctx.prey().guid));
                }
            }
        }
        Optional<CompanionAction> stop = stopCast(ctx);
        if (stop.isPresent()) {
            return stop;
        }
        Optional<CompanionCombatContext.BarSpell> weak = ctx.role() == CompanionRole.DPS
                ? firstTagged(ctx, List.of(AbilityTag.ON_THE_WEAK)) : Optional.empty();
        if (weak.isPresent()) {
            return weak.map(bs -> new CompanionAction(CompanionAction.Kind.DAMAGE, bs.spellId(), bs.spell(),
                    ctx.prey().guid));
        }
        Optional<CompanionAction> judgement = judgementWhileSealed(ctx);
        if (judgement.isPresent()) {
            return judgement;
        }
        Optional<CompanionCombatContext.BarSpell> pick = firstTagged(ctx, ctx.profile().damagePriority());
        return pick.map(bs -> new CompanionAction(CompanionAction.Kind.DAMAGE, bs.spellId(),
                bs.spell(), ctx.prey().guid));
    }

    /** An enemy that casts is interrupted, silenced or stunned, by whatever is ready and reaches it. */
    static Optional<CompanionAction> stopCast(CompanionCombatContext ctx) {
        SpellEngine spells = ctx.world() == null ? null : ctx.world().spells;
        int casting = ctx.prey().castingSpell();
        if (spells == null || casting == 0 || !spells.rules.interrupts.interruptible(casting)) {
            return Optional.empty();
        }
        double away = ctx.body().distance2d(ctx.prey());
        return taggedSpells(ctx, STOPS_A_CAST).stream()
                .filter(bs -> away <= Math.max(Combat.meleeRange(ctx.body(), ctx.prey()), bs.spell().maxRange())
                        && spells.rules.immunity.endsCast(spells, ctx.body(), ctx.prey(), bs.spell()))
                .findFirst()
                .map(bs -> new CompanionAction(CompanionAction.Kind.DAMAGE, bs.spellId(), bs.spell(),
                        ctx.prey().guid));
    }

    /** A sealed companion spends the seal before other damage spells. */
    static Optional<CompanionAction> judgementWhileSealed(CompanionCombatContext ctx) {
        if (ctx.prey() == null || ctx.owner().companion == null) {
            return Optional.empty();
        }
        Player snap = ctx.owner().companion.snapshot();
        if (!Judgement.hasSeal(snap)) {
            return Optional.empty();
        }
        for (CompanionCombatContext.BarSpell bs : ctx.enabledSpells()) {
            if (Judgement.isJudgement(bs.spellId())) {
                return Optional.of(new CompanionAction(CompanionAction.Kind.DAMAGE, bs.spellId(),
                        bs.spell(), ctx.prey().guid));
            }
        }
        return Optional.empty();
    }

    private static Optional<CompanionCombatContext.BarSpell> firstTagged(
            CompanionCombatContext ctx, List<AbilityTag> priority) {
        List<CompanionCombatContext.BarSpell> all = taggedSpells(ctx, priority);
        return all.isEmpty() ? Optional.empty() : Optional.of(all.get(0));
    }

    private static List<CompanionCombatContext.BarSpell> taggedSpells(
            CompanionCombatContext ctx, List<AbilityTag> priority) {
        List<CompanionCombatContext.BarSpell> out = new ArrayList<>();
        if (priority == null || priority.isEmpty()) {
            return out;
        }
        for (AbilityTag tag : priority) {
            for (CompanionCombatContext.BarSpell bs : ctx.enabledSpells()) {
                if (bs.tags().contains(tag) && !contains(out, bs.spellId())) {
                    out.add(bs);
                }
            }
        }
        return out;
    }

    private static boolean contains(List<CompanionCombatContext.BarSpell> list, int spellId) {
        for (CompanionCombatContext.BarSpell bs : list) {
            if (bs.spellId() == spellId) {
                return true;
            }
        }
        return false;
    }
}
