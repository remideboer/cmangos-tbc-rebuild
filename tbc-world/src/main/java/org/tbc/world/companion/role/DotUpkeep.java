package org.tbc.world.companion.role;

import org.tbc.world.entity.Unit;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Damage over time only works when it may tick: a companion does not cast it again while its own still runs. */
final class DotUpkeep {
    private DotUpkeep() {}

    /** A running one drops out; one that also hits at once goes last, for when there is nothing better. */
    static CompanionCombatContext withoutRunning(CompanionCombatContext ctx) {
        List<CompanionCombatContext.BarSpell> fresh = new ArrayList<>();
        List<CompanionCombatContext.BarSpell> last = new ArrayList<>();
        for (CompanionCombatContext.BarSpell bs : ctx.enabledSpells()) {
            if (bs.spellId() == ctx.requestedSpellId() || !running(ctx, bs)) {
                fresh.add(bs);
            } else if (bs.tags().contains(AbilityTag.SCHOOL_DAMAGE)
                    || bs.tags().contains(AbilityTag.WEAPON_DAMAGE)) {
                last.add(withoutBurn(bs));
            }
        }
        fresh.addAll(last);
        return ctx.withSpells(fresh);
    }

    private static CompanionCombatContext.BarSpell withoutBurn(CompanionCombatContext.BarSpell bs) {
        EnumSet<AbilityTag> tags = EnumSet.copyOf(bs.tags());
        tags.remove(AbilityTag.PERIODIC_DAMAGE);
        return new CompanionCombatContext.BarSpell(bs.spellId(), bs.spell(), tags);
    }

    private static boolean running(CompanionCombatContext ctx, CompanionCombatContext.BarSpell bs) {
        return ctx.prey() != null && bs.tags().contains(AbilityTag.PERIODIC_DAMAGE)
                && ctx.prey().auras.stream().anyMatch(a -> own(ctx, bs, a));
    }

    private static boolean own(CompanionCombatContext ctx, CompanionCombatContext.BarSpell bs, Unit.Aura aura) {
        return aura.spellId() == bs.spellId() && aura.casterGuid() == ctx.body().guid
                && Math.max(1, aura.stacks()) >= ctx.world().spells.rules.enchants.stackLimit(bs.spellId());
    }
}
