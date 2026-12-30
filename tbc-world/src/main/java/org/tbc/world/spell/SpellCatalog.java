package org.tbc.world.spell;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything that is known of every spell, by its id: its effects, what sets it off, what ends its aura and where it has
 * to be cast. Starts with the spells that the server knows by itself; the rows of the database take their place.
 *
 * <p>Changes when: everybody needs to know something else of a spell. What one subject needs is kept by the class of
 * that subject, in {@link SpellRules}.
 * <p>Works with: {@link SpellBuiltinSeed} (the first spells), {@link SpellTemplateLoader} (the rows of the database),
 * {@link SpellTemplatePut} (reads one row), {@link SpellEngine} (casts what it finds here).
 */
public final class SpellCatalog {
    final Map<Integer, SpellInfo> spells = new HashMap<>();
    /** Spell.dbc AuraInterruptFlags by spell id (CMaNGOS RemoveAurasWithInterruptFlags). */
    final Map<Integer, Integer> auraInterruptFlags = new HashMap<>();
    /** Spell.dbc RequiresSpellFocus (SpellFocusObject.dbc); 0 = none. */
    final Map<Integer, Integer> requiresSpellFocus = new HashMap<>();
    /** Effects 2 and 3. */
    final Map<Integer, List<SpellInfo>> extraEffects = new HashMap<>();
    final Map<Integer, Integer> procFlags = new HashMap<>();
    final Map<Integer, Integer> triggerSpells = new HashMap<>();
    /** TaxiPath.dbc rows that a spell flies (SPELL_EFFECT_SEND_TAXI). */
    public final Set<Integer> taxiPaths = new HashSet<>();

    SpellCatalog(SpellReagents reagents, ComboPoints combo) {
        SpellBuiltinSeed.catalog(spells, auraInterruptFlags, requiresSpellFocus, reagents, combo, extraEffects);
        HunterTame.seed(this);
    }

    public SpellInfo info(int id) {
        return spells.get(id);
    }

    /** EffectTriggerSpell id for {@code spellId}, or 0 when unset (PROC / PERIODIC_TRIGGER). */
    public int triggerSpellId(int spellId) {
        return triggerSpells.getOrDefault(spellId, 0);
    }

    /** SpellMgr procFlags bitmask for {@code spellId}, or 0 when unset. */
    int procFlags(int spellId) {
        return procFlags.getOrDefault(spellId, 0);
    }

    /** SpellFocusObject.dbc id required to cast, or 0. */
    public int requiresSpellFocus(int spellId) {
        return requiresSpellFocus.getOrDefault(spellId, 0);
    }

    public int auraInterruptFlags(int spellId) {
        return auraInterruptFlags.getOrDefault(spellId, 0);
    }

    /** Effects 2 and 3 from the spell template. Companion casts apply these after the hit. */
    public List<SpellInfo> extraEffectsOf(int spellId) {
        return extraEffects.get(spellId);
    }

    /**
     * One spell_template row. Replaces a hand-seeded id. Effects 2 and 3 apply after effect 1
     * when their effect id is not 0.
     * <p>
     * Food ({@link AuraEngine#SPELL_AURA_MOD_REGEN}): EffectAmplitude 0 → 5000 ms (HandleModRegen).
     * Drink ({@link AuraEngine#SPELL_AURA_MOD_POWER_REGEN} amount 0 + PERIODIC_DUMMY): copy dummy
     * amount onto the primary (spell_scripts {@code Drink} OnApply).
     */
    public void putTemplate(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                            int castMs, int gcdMs, int recoveryMs, int durationMs,
                            int effect2, int aura2, int min2, int max2,
                            int effect3, int aura3, int min3, int max3,
                            int procFlag, int triggerSpell) {
        putTemplate(id, effect, aura, school, mana, minDmg, maxDmg, range, castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3, procFlag, triggerSpell, 0, 0, 0, 0, 0, 0, -1);
    }

    public void putTemplate(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                            int castMs, int gcdMs, int recoveryMs, int durationMs,
                            int effect2, int aura2, int min2, int max2,
                            int effect3, int aura3, int min3, int max3,
                            int procFlag, int triggerSpell, int misc1, int misc2, int misc3) {
        putTemplate(id, effect, aura, school, mana, minDmg, maxDmg, range, castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3, procFlag, triggerSpell,
                misc1, misc2, misc3, 0, 0, 0, -1);
    }

    public void putTemplate(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                            int castMs, int gcdMs, int recoveryMs, int durationMs,
                            int effect2, int aura2, int min2, int max2,
                            int effect3, int aura3, int min3, int max3,
                            int procFlag, int triggerSpell, int misc1, int misc2, int misc3,
                            int amp1, int amp2, int amp3) {
        putTemplate(id, effect, aura, school, mana, minDmg, maxDmg, range, castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3, procFlag, triggerSpell,
                misc1, misc2, misc3, amp1, amp2, amp3, -1);
    }

    public void putTemplate(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                            int castMs, int gcdMs, int recoveryMs, int durationMs,
                            int effect2, int aura2, int min2, int max2,
                            int effect3, int aura3, int min3, int max3,
                            int procFlag, int triggerSpell, int misc1, int misc2, int misc3,
                            int amp1, int amp2, int amp3, int powerType) {
        SpellTemplatePut.apply(this,
                id, effect, aura, school, mana, minDmg, maxDmg, range,
                castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3,
                procFlag, triggerSpell, misc1, misc2, misc3, amp1, amp2, amp3, powerType);
    }

    void putTemplate(SpellTemplateRow row) {
        SpellTemplatePut.apply(this, row);
    }

    /** Prefer SQL powerType when provided (≥0); else keep a prior seed's powerType. */
    int powerTypeForTemplate(int spellId, int powerTypeFromSql) {
        if (powerTypeFromSql >= 0 || powerTypeFromSql == SpellPowerCost.POWER_HEALTH) {
            return powerTypeFromSql;
        }
        SpellInfo prev = spells.get(spellId);
        return prev != null ? prev.powerType() : 0;
    }

    public void putScaling(int spell, float share, int spellLevel) { spells.computeIfPresent(spell, (id, sp) -> sp.withBonusScaling(share, 0f, 0, spellLevel)); }
    public void putCostPercent(int spell, int pct) { spells.computeIfPresent(spell, (id, sp) -> sp.withCostPercent(pct)); }
}
