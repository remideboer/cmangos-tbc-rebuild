package org.tbc.world.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.tbc.world.spell.SpellEngine.DRINK_AMPLITUDE_MS;
import static org.tbc.world.spell.SpellEngine.FOOD_AMPLITUDE_MS;
import static org.tbc.world.spell.SpellEngine.SpellInfo;

/**
 * Turns one row of {@code spell_template} into what {@link SpellEngine} knows of a spell: its effects, its auras and
 * their ticks.
 *
 * <p>Changes when: a kind of effect or aura has to be read from its row in another way.
 * <p>Works with: {@link SpellEngine} (applies a row with it), {@link SpellTemplateRow} (the row), {@link AuraEngine}
 * (kinds of auras).
 */
final class SpellTemplatePut {
    /** Detects 550, while the relay of its quest hides at 1000: nobody would ever find one. */
    private static final int SEE_ETHEREUM_RELAY = 39597;
    private static final int ETHEREUM_RELAY_HIDES = 1000;

    private SpellTemplatePut() {}

    static void apply(Map<Integer, SpellInfo> spells,
                      Map<Integer, List<SpellInfo>> extraEffects,
                      Map<Integer, Integer> procFlags,
                      Map<Integer, Integer> triggerSpells,
                      SpellEngine engine,
                      int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                      int castMs, int gcdMs, int recoveryMs, int durationMs,
                      int effect2, int aura2, int min2, int max2,
                      int effect3, int aura3, int min3, int max3,
                      int procFlag, int triggerSpell, int misc1, int misc2, int misc3,
                      int amp1, int amp2, int amp3, int powerType) {
        apply(spells, extraEffects, procFlags, triggerSpells, engine,
                id, effect, aura, school, mana, minDmg, maxDmg, range,
                castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3,
                procFlag, triggerSpell, misc1, misc2, misc3, amp1, amp2, amp3, powerType,
                0f, 0f, 0f, 0f, 0f, 0f, 0, 0, 0);
    }

    static void apply(Map<Integer, SpellInfo> spells,
                      Map<Integer, List<SpellInfo>> extraEffects,
                      Map<Integer, Integer> procFlags,
                      Map<Integer, Integer> triggerSpells,
                      SpellEngine engine, SpellTemplateRow row) {
        apply(spells, extraEffects, procFlags, triggerSpells, engine,
                row.id(), row.effect(), row.aura(), row.school(), row.mana(),
                row.minDmg(), row.maxDmg(), row.range(),
                row.castMs(), row.gcdMs(), row.recoveryMs(), row.durationMs(),
                row.effect2(), row.aura2(), row.min2(), row.max2(),
                row.effect3(), row.aura3(), row.min3(), row.max3(),
                row.procFlag(), row.triggerSpell(), row.misc1(), row.misc2(), row.misc3(),
                row.amp1(), row.amp2(), row.amp3(), row.powerType(),
                row.coefficient1(), row.coefficient2(), row.coefficient3(),
                row.apCoefficient1(), row.apCoefficient2(), row.apCoefficient3(),
                row.maxLevel(), row.spellLevel(), row.equippedItemClass());
    }

    static void apply(Map<Integer, SpellInfo> spells,
                      Map<Integer, List<SpellInfo>> extraEffects,
                      Map<Integer, Integer> procFlags,
                      Map<Integer, Integer> triggerSpells,
                      SpellEngine engine,
                      int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                      int castMs, int gcdMs, int recoveryMs, int durationMs,
                      int effect2, int aura2, int min2, int max2,
                      int effect3, int aura3, int min3, int max3,
                      int procFlag, int triggerSpell, int misc1, int misc2, int misc3,
                      int amp1, int amp2, int amp3, int powerType,
                      float coefficient1, float coefficient2, float coefficient3,
                      float apCoefficient1, float apCoefficient2, float apCoefficient3,
                      int maxLevel, int spellLevel, int itemClass) {
        // Arcane Shot from rank 6: tbc-db gives the attack power to the dispel in slot 1, the damage is in slot 2.
        boolean dispelsFirst = effect == SpellEngine.EFFECT_DISPEL && effect2 == SpellEngine.EFFECT_SCHOOL_DAMAGE;
        float apSecond = dispelsFirst ? Math.max(apCoefficient1, apCoefficient2) : apCoefficient2;
        int dur = durationMs;
        if (dur <= 0) {
            SpellInfo prev = spells.get(id);
            if (prev != null && prev.durationMs() > 0) {
                dur = prev.durationMs();
            }
        }
        int misc = misc1;
        if (misc == 0) {
            SpellInfo prev = spells.get(id);
            if (prev != null && prev.misc() != 0) {
                misc = prev.misc();
            }
        }
        int amountMin = minDmg;
        int amountMax = maxDmg;
        int amp = amp1;
        if (id == SEE_ETHEREUM_RELAY) {
            amountMin = ETHEREUM_RELAY_HIDES;
            amountMax = ETHEREUM_RELAY_HIDES;
        }
        // Drink script OnApply: copy PERIODIC_DUMMY amount onto MOD_POWER_REGEN when base is 0.
        if (aura == AuraEngine.SPELL_AURA_MOD_POWER_REGEN && amountMin <= 0
                && aura2 == AuraEngine.SPELL_AURA_PERIODIC_DUMMY && min2 > 0) {
            amountMin = min2;
            amountMax = max2;
            if (amountMax <= 0) {
                amountMax = min2;
            }
            if (amp <= 0) {
                amp = amp2;
            }
            if (amp <= 0) {
                amp = DRINK_AMPLITUDE_MS;
            }
        }
        if (amp <= 0 && aura == AuraEngine.SPELL_AURA_MOD_REGEN) {
            amp = FOOD_AMPLITUDE_MS;
        }
        if (amp <= 0 && aura == AuraEngine.SPELL_AURA_MOD_POWER_REGEN) {
            amp = DRINK_AMPLITUDE_MS;
        }
        if (amp <= 0) {
            SpellInfo prev = spells.get(id);
            if (prev != null && prev.amplitudeMs() > 0) {
                amp = prev.amplitudeMs();
            }
        }
        if (effect == SpellEngine.EFFECT_SEND_TAXI) {
            engine.rules.taxiPaths.add(misc);
        }
        spells.put(id, new SpellInfo(id, effect, aura, school, mana, amountMin, amountMax, range, misc, itemClass)
                .withCastTime(castMs).withGcd(gcdMs).withRecovery(recoveryMs).withDuration(dur)
                .withAmplitude(amp).withPowerType(engine.powerTypeForTemplate(id, powerType))
                .withBonusScaling(coefficient1, apCoefficient1, maxLevel, spellLevel));
        List<SpellInfo> extra = new ArrayList<>();
        // An empty second effect keeps its place, because targets and amounts are noted by the number of the effect.
        if (effect2 != 0 || effect3 != 0) {
            extra.add(new SpellInfo(id, effect2, aura2, school, 0, min2, max2, range, misc2, itemClass)
                    .withAmplitude(amp2)
                    .withBonusScaling(coefficient2, apSecond, maxLevel, spellLevel));
        }
        if (effect3 != 0) {
            extra.add(new SpellInfo(id, effect3, aura3, school, 0, min3, max3, range, misc3, itemClass)
                    .withAmplitude(amp3)
                    .withBonusScaling(coefficient3, apCoefficient3, maxLevel, spellLevel));
        }
        extra.stream().filter(e -> e.effect() == SpellEngine.EFFECT_SEND_TAXI)
                .forEach(e -> engine.rules.taxiPaths.add(e.misc()));
        if (extra.isEmpty()) {
            extraEffects.remove(id);
        } else {
            extraEffects.put(id, extra);
        }
        if (procFlag != 0) {
            procFlags.put(id, procFlag);
        } else {
            procFlags.remove(id);
        }
        if (triggerSpell != 0) {
            triggerSpells.put(id, triggerSpell);
        } else {
            triggerSpells.remove(id);
        }
    
    }
}
