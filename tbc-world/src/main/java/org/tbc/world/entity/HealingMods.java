package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * What auras change about the healing that a unit gives and gets.
 *
 * <p>Changes when: an aura can raise or lower healing in another way.
 */
public final class HealingMods {
    private final Unit unit;

    HealingMods(Unit unit) {
        this.unit = unit;
    }

    /** SPELL_AURA_MOD_HEALING — SpellBaseHealingBonusTaken by school mask. */
    private final java.util.ArrayList<int[]> healingTakenMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_HEALING_DONE — SpellBaseHealingBonusDone by school mask. */
    private final java.util.ArrayList<int[]> flatHealingDoneMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_HEALING_DONE_PERCENT — product in SpellHealingBonusDone. */
    private final java.util.ArrayList<Integer> healingDonePctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_HEALING_PCT — max positive and max negative in SpellHealingBonusTaken. */
    private final java.util.ArrayList<Integer> healingTakenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT — [stat, amount]. */
    private final java.util.ArrayList<int[]> spellHealingOfStatPercentMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER — [schoolMask, amount]. */
    private final java.util.ArrayList<int[]> spellHealingOfAttackPowerMods = new java.util.ArrayList<>();

    /** CMaNGOS SPELL_AURA_MOD_HEALING apply/unapply. */
    public void applyHealingTakenMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            healingTakenMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < healingTakenMods.size(); i++) {
            int[] m = healingTakenMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                healingTakenMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SpellBaseHealingBonusTaken — sum by school mask. */
    public int healingTakenBonus(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : healingTakenMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALING_DONE_PERCENT apply/unapply. */
    public void applyHealingDonePctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            healingDonePctMods.add(amount);
            return;
        }
        healingDonePctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS SpellHealingBonusDone loop over SPELL_AURA_MOD_HEALING_DONE_PERCENT.
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float healingDonePctMultiplier() {
        float mult = 1.0f;
        for (int amount : healingDonePctMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALING_PCT apply/unapply. */
    public void applyHealingTakenPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            healingTakenPctMods.add(amount);
            return;
        }
        healingTakenPctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS SpellHealingBonusTaken: max negative then max positive
     * GetMax*AuraModifier(SPELL_AURA_MOD_HEALING_PCT); 1.0 when none.
     */
    public float healingTakenPctMultiplier() {
        return BorrowedStats.times(unit, ownHealingTakenPctMultiplier(), unit -> unit.healing.healingTakenPctMultiplier());
    }

    private float ownHealingTakenPctMultiplier() {
        int maxNeg = 0;
        int maxPos = 0;
        for (int amount : healingTakenPctMods) {
            if (amount < maxNeg) {
                maxNeg = amount;
            } else if (amount > maxPos) {
                maxPos = amount;
            }
        }
        float mult = 1.0f;
        if (maxNeg != 0) {
            mult *= (100.0f + maxNeg) / 100.0f;
        }
        if (maxPos != 0) {
            mult *= (100.0f + maxPos) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT apply/unapply. */
    public void applySpellHealingOfStatPercentMod(int stat, int amount, boolean apply) {
        if (amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        if (apply) {
            spellHealingOfStatPercentMods.add(new int[]{stat, amount});
            return;
        }
        for (int i = 0; i < spellHealingOfStatPercentMods.size(); i++) {
            int[] m = spellHealingOfStatPercentMods.get(i);
            if (m[0] == stat && m[1] == amount) {
                spellHealingOfStatPercentMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS Unit::SpellBaseHealingBonusDone — aura 175 portion (all schools).
     */
    public int spellBaseHealingBonusDone() {
        return spellBaseHealingBonusDone(~0);
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALING_DONE apply/unapply. */
    public void applyFlatHealingDoneMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            flatHealingDoneMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < flatHealingDoneMods.size(); i++) {
            int[] mod = flatHealingDoneMods.get(i);
            if (mod[0] == schoolMask && mod[1] == amount) {
                flatHealingDoneMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS Unit::SpellBaseHealingBonusDone — auras 135 + 175 + 238:
     * GetStat * amount / 100 and GetTotalAttackPowerValue(BASE) * amount / 100 by school.
     */
    public int spellBaseHealingBonusDone(int schoolMask) {
        int sum = 0;
        for (int[] mod : flatHealingDoneMods) {
            if ((mod[0] & schoolMask) != 0) {
                sum += mod[1];
            }
        }
        for (int[] m : spellHealingOfStatPercentMods) {
            sum += (int) (unit.statWorth(m[0]) * m[1] / 100.0f);
        }
        if (schoolMask != 0) {
            float ap = unit.powerWorth();
            for (int[] m : spellHealingOfAttackPowerMods) {
                if ((m[0] & schoolMask) != 0) {
                    sum += (int) (ap * m[1] / 100.0f);
                }
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER apply/unapply. */
    public void applySpellHealingOfAttackPowerMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            spellHealingOfAttackPowerMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < spellHealingOfAttackPowerMods.size(); i++) {
            int[] m = spellHealingOfAttackPowerMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                spellHealingOfAttackPowerMods.remove(i);
                return;
            }
        }
    }
}
