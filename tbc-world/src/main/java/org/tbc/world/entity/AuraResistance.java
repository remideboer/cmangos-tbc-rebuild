package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * How well a unit resists what others put on it: the chance to escape a stun or a poison, how much shorter it lasts,
 * and how hard its own auras are to dispel. Also how little a blow holds up its cast.
 *
 * <p>Changes when: an aura can shorten or ward off effects in another way.
 */
public final class AuraResistance {
    private final Unit unit;

    AuraResistance(Unit unit) {
        this.unit = unit;
    }

    /** SPELL_AURA_MOD_MECHANIC_RESISTANCE — GetTotalAuraModifierByMiscValue. */
    private final java.util.ArrayList<int[]> mechanicResistanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MECHANIC_DURATION_MOD — stacking % by mechanic (CalculateAuraDuration). */
    private final java.util.ArrayList<int[]> mechanicDurationMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK — max-negative only. */
    private final java.util.ArrayList<int[]> mechanicDurationModsNotStack = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_DISPEL_RESIST — GetTotalAuraModifier for ProcessDispelList. */
    private int dispelResistBonus;
    /** SPELL_AURA_MOD_DEBUFF_RESISTANCE — GetTotalAuraModifierByMiscValue(dispel). */
    private final java.util.ArrayList<int[]> debuffResistanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_RESIST_PUSHBACK — GetTotalAuraModifier in Spell::Delayed. */
    private int resistPushbackBonus;

    /** CMaNGOS SPELL_AURA_MOD_MECHANIC_RESISTANCE apply/unapply. */
    public void applyMechanicResistanceMod(int mechanic, int amount, boolean apply) {
        if (mechanic == 0 || amount == 0) {
            return;
        }
        if (apply) {
            mechanicResistanceMods.add(new int[]{mechanic, amount});
            return;
        }
        for (int i = 0; i < mechanicResistanceMods.size(); i++) {
            int[] m = mechanicResistanceMods.get(i);
            if (m[0] == mechanic && m[1] == amount) {
                mechanicResistanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MOD_MECHANIC_RESISTANCE, mechanic). */
    public int mechanicResistanceBonus(int mechanic) {
        return BorrowedStats.plus(unit, ownMechanicResistanceBonus(mechanic), unit -> unit.resistance.mechanicResistanceBonus(mechanic));
    }

    private int ownMechanicResistanceBonus(int mechanic) {
        if (mechanic == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : mechanicResistanceMods) {
            if (m[0] == mechanic) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MECHANIC_DURATION_MOD apply/unapply. */
    public void applyMechanicDurationMod(int mechanic, int amount, boolean apply) {
        if (mechanic == 0 || amount == 0) {
            return;
        }
        if (apply) {
            mechanicDurationMods.add(new int[]{mechanic, amount});
            return;
        }
        for (int i = 0; i < mechanicDurationMods.size(); i++) {
            int[] m = mechanicDurationMods.get(i);
            if (m[0] == mechanic && m[1] == amount) {
                mechanicDurationMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MECHANIC_DURATION_MOD, mechanic). */
    public int mechanicDurationMod(int mechanic) {
        return BorrowedStats.plus(unit, ownMechanicDurationMod(mechanic), unit -> unit.resistance.mechanicDurationMod(mechanic));
    }

    private int ownMechanicDurationMod(int mechanic) {
        if (mechanic == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : mechanicDurationMods) {
            if (m[0] == mechanic) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK apply/unapply. */
    public void applyMechanicDurationModNotStack(int mechanic, int amount, boolean apply) {
        if (mechanic == 0 || amount == 0) {
            return;
        }
        if (apply) {
            mechanicDurationModsNotStack.add(new int[]{mechanic, amount});
            return;
        }
        for (int i = 0; i < mechanicDurationModsNotStack.size(); i++) {
            int[] m = mechanicDurationModsNotStack.get(i);
            if (m[0] == mechanic && m[1] == amount) {
                mechanicDurationModsNotStack.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_DISPEL_RESIST apply/unapply. */
    public void applyDispelResistMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        dispelResistBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_DISPEL_RESIST). */
    public int dispelResistBonus() {
        return dispelResistBonus;
    }

    /** CMaNGOS GetMaxNegativeAuraModifierByMiscValue(MECHANIC_DURATION_MOD_NOT_STACK). */
    public int mechanicDurationModNotStack(int mechanic) {
        return BorrowedStats.least(unit, ownMechanicDurationModNotStack(mechanic), unit -> unit.resistance.mechanicDurationModNotStack(mechanic));
    }

    private int ownMechanicDurationModNotStack(int mechanic) {
        if (mechanic == 0) {
            return 0;
        }
        int mostNeg = 0;
        for (int[] m : mechanicDurationModsNotStack) {
            if (m[0] == mechanic && m[1] < mostNeg) {
                mostNeg = m[1];
            }
        }
        return mostNeg;
    }

    /**
     * CMaNGOS Unit::CalculateAuraDuration — min(0, stacking, not-stack max-negative).
     */
    public int calculateAuraDuration(int durationMs, int mechanic) {
        if (durationMs <= 0) {
            return durationMs;
        }
        int stacking = mechanicDurationMod(mechanic);
        int notStack = mechanicDurationModNotStack(mechanic);
        int mod = Math.min(0, Math.min(stacking, notStack));
        if (mod == 0) {
            return durationMs;
        }
        long scaled = (long) durationMs * (100 + mod) / 100;
        return scaled < 0 ? 0 : (int) scaled;
    }

    /** CMaNGOS SPELL_AURA_MOD_DEBUFF_RESISTANCE apply/unapply. */
    public void applyDebuffResistanceMod(int dispelType, int amount, boolean apply) {
        if (dispelType == 0 || amount == 0) {
            return;
        }
        if (apply) {
            debuffResistanceMods.add(new int[]{dispelType, amount});
            return;
        }
        for (int i = 0; i < debuffResistanceMods.size(); i++) {
            int[] m = debuffResistanceMods.get(i);
            if (m[0] == dispelType && m[1] == amount) {
                debuffResistanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MOD_DEBUFF_RESISTANCE, type). */
    public int debuffResistanceBonus(int dispelType) {
        return BorrowedStats.plus(unit, ownDebuffResistanceBonus(dispelType), unit -> unit.resistance.debuffResistanceBonus(dispelType));
    }

    private int ownDebuffResistanceBonus(int dispelType) {
        if (dispelType == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : debuffResistanceMods) {
            if (m[0] == dispelType) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_RESIST_PUSHBACK apply/unapply. */
    public void applyResistPushbackMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        resistPushbackBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_RESIST_PUSHBACK). */
    public int resistPushbackBonus() {
        return resistPushbackBonus;
    }
}
