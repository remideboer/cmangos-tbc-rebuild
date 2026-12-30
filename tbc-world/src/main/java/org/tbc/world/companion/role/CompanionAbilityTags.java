package org.tbc.world.companion.role;

import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Tells from the effects of a spell what a companion can use it for: damage, heal, taunt, interrupt, buff. There are
 * no spell numbers in it, so that a new spell needs no change.
 *
 * <p>Changes when: a kind of effect gets another meaning for companions, or a new tag is needed.
 * <p>Works with: {@link AbilityTag} (the tags), {@link CompanionActionSelector}, {@code CompanionBuffPolicy} and
 * {@code CompanionBehavior} (ask it), {@link AuraEngine} (numbers of the aura effects).
 */
public final class CompanionAbilityTags {
    /** Recovery at or above this is a burst / emergency spell, never a buff (racials, Innervate, Ice Block). */
    public static final int LONG_COOLDOWN_MS = 60_000;
    /** Timed auras shorter than this are combat effects, not buffs. Duration 0 = permanent (auras, aspects). */
    public static final int MIN_BUFF_DURATION_MS = 60_000;

    /** Damage over time of this length is worth waiting for. */
    private static final int WORTH_KEEPING_MS = 12_000;
    private static final Set<AbilityTag> ON_ENEMY = EnumSet.of(AbilityTag.SCHOOL_DAMAGE, AbilityTag.WEAPON_DAMAGE,
            AbilityTag.PERIODIC_DAMAGE, AbilityTag.TAUNT, AbilityTag.THREAT, AbilityTag.INTERRUPT, AbilityTag.STUN);

    /** What the companion AI may do with a bar spell outside the hostile damage path. */
    public enum SpellClass {
        /** Missing-aura upkeep on self → owner → companions → subgroup ({@code CompanionBuffPolicy}). */
        BUFF,
        /** Direct heal or HoT: only on an injured target ({@code CompanionHealPolicy}). */
        HEAL,
        OTHER
    }

    private CompanionAbilityTags() {}

    public static Set<AbilityTag> tags(SpellEngine.SpellInfo sp) {
        EnumSet<AbilityTag> out = EnumSet.noneOf(AbilityTag.class);
        if (sp == null) {
            return out;
        }
        int effect = sp.effect();
        int aura = sp.aura();
        if (isHealEffect(effect)) {
            out.add(AbilityTag.HEAL);
        }
        if (aura == AuraEngine.SPELL_AURA_PERIODIC_HEAL) {
            out.add(AbilityTag.HOT);
        }
        if (effect == SpellEngine.EFFECT_SCHOOL_DAMAGE) {
            out.add(AbilityTag.SCHOOL_DAMAGE);
        }
        if (effect == SpellEngine.EFFECT_WEAPON_DAMAGE
                || effect == SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL
                || effect == SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG
                || effect == SpellEngine.EFFECT_WEAPON_PERCENT_DAMAGE) {
            out.add(AbilityTag.WEAPON_DAMAGE);
        }
        // Siphon Life and Devouring Plague; Drain Life is a short channel.
        if (aura == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE
                || aura == AuraEngine.SPELL_AURA_PERIODIC_LEECH && sp.durationMs() >= WORTH_KEEPING_MS) {
            out.add(AbilityTag.PERIODIC_DAMAGE);
        }
        if (effect == SpellEngine.EFFECT_ATTACK_ME || aura == AuraEngine.SPELL_AURA_MOD_TAUNT) {
            out.add(AbilityTag.TAUNT);
            out.add(AbilityTag.THREAT);
        }
        if (effect == SpellEngine.EFFECT_THREAT || aura == AuraEngine.SPELL_AURA_MOD_THREAT) {
            out.add(AbilityTag.THREAT);
        }
        if (effect == SpellEngine.EFFECT_INTERRUPT_CAST || aura == AuraEngine.SPELL_AURA_MOD_SILENCE) {
            out.add(AbilityTag.INTERRUPT);
        }
        if (aura == AuraEngine.SPELL_AURA_MOD_STUN) {
            out.add(AbilityTag.STUN);
        }
        if (isBuff(sp)) {
            out.add(AbilityTag.BUFF);
        }
        return out;
    }

    /**
     * What a spell does to an enemy counts for every effect: Frostbolt slows first and hits second. A short burn, as
     * the 8 seconds of Fireball, does not make it damage over time.
     *
     * @param extras effects 2 and 3; may be null
     */
    public static Set<AbilityTag> tags(SpellEngine.SpellInfo sp, List<SpellEngine.SpellInfo> extras) {
        Set<AbilityTag> out = tags(sp);
        for (SpellEngine.SpellInfo extra : extras == null ? List.<SpellEngine.SpellInfo>of() : extras) {
            Set<AbilityTag> more = tags(extra);
            more.retainAll(ON_ENEMY);
            if (sp.durationMs() < WORTH_KEEPING_MS) {
                more.remove(AbilityTag.PERIODIC_DAMAGE);
            }
            out.addAll(more);
        }
        return out;
    }

    /** {@link #classify(SpellEngine.SpellInfo, List, int)} on the primary effect only. */
    public static boolean isBuff(SpellEngine.SpellInfo sp) {
        return classify(sp, List.of(), 0) == SpellClass.BUFF;
    }

    public static boolean isBuff(SpellEngine.SpellInfo sp, List<SpellEngine.SpellInfo> extras,
                                 int categoryRecoveryMs) {
        return classify(sp, extras, categoryRecoveryMs) == SpellClass.BUFF;
    }

    /**
     * Derived rule (see .context/features/companion-spell-classification.md):
     * <ol>
     *   <li>any heal effect or SPELL_AURA_PERIODIC_HEAL on effect 1-3 → HEAL;</li>
     *   <li>a friendly aura effect whose aura is not a debuff, regen/energize, or state aura,
     *       recovery and category recovery below {@link #LONG_COOLDOWN_MS}, and a duration of
     *       0 (permanent) or at least {@link #MIN_BUFF_DURATION_MS} → BUFF;</li>
     *   <li>everything else → OTHER.</li>
     * </ol>
     *
     * @param extras             effects 2 and 3 ({@code SpellEngine.extraEffectsOf}); may be null
     * @param categoryRecoveryMs Spell.dbc CategoryRecoveryTime
     */
    public static SpellClass classify(SpellEngine.SpellInfo sp, List<SpellEngine.SpellInfo> extras,
                                      int categoryRecoveryMs) {
        if (sp == null) {
            return SpellClass.OTHER;
        }
        List<SpellEngine.SpellInfo> rest = extras == null ? List.of() : extras;
        if (heals(sp)) {
            return SpellClass.HEAL;
        }
        for (SpellEngine.SpellInfo e : rest) {
            if (heals(e)) {
                return SpellClass.HEAL;
            }
        }
        if (!FRIENDLY_AURA_EFFECTS.contains(sp.effect()) || NOT_A_BUFF_AURAS.contains(sp.aura())) {
            return SpellClass.OTHER;
        }
        for (SpellEngine.SpellInfo e : rest) {
            if (NOT_A_BUFF_AURAS.contains(e.aura())) {
                return SpellClass.OTHER;
            }
        }
        if (sp.recoveryMs() >= LONG_COOLDOWN_MS || categoryRecoveryMs >= LONG_COOLDOWN_MS) {
            return SpellClass.OTHER;
        }
        int duration = sp.durationMs();
        if (duration > 0 && duration < MIN_BUFF_DURATION_MS) {
            return SpellClass.OTHER;
        }
        return SpellClass.BUFF;
    }

    /** Heal or HoT with a long recovery (Gift of the Naaru): kept for a target below the emergency threshold. */
    public static boolean isEmergencyHeal(SpellEngine.SpellInfo sp) {
        return sp != null && heals(sp) && sp.recoveryMs() >= LONG_COOLDOWN_MS;
    }

    private static boolean heals(SpellEngine.SpellInfo sp) {
        return isHealEffect(sp.effect()) || sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_HEAL;
    }

    private static boolean isHealEffect(int effect) {
        return effect == SpellEngine.EFFECT_HEAL || effect == SpellEngine.EFFECT_HEAL_PCT
                || effect == SpellEngine.EFFECT_HEAL_MAX_HEALTH;
    }

    private static final Set<Integer> FRIENDLY_AURA_EFFECTS = Set.of(
            SpellEngine.EFFECT_APPLY_AURA,
            SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY,
            SpellEngine.EFFECT_APPLY_AREA_AURA_FRIEND,
            SpellEngine.EFFECT_APPLY_AREA_AURA_PET);

    /**
     * Aura types that never make a spell a buff: hostile control/damage, food/drink and
     * resource ticks, and state auras that change what the unit is (stealth, forms, a mount, tracking).
     */
    private static final Set<Integer> NOT_A_BUFF_AURAS = Set.of(
            SpellEngine.SPELL_AURA_PERIODIC_DAMAGE,
            AuraEngine.SPELL_AURA_PERIODIC_DAMAGE_PERCENT,
            AuraEngine.SPELL_AURA_PERIODIC_LEECH,
            AuraEngine.SPELL_AURA_MOD_STUN,
            AuraEngine.SPELL_AURA_MOD_ROOT,
            AuraEngine.SPELL_AURA_MOD_SILENCE,
            AuraEngine.SPELL_AURA_MOD_PACIFY,
            AuraEngine.SPELL_AURA_MOD_PACIFY_SILENCE,
            AuraEngine.SPELL_AURA_MOD_FEAR,
            AuraEngine.SPELL_AURA_MOD_CHARM,
            AuraEngine.SPELL_AURA_MOD_POSSESS,
            AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED,
            AuraEngine.SPELL_AURA_MOD_TAUNT,
            AuraEngine.SPELL_AURA_MOD_THREAT,
            AuraEngine.SPELL_AURA_MOD_REGEN,
            AuraEngine.SPELL_AURA_MOD_POWER_REGEN,
            AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE,
            AuraEngine.SPELL_AURA_OBS_MOD_MANA,
            AuraEngine.SPELL_AURA_MOD_STEALTH,
            AuraEngine.SPELL_AURA_MOD_INVISIBILITY,
            AuraEngine.SPELL_AURA_MOD_SHAPESHIFT,
            AuraEngine.SPELL_AURA_MOUNTED,
            AuraEngine.SPELL_AURA_TRACK_CREATURES,
            AuraEngine.SPELL_AURA_TRACK_RESOURCES,
            AuraEngine.SPELL_AURA_TRACK_STEALTHED,
            AuraEngine.SPELL_AURA_FEIGN_DEATH,
            AuraEngine.SPELL_AURA_GHOST);

    public static boolean has(SpellEngine.SpellInfo sp, AbilityTag tag) {
        return tags(sp).contains(tag);
    }
}
