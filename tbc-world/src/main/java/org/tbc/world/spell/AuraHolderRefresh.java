package org.tbc.world.spell;

import org.tbc.world.entity.ChargeProc;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

/**
 * SpellAuraHolder: one timed entry per spell id. Extra effects from putTemplate
 * (durationMs 0) only attach modifiers. Re-cast of the primary refreshes expire/nextTick.
 * Area auras with DBC permanent (durationMs 0) keep expireAtMs 0 — no 30 s fallback.
 */
final class AuraHolderRefresh {

    private AuraHolderRefresh() {
    }

    static void addOrRefresh(SpellEngine engine, Unit target, Unit caster, SpellInfo sp, long nowMs) {
        boolean permanent = engine.rules.permanent(caster, target, sp);
        int duration = permanent ? 0 : engine.rules.diminishing.lasts(engine, caster, target, sp,
                engine.combo.durationMs(engine, sp, caster), nowMs);
        long expireAt = permanent || nowMs <= 0 ? 0 : nowMs + duration;
        int amp = engine.rules.traits.periodMs(caster, sp);
        // Eat/drink credit time starts now so each world tick pays amount/5s, not one lump.
        long nextTick = engine.eatDrinkRegen(sp) && nowMs > 0 ? nowMs
                : amp > 0 && nowMs > 0 ? nowMs + amp : 0;
        long casterGuid = caster == null ? 0 : caster.guid;
        if (AuraEngine.initialStacks(sp.aura()) > 1) {
            target.chargeProc = new ChargeProc((sp.minDmg() + sp.maxDmg()) / 2);
        }
        SeedSpells.planted(engine, target, sp);
        for (int i = 0; i < target.auras.size(); i++) {
            Unit.Aura a = target.auras.get(i);
            if (a.spellId() != sp.id()) {
                continue;
            }
            // Extra APPLY_AURA rows are SpellInfo without duration/amplitude — do not clobber.
            if (sp.durationMs() > 0 || sp.amplitudeMs() > 0 || permanent || AuraModifiers.leads(engine, sp)) {
                // The slow of a Blizzard does not tick, and leaves the ticks of its damage alone.
                boolean ticks = amp > 0 || nextTick > 0;
                target.auras.set(i, new Unit.Aura(sp.id(), duration, a.stacks(), a.mechanic(), expireAt,
                        amp > 0 ? amp : a.amplitudeMs(), ticks ? nextTick : a.nextTickAtMs(), casterGuid));
                Procs.recharge(engine, target, sp.id());
            }
            sitForStandingCancel(engine, target, sp.id());
            return;
        }
        engine.rules.oneTarget.follow(engine, caster, target, sp.id());
        target.applied.begin(sp.id());
        target.auras.add(new Unit.Aura(sp.id(), duration, AuraEngine.initialStacks(sp.aura()), 0,
                expireAt, amp, nextTick, casterGuid));
        int level = caster == null ? target.level : caster.level;
        AuraSlots.applyVisible(target, sp.id(), level, AuraEngine.initialStacks(sp.aura()), engine.rules.auraTargets);
        engine.rules.consumed.begin(target, sp.id());
        Procs.recharge(engine, target, sp.id());
        ItemProcs.begin(engine, target, sp.id(), nowMs);
        sitForStandingCancel(engine, target, sp.id());
    }

    /**
     * CMaNGOS SpellAuraHolder apply: STANDING_CANCELS (food/drink) sits a standing target.
     * Reports whether this call changed the state.
     */
    private static boolean sitForStandingCancel(SpellEngine engine, Unit target, int spellId) {
        if ((engine.auraInterruptFlags(spellId) & SpellEngine.AURA_INTERRUPT_FLAG_STANDING_CANCELS) == 0) {
            return false;
        }
        if (target.isSitState()) {
            return false;
        }
        target.sit();
        engine.satFromStandingCancel = true;
        return true;
    }
}
