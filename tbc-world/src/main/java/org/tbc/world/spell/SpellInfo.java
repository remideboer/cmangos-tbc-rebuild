package org.tbc.world.spell;

/**
 * What the server knows of one effect of one spell: what it does, what it costs and how long it lasts. The first effect
 * also carries what goes for the whole spell. The others are in {@link SpellCatalog#extraEffectsOf}.
 *
 * <p>Changes when: everybody needs another column of {@code spell_template}. A column for one subject is read by the
 * class of that subject.
 */
public record SpellInfo(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float maxRange,
                        int misc, int equippedItemClass, int castTimeMs, int gcdMs, int recoveryMs, int durationMs,
                        int amplitudeMs, int powerType, int miscB, int costPercent,
                        float bonusCoefficient, float attackPowerCoefficient, int maxLevel, int spellLevel) {
    public SpellInfo(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float maxRange,
                     int misc, int equippedItemClass) {
        this(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, equippedItemClass,
                0, 0, 0, 0, 0, 0, 0, 0, 0f, 0f, 0, 0);
    }

    public SpellInfo(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float maxRange, int misc) {
        this(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, 0);
    }

    public SpellInfo(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float maxRange) {
        this(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, 0);
    }

    /** Spell.dbc CastingTimeIndex → SpellCastTimes.dbc base (ms). */
    public SpellInfo withCastTime(int ms) { return copy(ms, gcdMs, recoveryMs, durationMs, amplitudeMs, powerType, miscB); }

    /** Spell.dbc StartRecoveryTime (StartRecoveryCategory 133). */
    public SpellInfo withGcd(int ms) { return copy(castTimeMs, ms, recoveryMs, durationMs, amplitudeMs, powerType, miscB); }

    /** Spell.dbc RecoveryTime (ms). Applied at Spell::cast, not at prepare. */
    public SpellInfo withRecovery(int ms) { return copy(castTimeMs, gcdMs, ms, durationMs, amplitudeMs, powerType, miscB); }

    /** Spell.dbc DurationIndex → SpellDuration.dbc (ms). */
    public SpellInfo withDuration(int ms) { return copy(castTimeMs, gcdMs, recoveryMs, ms, amplitudeMs, powerType, miscB); }

    /** Spell.dbc EffectAmplitude (ms) for periodic auras. */
    public SpellInfo withAmplitude(int ms) { return copy(castTimeMs, gcdMs, recoveryMs, durationMs, ms, powerType, miscB); }

    /** Spell.dbc powerType (0 mana, 1 rage, 3 energy). */
    public SpellInfo withPowerType(int pt) { return copy(castTimeMs, gcdMs, recoveryMs, durationMs, amplitudeMs, pt, miscB); }

    /** Spell.dbc EffectMiscValueB (e.g. stat index for aura 174/182). */
    public SpellInfo withMiscB(int b) { return copy(castTimeMs, gcdMs, recoveryMs, durationMs, amplitudeMs, powerType, b); }

    /** CMaNGOS spell_template effect coefficients and down-ranking levels. */
    public SpellInfo withBonusScaling(float coefficient, float apCoefficient, int maximumLevel, int requiredSpellLevel) {
        return new SpellInfo(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, equippedItemClass,
                castTimeMs, gcdMs, recoveryMs, durationMs, amplitudeMs, powerType, miscB, costPercent,
                coefficient, apCoefficient, maximumLevel, requiredSpellLevel);
    }

    /** Spell.dbc ManaCostPercentage: a part of the base mana or health, on top of {@code mana}. */
    public SpellInfo withCostPercent(int percent) {
        return new SpellInfo(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, equippedItemClass,
                castTimeMs, gcdMs, recoveryMs, durationMs, amplitudeMs, powerType, miscB, percent, bonusCoefficient, attackPowerCoefficient, maxLevel, spellLevel);
    }

    private SpellInfo copy(int cast, int gcd, int recovery, int duration, int amplitude, int power, int otherMisc) {
        return new SpellInfo(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, equippedItemClass,
                cast, gcd, recovery, duration, amplitude, power, otherMisc, costPercent, bonusCoefficient, attackPowerCoefficient, maxLevel, spellLevel);
    }
}
