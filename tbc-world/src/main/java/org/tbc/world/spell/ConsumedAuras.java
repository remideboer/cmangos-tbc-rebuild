package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Immolate, Rejuvenation or Regrowth, and Deadly Poison: each gives its target a state
 * (SpellAuraHolder::_AddSpellAuraHolder) without which the client greys Conflagrate, Swiftmend and Envenom, and those
 * spells use the aura up.
 *
 * <p>Changes when: another spell uses up an aura, or gets something else for it.
 * <p>Works with: {@link SpellRules} (asks it at the cast), {@link AuraSlots} (tells it that an aura ended),
 * {@link SpellDispel} (takes stacks off), {@link SpellMods} (adds what the aura was worth).
 */
public final class ConsumedAuras {
    /** SpellAuraDefines.h AuraState. */
    public static final int AURA_STATE_CONFLAGRATE = 14;
    public static final int AURA_STATE_SWIFTMEND = 15;
    public static final int AURA_STATE_DEADLY_POISON = 16;

    private static final int WARLOCK = 5;
    private static final int DRUID = 7;
    private static final int ROGUE = 8;
    private static final long IMMOLATE = 0x4L;
    private static final long REJUVENATION_OR_REGROWTH = 0x50L;
    private static final long DEADLY_POISON = 0x10000L;
    private static final Set<Integer> INCINERATE = Set.of(29722, 32231);
    private static final float INCINERATE_ON_IMMOLATE = 1.25f;

    private final SpellRules rules;

    ConsumedAuras(SpellRules rules) {
        this.rules = rules;
    }

    static boolean tracks(int state) {
        return state >= AURA_STATE_CONFLAGRATE && state <= AURA_STATE_DEADLY_POISON;
    }

    private int stateOf(int spell) {
        SpellRules.Row row = rules.of(spell);
        long flags = row.familyFlags();
        return switch (row.family()) {
            case WARLOCK -> (flags & IMMOLATE) != 0 ? AURA_STATE_CONFLAGRATE : 0;
            case DRUID -> (flags & REJUVENATION_OR_REGROWTH) != 0 ? AURA_STATE_SWIFTMEND : 0;
            case ROGUE -> (flags & DEADLY_POISON) != 0 ? AURA_STATE_DEADLY_POISON : 0;
            default -> 0;
        };
    }

    /** {@code spell} got an icon on {@code target}. */
    void begin(Unit target, int spell) {
        int state = stateOf(spell);
        if (state != 0) {
            target.statesByAura.put(spell, state);
            show(target);
        }
    }

    /** The icon of {@code spell} is gone. */
    static void ended(Unit target, int spell) {
        if (target.statesByAura.remove(spell) != null) {
            show(target);
        }
    }

    private static void show(Unit target) {
        int bits = target.getInt(UpdateFields.UNIT_FIELD_AURASTATE);
        for (int state = AURA_STATE_CONFLAGRATE; state <= AURA_STATE_DEADLY_POISON; state++) {
            int bit = 1 << state - 1;
            bits = target.statesByAura.containsValue(state) ? bits | bit : bits & ~bit;
        }
        target.setInt(UpdateFields.UNIT_FIELD_AURASTATE, bits);
    }

    /** Unit::HasAuraStateForCaster: Conflagrate only works on an Immolate of the warlock itself. */
    boolean missing(Unit caster, Unit target, int state) {
        return state == AURA_STATE_CONFLAGRATE ? own(caster, target, state).isEmpty() : !target.hasAuraState(state);
    }

    private Optional<Unit.Aura> own(Unit caster, Unit target, int state) {
        return target.auras.stream().filter(a -> stateOf(a.spellId()) == state && a.casterGuid() == caster.guid)
                .findFirst();
    }

    /** {@code sp} as it acts on {@code target}, with its amount for this caster. Conflagrate and Swiftmend end the aura. */
    SpellInfo spent(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        SpellInfo own = SpellMods.direct(e, caster, sp);
        if (caster == null) {
            return own;
        }
        if (sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE) {
            if (INCINERATE.contains(sp.id()) && target.hasAuraState(AURA_STATE_CONFLAGRATE)) {
                int more = (int) (TriggeredSpells.worth(own) * INCINERATE_ON_IMMOLATE);
                return SpellMods.withAmount(own, more, more);
            }
            if (rules.of(sp.id()).targetAuraState() == AURA_STATE_CONFLAGRATE) {
                own(caster, target, AURA_STATE_CONFLAGRATE).ifPresent(a -> OneTarget.drop(e, target, a.spellId()));
            }
        }
        return sp.effect() == SpellEngine.EFFECT_HEAL && rules.of(sp.id()).targetAuraState() == AURA_STATE_SWIFTMEND
                ? swiftmend(e, target, own) : own;
    }

    /** All ticks of the Rejuvenation or Regrowth that ends first, at once. */
    private SpellInfo swiftmend(SpellEngine e, Unit target, SpellInfo sp) {
        Unit.Aura eaten = target.auras.stream().filter(a -> stateOf(a.spellId()) == AURA_STATE_SWIFTMEND)
                .min(Comparator.comparingLong(Unit.Aura::expireAtMs)).orElse(null);
        List<SpellInfo> effects = eaten == null ? null : target.applied.of(eaten.spellId());
        SpellInfo tick = effects == null ? null : effects.stream()
                .filter(x -> x.aura() == AuraEngine.SPELL_AURA_PERIODIC_HEAL).findFirst().orElse(null);
        if (tick == null) {
            return sp;
        }
        int ticks = e.info(eaten.spellId()).durationMs() / Math.max(1, eaten.amplitudeMs());
        int heal = target.applied.tick(tick) * ticks;
        OneTarget.drop(e, target, eaten.spellId());
        return SpellMods.withAmount(sp, heal, heal);
    }

    /** Envenom takes up to {@code most} doses of the Deadly Poison of {@code caster}, and returns how many. */
    int doses(SpellEngine e, Unit caster, Unit target, int most) {
        Unit.Aura poison = own(caster, target, AURA_STATE_DEADLY_POISON).orElse(null);
        int doses = poison == null ? 0 : Math.min(most, Math.max(1, poison.stacks()));
        for (int i = 0; i < doses; i++) {
            SpellDispel.take(e, target, poison.spellId());
        }
        return doses;
    }
}
