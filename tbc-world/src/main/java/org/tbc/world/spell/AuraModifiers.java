package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;
import java.util.Set;

/**
 * Puts the modifiers of one aura effect on a unit, once per application and never twice for a recast.
 *
 * <p>Changes when: modifiers have to be counted or worked out in another way. What a modifier does is in
 * {@link AuraEngine}.
 * <p>Works with: {@link AuraEngine} (does it), {@link AppliedAuras} (remembers what is on), {@link SpellMods} and
 * {@link TriggeredSpells} (how much it is worth), {@link AuraSlots} (the number on the icon).
 */
final class AuraModifiers {
    /** Of the ranks of Stealth, where the points per level are not loaded. */
    private static final int STEALTH_PER_LEVEL = 5;
    private static final int EFFECTS = 3;
    private static final Set<Integer> SHARES = Set.of(AuraEngine.SPELL_AURA_SPLIT_DAMAGE_PCT,
            AuraEngine.SPELL_AURA_SPLIT_DAMAGE_FLAT);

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
    static void apply(SpellEngine engine, Unit caster, Unit target, SpellInfo template) {
        int index = index(engine, template);
        SpellInfo sp = template.aura() == AuraEngine.SPELL_AURA_MOD_STEALTH ? stealth(engine, target, template, index)
                : caster == null || ticks(template) ? template : engine.rules.watchers.marked(engine, caster,
                        SpellMods.settled(engine, SpellMods.valued(engine, caster, template, index)), index);
        put(engine, caster, target, sp, index);
    }

    /**
     * After a login: what was saved counts, for each application. Characters saved before that was kept get the value
     * of their own buffs anew, and of those of others the lowest one.
     */
    static void restore(SpellEngine engine, Unit target, SpellInfo template, boolean own) {
        AppliedAuras.Saved saved = target.applied.saved(template.id());
        if (saved != null) {
            int at = index(engine, template);
            if (saved.has(at)) {
                restore(engine, target, template, at, saved);
            }
            return;
        }
        if (!own || template.aura() == AuraEngine.SPELL_AURA_MOD_STEALTH || ticks(template)) {
            apply(engine, null, target, template);
            return;
        }
        int index = index(engine, template);
        put(engine, null, target, SpellMods.valued(engine, target, template, index), index);
    }

    private static void restore(SpellEngine engine, Unit target, SpellInfo template, int index, AppliedAuras.Saved saved) {
        if (ticks(template)) {
            put(engine, null, target, template, index);
            target.applied.tickBonus(template, saved.value(index) - target.applied.amount(template));
            return;
        }
        int applications = engine.rules.enchants.stackLimit(template.id()) > 1 ? saved.stacks() : 1;
        for (int i = 0; i < applications; i++) {
            put(engine, null, target, saved.value(index) == TriggeredSpells.worth(template) ? template
                    : TriggeredSpells.exactly(template, saved.value(index)), index);
        }
    }

    /** An effect whose amount is already known, at its own place: two of one spell can be of the same kind. */
    static void fixed(SpellEngine engine, Unit target, SpellInfo sp, int index) {
        put(engine, null, target, sp, index);
    }

    private static void put(SpellEngine engine, Unit caster, Unit target, SpellInfo sp, int index) {
        if (SpellMods.isModifier(sp) && !engine.rules.mods.prepare(target, sp, index)) {
            return;
        }
        int held = target.applied.applications(sp.id(), index);
        if (held > 0 && held >= engine.rules.enchants.stackLimit(sp.id())) {
            engine.auras().unapply(target, target.applied.removeOne(sp.id(), index));
            held--;
        }
        target.applied.add(index, sp);
        if (caster != null && ticks(sp)) {
            int template = target.applied.amount(sp);
            int rolled = target.applied.given(sp.id()) != 0 ? template : SpellMods.rolled(engine, sp);
            target.applied.tickBonus(sp, rolled - template
                    + SpellBonusScaling.tickBonus(engine, caster, target, sp, index, rolled));
        }
        if (held > 0) {
            setStacks(target, sp.id(), held + 1);
        }
        boolean fighting = target instanceof Player p && p.inCombat;
        engine.auras().apply(caster, target, sp);
        if (SHARES.contains(sp.aura())) {
            target.sharing = (bearer, spell, damage, school) ->
                    engine.rules.scripts.shared(target, bearer, spell, damage, school);
        }
        engine.rules.drains.shield(engine, target, sp);
        engine.rules.endings.changed(engine, target, sp);
        if (sp.aura() == AuraEngine.SPELL_AURA_MOD_SHAPESHIFT) {
            engine.rules.forms.enter(engine, target, caster != null);
        }
        // Feign Death that is not resisted.
        if (fighting && sp.aura() == AuraEngine.SPELL_AURA_FEIGN_DEATH && !((Player) target).inCombat) {
            engine.rules.scripts.leaveFight((Player) target);
        }
        engine.rules.immunity.purge.landed(engine, target, sp);
    }

    /**
     * SpellAuraHolder::ModStackAmount by one less: true when the aura holds on with fewer applications. A stack of
     * ticks has one effect that counts for all of them.
     */
    static boolean peel(SpellEngine engine, Unit target, int spell) {
        Unit.Aura aura = target.auras.stream().filter(a -> a.spellId() == spell).findFirst().orElse(null);
        if (aura == null || aura.stacks() <= 1 || engine.rules.enchants.stackLimit(spell) <= 1) {
            return false;
        }
        engine.rules.sheets.touch(target);
        for (int index = 0; index < EFFECTS; index++) {
            if (target.applied.applications(spell, index) > 1) {
                engine.auras().unapply(target, target.applied.removeOne(spell, index));
            }
        }
        target.auras.replaceAll(a -> a != aura ? a : new Unit.Aura(spell, a.durationMs(), a.stacks() - 1, a.mechanic(),
                a.expireAtMs(), a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid()));
        AuraSlots.setApplications(target, spell, aura.stacks() - 1);
        return true;
    }

    /** An effect that holds on {@code target} is worth another amount from now on. */
    static void become(SpellEngine engine, Unit target, SpellInfo held, int amount) {
        SpellInfo next = TriggeredSpells.exactly(held, amount);
        engine.auras().unapply(target, held);
        target.applied.change(held, next);
        engine.auras().apply(null, target, next);
    }

    /** EffectRealPointsPerLevel is 5 for every rank of Stealth, Prowl and Vanish. */
    private static SpellInfo stealth(SpellEngine engine, Unit target, SpellInfo sp, int index) {
        SpellRules.Row row = engine.rules.of(sp.id());
        int level = row.maxLevel() > 0 ? Math.min(target.level, row.maxLevel()) : target.level;
        int extra = engine.rules.growth.grown(sp.id(), target.level, index,
                STEALTH_PER_LEVEL * Math.max(0, level - Math.max(1, row.spellLevel())));
        return new SpellInfo(sp.id(), sp.effect(), sp.aura(), sp.school(), sp.mana(), sp.minDmg() + extra,
                sp.maxDmg() + extra, sp.maxRange(), sp.misc(), sp.equippedItemClass());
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

    /** Its amount is counted at each tick, from the template. */
    private static boolean ticks(SpellInfo sp) {
        return sp.amplitudeMs() > 0 || sp.aura() == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE
                || sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_LEECH || sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_HEAL;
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
