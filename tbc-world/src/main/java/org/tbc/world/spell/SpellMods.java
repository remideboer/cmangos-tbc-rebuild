package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.gamedata.SpellTemplates;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Auras 107 and 108: a talent, buff or item that changes some spells of its owner, such as the cast time of Fireball.
 * This class knows which spells each one covers and applies it; {@link SpellModifiers} holds those of one player.
 *
 * <p>Changes when: it changes which spells a modifier covers, or when a charge is spent.
 * <p>Works with: {@link SpellModifiers} (the modifiers of one player), {@link SpellRules} (the families of spells),
 * {@link AuraModifiers} (puts them on), {@link Procs} (spends a charge).
 */
public final class SpellMods {
    private static final int EFFECTS = 3;
    /** Shadow Trance, Netherwind Focus and Backlash: one cast, though the row does not say so. */
    private static final java.util.Set<Integer> ONE_CAST = java.util.Set.of(17941, 22008, 34936);
    private static final int[] OF_EFFECT = {SpellModifiers.SPELLMOD_EFFECT1, SpellModifiers.SPELLMOD_EFFECT2,
            SpellModifiers.SPELLMOD_EFFECT3};
    /** SharedDefines.h: the SpellFamilyName of each class id. */
    private static final int[] FAMILY_OF_CLASS = {0, 4, 10, 9, 8, 6, 0, 11, 3, 5, 0, 7};

    /** A buff that covers a cast in progress, as it was when the cast began to land. */
    record Used(Unit.Aura aura) {
    }

    private final SpellRules rules;
    private final Map<Integer, long[]> masks = new HashMap<>();
    /** ProcCharges: how many casts the buff covers. */
    private final Map<Integer, Integer> charges = new HashMap<>();
    private boolean loaded;

    SpellMods(SpellRules rules) {
        this.rules = rules;
    }

    /** {@code covered} has the family flags for each effect of {@code aura}. */
    public void put(int aura, int casts, long... covered) {
        loaded = true;
        masks.put(aura, java.util.Arrays.copyOf(covered, EFFECTS));
        if (casts > 0 || ONE_CAST.contains(aura)) {
            charges.put(aura, Math.max(1, casts));
        }
    }

    /** How many casts use up {@code aura}; 0 for one that only time ends. */
    int charges(int aura) {
        return charges.getOrDefault(aura, 0);
    }

    boolean knows(int aura) {
        return masks.containsKey(aura);
    }

    static boolean isModifier(SpellInfo sp) {
        return sp.aura() == SpellModifiers.SPELLMOD_FLAT || sp.aura() == SpellModifiers.SPELLMOD_PCT;
    }

    /**
     * Before effect {@code index} of a modifier aura is put on {@code target}. False when it should not be: the body of
     * a companion never uses up a buff for one cast, so it would keep it.
     */
    boolean prepare(Unit target, SpellInfo sp, int index) {
        Player owner = ThreatModifiers.characterOf(target);
        if (owner == null) {
            return true;
        }
        owner.spellMods().scope(new SpellModifiers.Scope() {
            @Override
            public long mask(int spellId) {
                return !loaded ? SpellModifiers.AFFECT_ALL : knows(spellId) ? masks.get(spellId)[index] : 0L;
            }

            @Override
            public boolean covers(SpellModifiers.SpellModifier mod, int spellId) {
                return SpellMods.this.covers(mod, spellId);
            }
        });
        return target == owner || !charges.containsKey(sp.id());
    }

    private boolean covers(SpellModifiers.SpellModifier mod, int spellId) {
        if (!loaded) {
            return mod.mask() != 0;
        }
        SpellRules.Row spell = rules.of(spellId);
        return (mod.mask() & spell.familyFlags()) != 0 && rules.of(mod.spellId()).family() == spell.family()
                && !rules.traits.ignoresCaster(spellId);
    }

    static int apply(Unit caster, int spell, int op, int base) {
        return (int) apply(caster, spell, op, (double) base);
    }

    static double apply(Unit caster, int spell, int op, double base) {
        Player owner = ThreatModifiers.characterOf(caster);
        return owner == null ? base : owner.spellMods().apply(spell, op, base);
    }

    /** WorldObject::CalculateSpellEffectValue: the amount of effect {@code index}. */
    static int value(Unit caster, int spell, int index, int base) {
        return apply(caster, spell, OF_EFFECT[index], apply(caster, spell, SpellModifiers.SPELLMOD_ALL_EFFECTS, base));
    }

    /** The same for an effect that also follows the level and the combo points of its caster. */
    static int value(SpellEngine e, Unit caster, SpellInfo sp, int index, int base) {
        return e.rules.growth.scaled(caster, sp,
                value(caster, sp.id(), index, e.rules.growth.grown(caster, sp.id(), index, base)
                        + e.combo.ofPoints(caster, sp.id(), index)));
    }

    /** The effect with its changed amount. A tick keeps its own; see {@link AuraModifiers}. */
    static SpellInfo valued(SpellEngine e, Unit caster, SpellInfo sp, int index) {
        int min = value(e, caster, sp, index, sp.minDmg());
        int max = value(e, caster, sp, index, sp.maxDmg());
        return min == sp.minDmg() && max == sp.maxDmg() ? sp : withAmount(sp, min, max);
    }

    static SpellInfo withAmount(SpellInfo sp, int min, int max) {
        return new SpellInfo(sp.id(), sp.effect(), sp.aura(), sp.school(), sp.mana(), min, max, sp.maxRange(),
                        sp.misc(), sp.equippedItemClass(), sp.castTimeMs(), sp.gcdMs(), sp.recoveryMs(),
                        sp.durationMs(), sp.amplitudeMs(), sp.powerType(), sp.miscB(), sp.costPercent(),
                        sp.bonusCoefficient(), sp.attackPowerCoefficient(), sp.maxLevel(), sp.spellLevel());
    }

    /** For an effect that acts at once. An aura gets its amount in {@link AuraModifiers}. */
    static SpellInfo direct(SpellEngine e, Unit caster, SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_APPLY_AURA || caster == null
                || AuraLanding.APPLY_AREA_AURA_EFFECTS.contains(sp.effect()) ? sp
                : settled(e, ScriptedAmounts.ofCaster(caster, valued(e, caster, sp, AuraModifiers.index(e, sp)),
                        AuraModifiers.index(e, sp)));
    }

    /** WorldObject::CalculateSpellEffectValue rolls anew for each effect on each target. */
    static SpellInfo settled(SpellEngine e, SpellInfo sp) {
        if (sp.minDmg() >= sp.maxDmg()) {
            return sp;
        }
        int amount = rolled(e, sp);
        return withAmount(sp, amount, amount);
    }

    static int rolled(SpellEngine e, SpellInfo sp) {
        return e.wiring().rolled(sp.minDmg(), sp.maxDmg());
    }

    static float range(Unit caster, SpellInfo sp) {
        return sp.maxRange() <= 0f ? sp.maxRange()
                : (float) apply(caster, sp.id(), SpellModifiers.SPELLMOD_RANGE, sp.maxRange());
    }

    static float radius(Unit caster, int spell, float yards) {
        return yards <= 0f ? yards : (float) apply(caster, spell, SpellModifiers.SPELLMOD_RADIUS, yards);
    }

    /** Percent points on top of the crit chance of the sheet. */
    static double crit(Unit caster, int spell) {
        return apply(caster, spell, SpellModifiers.SPELLMOD_CRITICAL_CHANCE, 0.0);
    }

    /** Unit::CalculateCritAmount: 2 or 1.5 times the damage, with only the extra part changed. */
    static float critMultiplier(Unit caster, int spell, float normal) {
        return 1f + (float) apply(caster, spell, SpellModifiers.SPELLMOD_CRIT_DAMAGE_BONUS, normal - 1.0);
    }

    /** The buffs that this cast uses up. */
    List<Used> used(Player caster, int spell) {
        List<Used> all = new ArrayList<>();
        for (Unit.Aura aura : caster.auras) {
            if (charges.containsKey(aura.spellId()) && caster.spellMods().uses(aura.spellId(), spell)) {
                all.add(new Used(aura));
            }
        }
        return all;
    }

    /** Player::RemoveSpellMods, after the cast. A buff that the cast itself renewed counts anew. */
    void spend(Player caster, List<Used> used, long nowMs) {
        for (Used one : used) {
            int at = caster.auras.indexOf(one.aura());
            if (at >= 0) {
                Procs.spendCharge(caster, at, charges.get(one.aura().spellId()), nowMs);
            }
        }
    }

    /** SMSG_SET_FLAT_SPELL_MODIFIER and SMSG_SET_PCT_SPELL_MODIFIER: family bit, kind of change, total. */
    public void tell(Player p) {
        if (p.session == null) {
            return;
        }
        int clazz = p.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 8 & 0xFF;
        int family = clazz < FAMILY_OF_CLASS.length ? FAMILY_OF_CLASS[clazz] : 0;
        p.spellMods().news(aura -> family != 0 && rules.of(aura).family() == family).forEach((shown, total) -> {
            WowBuffer b = new WowBuffer(6);
            b.putU8(shown.bit());
            b.putU8(shown.op());
            b.putU32(total);
            p.session.send(shown.type() == SpellModifiers.SPELLMOD_FLAT ? Opcodes.SMSG_SET_FLAT_SPELL_MODIFIER
                    : Opcodes.SMSG_SET_PCT_SPELL_MODIFIER, b.array());
        });
    }

    void load(SpellTemplates spells, AffectedSpells affected) {
        for (SpellTemplate s : spells) {
            if (s.hasAura(SpellModifiers.SPELLMOD_FLAT) || s.hasAura(SpellModifiers.SPELLMOD_PCT)) {
                put(s.id(), s.proc().charges(), affected.by(s, 0), affected.by(s, 1), affected.by(s, 2));
            }
        }
    }
}
