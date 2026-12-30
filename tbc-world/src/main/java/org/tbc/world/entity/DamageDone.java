package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * What auras add to the damage that a unit does: by school, against a kind of creature, and on a critical hit.
 *
 * <p>Changes when: an aura can raise or lower the damage of a unit in another way. What auras on the victim do is in
 * {@link DamageTaken}.
 */
public final class DamageDone {
    private final Unit unit;

    DamageDone(Unit unit) {
        this.unit = unit;
    }

    /** SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS — [creatureTypeMask, amount]. */
    private final java.util.ArrayList<int[]> flatSpellDamageVersusMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE — GetTotalAuraModifier on victim. */
    private int attackerMeleeCritDamageBonus;
    /** SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE — GetTotalAuraModifier on victim. */
    private int attackerRangedCritDamageBonus;
    /** SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE — [schoolMask, amount] on victim. */
    private final java.util.ArrayList<int[]> attackerSpellCritDamageMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_DAMAGE_PERCENT_DONE — [schoolMask, amount], for spells of anyone and blows of a creature. */
    private final java.util.ArrayList<int[]> damageDonePctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_CRIT_DAMAGE_BONUS — GetTotalAuraModifier in crit damage. */
    private int critDamageBonus;
    /** SPELL_AURA_MOD_DAMAGE_DONE_VERSUS — [creatureTypeMask, amount]. */
    private final java.util.ArrayList<int[]> damageDoneVersusMods = new java.util.ArrayList<>();
    /** Item-neutral SPELL_AURA_MOD_DAMAGE_DONE — [schoolMask, amount]. */
    private final java.util.ArrayList<int[]> flatSpellDamageDoneMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT — [schoolMask, stat, amount]. */
    private final java.util.ArrayList<int[]> spellDamageOfStatPercentMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER — [schoolMask, amount]. */
    private final java.util.ArrayList<int[]> spellDamageOfAttackPowerMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_DAMAGE_DONE_CREATURE — GetTotalAuraModifierByMiscMask(creatureTypeMask). */
    private final java.util.ArrayList<int[]> damageDoneCreatureMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS — GetTotalAuraModifierByMiscMask in MeleeDamageBonusDone. */
    private final java.util.ArrayList<int[]> meleeApVersusMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS — GetTotalAuraModifierByMiscMask in MeleeDamageBonusDone. */
    private final java.util.ArrayList<int[]> rangedApVersusMods = new java.util.ArrayList<>();

    /** CMaNGOS SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS apply/unapply. */
    public void applyFlatSpellDamageVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            flatSpellDamageVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < flatSpellDamageVersusMods.size(); i++) {
            int[] m = flatSpellDamageVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                flatSpellDamageVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS, mask). */
    public int flatSpellDamageVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : flatSpellDamageVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE apply/unapply. */
    public void applyAttackerMeleeCritDamageMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerMeleeCritDamageBonus += apply ? amount : -amount;
    }

    public int attackerMeleeCritDamageBonus() {
        return BorrowedStats.plus(unit, attackerMeleeCritDamageBonus, unit -> unit.damageDone.attackerMeleeCritDamageBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE apply/unapply. */
    public void applyAttackerRangedCritDamageMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerRangedCritDamageBonus += apply ? amount : -amount;
    }

    public int attackerRangedCritDamageBonus() {
        return BorrowedStats.plus(unit, attackerRangedCritDamageBonus, unit -> unit.damageDone.attackerRangedCritDamageBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE apply/unapply. */
    public void applyAttackerSpellCritDamageMod(int schoolMask, int amount, boolean apply) {
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        if (apply) {
            attackerSpellCritDamageMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < attackerSpellCritDamageMods.size(); i++) {
            int[] m = attackerSpellCritDamageMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                attackerSpellCritDamageMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE, mask). */
    public int attackerSpellCritDamageBonus(int schoolMask) {
        int sum = 0;
        for (int[] m : attackerSpellCritDamageMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** SPELL_AURA_MOD_DAMAGE_PERCENT_DONE without a weapon that it asks for. */
    public void applyDamageDonePctMod(int schoolMask, int amount, boolean apply) {
        int[] mod = {schoolMask, amount};
        if (apply) {
            damageDonePctMods.add(mod);
            return;
        }
        for (int i = 0; i < damageDonePctMods.size(); i++) {
            if (java.util.Arrays.equals(damageDonePctMods.get(i), mod)) {
                damageDonePctMods.remove(i);
                return;
            }
        }
    }

    /** Unit::SpellDamageBonusDone, and for a creature also UNIT_MOD_DAMAGE_MAINHAND TOTAL_PCT. */
    public float damageDonePctMultiplier(int schoolMask) {
        int magic = schoolMask & ~1;
        float own = ownDamageDonePctMultiplier(schoolMask);
        // The weapon damage of a companion has the physical part of its character already.
        return magic == 0 ? own : BorrowedStats.times(unit, own, unit -> unit.damageDone.damageDonePctMultiplier(magic));
    }

    private float ownDamageDonePctMultiplier(int schoolMask) {
        float mult = 1f;
        for (int[] m : damageDonePctMods) {
            mult *= (m[0] & schoolMask) != 0 ? Math.max(0f, (100f + m[1]) / 100f) : 1f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_CRIT_DAMAGE_BONUS apply/unapply. */
    public void applyCritDamageBonusMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        critDamageBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_CRIT_DAMAGE_BONUS). */
    public int critDamageBonus() {
        return BorrowedStats.plus(unit, critDamageBonus, unit -> unit.damageDone.critDamageBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_DAMAGE_DONE_VERSUS apply/unapply. */
    public void applyDamageDoneVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            damageDoneVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < damageDoneVersusMods.size(); i++) {
            int[] m = damageDoneVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                damageDoneVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_DAMAGE_DONE_VERSUS, mask). */
    public int damageDoneVersusBonus(int creatureTypeMask) {
        return BorrowedStats.plus(unit, ownDamageDoneVersusBonus(creatureTypeMask), unit -> unit.damageDone.damageDoneVersusBonus(creatureTypeMask));
    }

    private int ownDamageDoneVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : damageDoneVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS item-neutral SPELL_AURA_MOD_DAMAGE_DONE apply/unapply. */
    public void applyFlatSpellDamageDoneMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            flatSpellDamageDoneMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < flatSpellDamageDoneMods.size(); i++) {
            int[] mod = flatSpellDamageDoneMods.get(i);
            if (mod[0] == schoolMask && mod[1] == amount) {
                flatSpellDamageDoneMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT apply/unapply. */
    public void applySpellDamageOfStatPercentMod(int schoolMask, int stat, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        if (apply) {
            spellDamageOfStatPercentMods.add(new int[]{schoolMask, stat, amount});
            return;
        }
        for (int i = 0; i < spellDamageOfStatPercentMods.size(); i++) {
            int[] m = spellDamageOfStatPercentMods.get(i);
            if (m[0] == schoolMask && m[1] == stat && m[2] == amount) {
                spellDamageOfStatPercentMods.remove(i);
                return;
            }
        }
    }

    /** The auras that raise spell damage of a school; gear is not in here. */
    protected int spellDamageBuffs(int schoolMask) {
        return flatSpellDamageDoneMods.stream().filter(m -> (m[0] & schoolMask) != 0 && m[1] > 0)
                .mapToInt(m -> m[1]).sum();
    }

    /**
     * CMaNGOS Unit::SpellBaseDamageBonusDone — aura 174 + 237 portions:
     * GetStat(miscB) * amount / 100 and GetTotalAttackPowerValue(BASE) * amount / 100.
     */
    public int spellBaseDamageBonusDone(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] mod : flatSpellDamageDoneMods) {
            if ((mod[0] & schoolMask) != 0) {
                sum += mod[1];
            }
        }
        for (int[] m : spellDamageOfStatPercentMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += (int) (unit.statWorth(m[1]) * m[2] / 100.0f);
            }
        }
        float ap = unit.powerWorth();
        for (int[] m : spellDamageOfAttackPowerMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += (int) (ap * m[1] / 100.0f);
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER apply/unapply. */
    public void applySpellDamageOfAttackPowerMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            spellDamageOfAttackPowerMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < spellDamageOfAttackPowerMods.size(); i++) {
            int[] m = spellDamageOfAttackPowerMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                spellDamageOfAttackPowerMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_DAMAGE_DONE_CREATURE apply/unapply. */
    public void applyDamageDoneCreatureMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            damageDoneCreatureMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < damageDoneCreatureMods.size(); i++) {
            int[] m = damageDoneCreatureMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                damageDoneCreatureMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_DAMAGE_DONE_CREATURE, mask). */
    public int damageDoneCreatureBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : damageDoneCreatureMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS apply/unapply. */
    public void applyMeleeAttackPowerVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            meleeApVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < meleeApVersusMods.size(); i++) {
            int[] m = meleeApVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                meleeApVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS apply/unapply. */
    public void applyRangedAttackPowerVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            rangedApVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < rangedApVersusMods.size(); i++) {
            int[] m = rangedApVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                rangedApVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS, mask). */
    public int rangedAttackPowerVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : rangedApVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS, mask). */
    public int meleeAttackPowerVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : meleeApVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }
}
