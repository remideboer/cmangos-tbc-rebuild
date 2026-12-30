package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.Set;

/**
 * Puts one aura effect on a unit: whether it may land next to what is there, and everything that has to happen when it
 * does.
 *
 * <p>Changes when: something else decides whether an aura lands, or has to happen at that moment. How an aura goes off
 * again is in {@link AuraRemoval}.
 * <p>Works with: {@link AuraStacking} and {@link Diminishing} (may stop it), {@link AuraHolderRefresh} (the time and
 * the icon), {@link AuraModifiers} (what it does to the unit), {@link Forms} (ends another form).
 */
public final class AuraLanding {
    static final Set<Integer> APPLY_AREA_AURA_EFFECTS = Set.of(
            SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY, SpellEngine.EFFECT_APPLY_AREA_AURA_FRIEND,
            SpellEngine.EFFECT_APPLY_AREA_AURA_ENEMY, SpellEngine.EFFECT_APPLY_AREA_AURA_PET,
            SpellEngine.EFFECT_APPLY_AREA_AURA_OWNER);

    private AuraLanding() {
    }

    /**
     * EFFECT_APPLY_AURA and APPLY_AREA_AURA_*. One SpellAuraHolder per spell id
     * (CMaNGOS); area auras skip dead targets.
     */
    public static int land(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        if (APPLY_AREA_AURA_EFFECTS.contains(sp.effect()) && !target.alive()
                || e.rules.stacking.stops(e, caster, target, sp)
                || e.rules.diminishing.stops(e, caster, target, sp, nowMs)) {
            return 0;
        }
        if (sp.effect() == SpellEngine.EFFECT_APPLY_AURA && sp.id() == SpellEngine.SEAL_OF_RIGHTEOUSNESS) {
            SpellMeleeProcs.dropSeal(target);
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_MOD_SHAPESHIFT) {
            e.rules.forms.change(e, target, sp, e.effectPackets());
        }
        AuraHolderRefresh.addOrRefresh(e, target, caster, sp, nowMs);
        AuraModifiers.apply(e, caster, target, sp);
        HunterTame.onDummyApply(e, caster, target, sp, nowMs);
        if (Judgement.isSeal(sp.id())) {
            Judgement.refreshSealAuraState(target);
        }
        if (affectsVisibility(sp)) {
            e.wiring().visibilityUpdater().accept(target);
        }
        return 0;
    }

    static boolean affectsVisibility(SpellInfo sp) {
        if (sp == null) {
            return false;
        }
        int a = sp.aura();
        return a == AuraEngine.SPELL_AURA_MOD_STEALTH || a == AuraEngine.SPELL_AURA_MOD_INVISIBILITY;
    }

    /** DurationIndex −1 area auras (Devotion Aura 465): permanent until cancel. */
    static boolean areaAuraPermanent(SpellInfo sp) {
        return sp != null && APPLY_AREA_AURA_EFFECTS.contains(sp.effect())
                && sp.durationMs() <= 0 && sp.amplitudeMs() <= 0;
    }

    /** SpellDuration.dbc when DurationIndex is seeded; otherwise the v1 30 s holder default. */
    static int auraDurationMs(SpellInfo sp) {
        return sp.durationMs() > 0 ? sp.durationMs() : 30_000;
    }
}
