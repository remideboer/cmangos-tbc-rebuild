package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;

/**
 * What auras change about the damage that a unit takes: by school, in melee and from afar, from spells that hit an
 * area, and through the resistances of the unit.
 *
 * <p>Changes when: an aura can protect or weaken a unit in another way. A shield is in {@link Shields}.
 */
public final class DamageTaken {
    private final Unit unit;

    DamageTaken(Unit unit) {
        this.unit = unit;
    }

    /** SPELL_AURA_MOD_DAMAGE_TAKEN stacks — GetTotalAuraModifierByMiscMask. */
    private final java.util.ArrayList<int[]> damageTakenMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN — GetTotalAuraModifier (no mask). */
    private int rangedDamageTaken;
    /** SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN — GetTotalAuraModifier (no mask). */
    private int meleeDamageTaken;
    /** SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS — GetTotalAuraModifier on victim. */
    private int rangedAttackPowerAttackerBonus;
    /** SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS. */
    private int meleeAttackPowerAttackerBonus;
    /** SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT — GetTotalAuraMultiplier (no mask). */
    private final java.util.ArrayList<Integer> rangedDamageTakenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT — GetTotalAuraMultiplier (no mask). */
    private final java.util.ArrayList<Integer> meleeDamageTakenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE — GetTotalAuraMultiplier for AoE taken. */
    private final java.util.ArrayList<Integer> aoeDamageAvoidanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT — [schoolMask, stat, amount] armor. */
    private final java.util.ArrayList<int[]> resistanceOfStatPercentMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE — [schoolMask, amount] max+/- per school. */
    private final java.util.ArrayList<int[]> resistanceExclusiveMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN — GetTotalAuraMultiplierByMiscMask. */
    private final java.util.ArrayList<int[]> damageTakenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_AOE_AVOIDANCE — GetTotalAuraModifier in MagicSpellHitResult. */
    private int aoeAvoidanceBonus;

    /**
     * CMaNGOS SPELL_AURA_MOD_DAMAGE_TAKEN apply/unapply — store mask+amount for
     * {@link #damageTakenBonus(int)}.
     */
    public void applyDamageTakenMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            damageTakenMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < damageTakenMods.size(); i++) {
            int[] m = damageTakenMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                damageTakenMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_DAMAGE_TAKEN, schoolMask). */
    public int damageTakenBonus(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : damageTakenMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN apply/unapply. */
    public void applyRangedDamageTakenMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        rangedDamageTaken += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN). */
    public int rangedDamageTakenBonus() {
        return rangedDamageTaken;
    }

    /** CMaNGOS SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN apply/unapply. */
    public void applyMeleeDamageTakenMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        meleeDamageTaken += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN). */
    public int meleeDamageTakenBonus() {
        return meleeDamageTaken;
    }

    /** CMaNGOS SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS apply/unapply. */
    public void applyRangedAttackPowerAttackerBonus(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        rangedAttackPowerAttackerBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS). */
    public int rangedAttackPowerAttackerBonus() {
        return rangedAttackPowerAttackerBonus;
    }

    /** SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS: attack power for whoever strikes unit unit in melee. */
    public void applyMeleeAttackPowerAttackerBonus(int amount, boolean apply) {
        meleeAttackPowerAttackerBonus += apply ? amount : -amount;
    }

    public int meleeAttackPowerAttackerBonus() {
        return meleeAttackPowerAttackerBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT apply/unapply. */
    public void applyRangedDamageTakenPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            rangedDamageTakenPctMods.add(amount);
            return;
        }
        rangedDamageTakenPctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float rangedDamageTakenPctMultiplier() {
        float mult = 1.0f;
        for (int amount : rangedDamageTakenPctMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT apply/unapply. */
    public void applyMeleeDamageTakenPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            meleeDamageTakenPctMods.add(amount);
            return;
        }
        meleeDamageTakenPctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float meleeDamageTakenPctMultiplier() {
        float mult = 1.0f;
        for (int amount : meleeDamageTakenPctMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE apply/unapply. */
    public void applyAoeDamageAvoidanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            aoeDamageAvoidanceMods.add(amount);
            return;
        }
        aoeDamageAvoidanceMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float aoeDamageAvoidanceMultiplier() {
        float mult = 1.0f;
        for (int amount : aoeDamageAvoidanceMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT apply/unapply. */
    public void applyResistanceOfStatPercentMod(int schoolMask, int stat, int amount, boolean apply) {
        if ((schoolMask & 1) == 0 || amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        if (apply) {
            resistanceOfStatPercentMods.add(new int[]{schoolMask, stat, amount});
            return;
        }
        for (int i = 0; i < resistanceOfStatPercentMods.size(); i++) {
            int[] m = resistanceOfStatPercentMods.get(i);
            if (m[0] == schoolMask && m[1] == stat && m[2] == amount) {
                resistanceOfStatPercentMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS Player::UpdateArmor — aura 182 portion for SCHOOL_MASK_NORMAL:
     * GetStat(miscB) * amount * 0.01.
     */
    public int resistanceOfStatPercentArmorBonus() {
        int sum = 0;
        for (int[] m : resistanceOfStatPercentMods) {
            if ((m[0] & 1) != 0) {
                sum += (int) (unit.getInt(UpdateFields.UNIT_FIELD_STAT0 + m[1]) * (m[2] * 0.01f));
            }
        }
        return sum;
    }

    /**
     * CMaNGOS HandleAuraModResistanceExclusive — max positive and max negative amount
     * per school bit; mutates UNIT_FIELD_RESISTANCES by the exclusive delta.
     */
    public void applyResistanceExclusiveMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        int[] oldEff = new int[7];
        for (int i = 0; i < 7; i++) {
            oldEff[i] = resistanceExclusiveEffective(i);
        }
        if (apply) {
            resistanceExclusiveMods.add(new int[]{schoolMask, amount});
        } else {
            for (int i = 0; i < resistanceExclusiveMods.size(); i++) {
                int[] m = resistanceExclusiveMods.get(i);
                if (m[0] == schoolMask && m[1] == amount) {
                    resistanceExclusiveMods.remove(i);
                    break;
                }
            }
        }
        for (int i = 0; i < 7; i++) {
            int delta = resistanceExclusiveEffective(i) - oldEff[i];
            if (delta == 0) {
                continue;
            }
            int resistField = UpdateFields.UNIT_FIELD_RESISTANCES + i;
            unit.setInt(resistField, unit.getInt(resistField) + delta);
            int buffBase = amount > 0
                    ? UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSPOSITIVE
                    : UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSNEGATIVE;
            int buffField = buffBase + i;
            unit.setInt(buffField, unit.getInt(buffField) + delta);
        }
    }

    private int resistanceExclusiveEffective(int school) {
        int maxPos = 0;
        int maxNeg = 0;
        int bit = 1 << school;
        for (int[] m : resistanceExclusiveMods) {
            if ((m[0] & bit) == 0) {
                continue;
            }
            if (m[1] > maxPos) {
                maxPos = m[1];
            } else if (m[1] < maxNeg) {
                maxNeg = m[1];
            }
        }
        return maxPos + maxNeg;
    }

    /** CMaNGOS SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN apply/unapply. */
    public void applyDamageTakenPctMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            damageTakenPctMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < damageTakenPctMods.size(); i++) {
            int[] m = damageTakenPctMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                damageTakenPctMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS GetTotalAuraMultiplierByMiscMask(SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN).
     * Product of (100+amount)/100 for matching school masks; 1.0 when none.
     */
    public float damageTakenPctMultiplier(int schoolMask) {
        return BorrowedStats.times(unit, ownDamageTakenPctMultiplier(schoolMask), unit -> unit.damageTaken.damageTakenPctMultiplier(schoolMask));
    }

    private float ownDamageTakenPctMultiplier(int schoolMask) {
        if (schoolMask == 0) {
            return 1.0f;
        }
        float mult = 1.0f;
        for (int[] m : damageTakenPctMods) {
            if ((m[0] & schoolMask) != 0) {
                mult *= (100.0f + m[1]) / 100.0f;
            }
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_AOE_AVOIDANCE apply/unapply. */
    public void applyAoeAvoidanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        aoeAvoidanceBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_AOE_AVOIDANCE). */
    public int aoeAvoidanceBonus() {
        return BorrowedStats.plus(unit, aoeAvoidanceBonus, unit -> unit.damageTaken.aoeAvoidanceBonus());
    }
}
