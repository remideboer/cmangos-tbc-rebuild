package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;

/** Puts the modifiers of one aura effect on a unit, once per application and never twice for a recast. */
final class AuraModifiers {
    private AuraModifiers() {
    }

    /** Place of {@code sp} in its spell. Scripts apply copies with another amount: those match on the aura. */
    static int index(SpellEngine engine, SpellInfo sp) {
        List<SpellInfo> extras = extras(engine, sp.id());
        for (int i = 0; i < extras.size(); i++) {
            if (extras.get(i) == sp) {
                return i + 1;
            }
        }
        SpellInfo primary = engine.info(sp.id());
        if (primary == null || primary.aura() == sp.aura()) {
            return 0;
        }
        for (int i = 0; i < extras.size(); i++) {
            if (extras.get(i).aura() == sp.aura()) {
                return i + 1;
            }
        }
        return 0;
    }

    /** The effect that starts the clock of the holder: the first one that is an aura. */
    static boolean leads(SpellEngine engine, SpellInfo sp) {
        int index = index(engine, sp);
        if (index == 0) {
            return true;
        }
        SpellInfo primary = engine.info(sp.id());
        if (primary != null && isAura(primary)) {
            return false;
        }
        return extras(engine, sp.id()).subList(0, index - 1).stream().noneMatch(AuraModifiers::isAura);
    }

    /**
     * A recast replaces the modifier (CMaNGOS removes the old holder first). With room left in StackAmount it adds an
     * application instead.
     */
    static void apply(SpellEngine engine, Unit caster, Unit target, SpellInfo sp) {
        int index = index(engine, sp);
        int held = target.applied.applications(sp.id(), index);
        if (held > 0 && held >= engine.rules.enchants.stackLimit(sp.id())) {
            engine.auras().unapply(target, target.applied.removeOne(sp.id(), index));
            held--;
        }
        target.applied.add(index, sp);
        if (held > 0) {
            setStacks(target, sp.id(), held + 1);
        }
        engine.auras().apply(caster, target, sp);
    }

    private static void setStacks(Unit target, int spell, int stacks) {
        for (int i = 0; i < target.auras.size(); i++) {
            Unit.Aura a = target.auras.get(i);
            if (a.spellId() == spell && a.stacks() < stacks) {
                target.auras.set(i, new Unit.Aura(spell, a.durationMs(), stacks, a.mechanic(), a.expireAtMs(),
                        a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid()));
                AuraSlots.setApplications(target, spell, stacks);
            }
        }
    }

    private static boolean isAura(SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_APPLY_AURA
                || SpellEngine.APPLY_AREA_AURA_EFFECTS.contains(sp.effect());
    }

    private static List<SpellInfo> extras(SpellEngine engine, int spell) {
        List<SpellInfo> extras = engine.extraEffectsOf(spell);
        return extras == null ? List.of() : extras;
    }
}
