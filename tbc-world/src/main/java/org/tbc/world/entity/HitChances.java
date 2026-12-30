package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * The chances that decide how a blow or a spell of a unit lands, and one on the unit: hit, critical hit, dodge, parry
 * and block, as far as auras change them.
 *
 * <p>Changes when: an aura can shift another chance. What the chances lead to is in {@code MeleeTable} and
 * {@code SpellHits}.
 */
public final class HitChances {
    private final Unit unit;

    HitChances(Unit unit) {
        this.unit = unit;
    }

    /** CMaNGOS m_modWeaponHitChance[MAX_ATTACK] — SPELL_AURA_MOD_HIT_CHANCE + ratings. */
    final float[] modWeaponHitChance = new float[Unit.MAX_ATTACK];
    /** CMaNGOS m_modSpellHitChance — SPELL_AURA_MOD_SPELL_HIT_CHANCE + CR_HIT_SPELL. */
    float modSpellHitChance;
    /** CMaNGOS m_modSpellCritChance[MAX_SPELL_SCHOOL] — SPELL_AURA_MOD_SPELL_CRIT_CHANCE. */
    private final float[] modSpellCritChance = new float[7];
    private float critChanceBonus;
    private float dodgeBonus;
    private float parryBonus;
    private float blockBonus;
    /** SPELL_AURA_MOD_COMBAT_RESULT_CHANCE — [victimState, amount] for CalculateEffective*Chance. */
    private final java.util.ArrayList<int[]> combatResultChanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_ENEMY_DODGE — GetTotalAuraModifier in CalculateEffectiveDodgeChance. */
    private int enemyDodgeMod;
    /** SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE — [schoolMask, amount] on victim. */
    private final java.util.ArrayList<int[]> attackerSpellCritChanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerMeleeHitChanceBonus;
    /** SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerRangedHitChanceBonus;
    /** SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE — [schoolMask, amount] on victim. */
    private final java.util.ArrayList<int[]> attackerSpellHitChanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerMeleeCritChanceBonus;
    /** SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerRangedCritChanceBonus;
    /** SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerSpellAndWeaponCritChanceBonus;
    /** SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT — [schoolMask, amount] on caster. */
    private final java.util.ArrayList<int[]> increasesSpellPctToHitMods = new java.util.ArrayList<>();
    /** SPELL_AURA_IGNORE_COMBAT_RESULT — MeleeHitOutcome misc values on attacker. */
    private final java.util.ArrayList<Integer> ignoreCombatResults = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_CRIT_PERCENT_VERSUS — [creatureTypeMask, amount]. */
    private final java.util.ArrayList<int[]> critPercentVersusMods = new java.util.ArrayList<>();

    /** CMaNGOS SPELL_AURA_MOD_COMBAT_RESULT_CHANCE apply/unapply by VICTIMSTATE misc. */
    public void applyCombatResultChanceMod(int victimState, int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            combatResultChanceMods.add(new int[]{victimState, amount});
            return;
        }
        for (int i = 0; i < combatResultChanceMods.size(); i++) {
            int[] m = combatResultChanceMods.get(i);
            if (m[0] == victimState && m[1] == amount) {
                combatResultChanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MOD_COMBAT_RESULT_CHANCE, victimState). */
    public int combatResultChanceBonus(int victimState) {
        return BorrowedStats.plus(unit, ownCombatResultChanceBonus(victimState), unit -> unit.chances.combatResultChanceBonus(victimState));
    }

    private int ownCombatResultChanceBonus(int victimState) {
        int sum = 0;
        for (int[] m : combatResultChanceMods) {
            if (m[0] == victimState) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_ENEMY_DODGE apply/unapply. */
    public void applyEnemyDodgeMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        enemyDodgeMod += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_ENEMY_DODGE). */
    public int enemyDodgeBonus() {
        return enemyDodgeMod;
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE apply/unapply. */
    public void applyAttackerSpellCritChanceMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            attackerSpellCritChanceMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < attackerSpellCritChanceMods.size(); i++) {
            int[] m = attackerSpellCritChanceMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                attackerSpellCritChanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE, mask). */
    public int attackerSpellCritChanceBonus(int schoolMask) {
        return BorrowedStats.plus(unit, ownAttackerSpellCritChanceBonus(schoolMask), unit -> unit.chances.attackerSpellCritChanceBonus(schoolMask));
    }

    private int ownAttackerSpellCritChanceBonus(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : attackerSpellCritChanceMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE apply/unapply. */
    public void applyAttackerMeleeHitChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerMeleeHitChanceBonus += apply ? amount : -amount;
    }

    public int attackerMeleeHitChanceBonus() {
        return BorrowedStats.plus(unit, attackerMeleeHitChanceBonus, unit -> unit.chances.attackerMeleeHitChanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE apply/unapply. */
    public void applyAttackerRangedHitChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerRangedHitChanceBonus += apply ? amount : -amount;
    }

    public int attackerRangedHitChanceBonus() {
        return BorrowedStats.plus(unit, attackerRangedHitChanceBonus, unit -> unit.chances.attackerRangedHitChanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE apply/unapply. */
    public void applyAttackerSpellHitChanceMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            attackerSpellHitChanceMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < attackerSpellHitChanceMods.size(); i++) {
            int[] m = attackerSpellHitChanceMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                attackerSpellHitChanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE, mask). */
    public int attackerSpellHitChanceBonus(int schoolMask) {
        return BorrowedStats.plus(unit, ownAttackerSpellHitChanceBonus(schoolMask), unit -> unit.chances.attackerSpellHitChanceBonus(schoolMask));
    }

    private int ownAttackerSpellHitChanceBonus(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : attackerSpellHitChanceMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE apply/unapply. */
    public void applyAttackerMeleeCritChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerMeleeCritChanceBonus += apply ? amount : -amount;
    }

    public int attackerMeleeCritChanceBonus() {
        return BorrowedStats.plus(unit, attackerMeleeCritChanceBonus, unit -> unit.chances.attackerMeleeCritChanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE apply/unapply. */
    public void applyAttackerRangedCritChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerRangedCritChanceBonus += apply ? amount : -amount;
    }

    public int attackerRangedCritChanceBonus() {
        return BorrowedStats.plus(unit, attackerRangedCritChanceBonus, unit -> unit.chances.attackerRangedCritChanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE apply/unapply. */
    public void applyAttackerSpellAndWeaponCritChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerSpellAndWeaponCritChanceBonus += apply ? amount : -amount;
    }

    public int attackerSpellAndWeaponCritChanceBonus() {
        return attackerSpellAndWeaponCritChanceBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT apply/unapply. */
    public void applyIncreasesSpellPctToHitMod(int schoolMask, int amount, boolean apply) {
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        if (apply) {
            increasesSpellPctToHitMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < increasesSpellPctToHitMods.size(); i++) {
            int[] m = increasesSpellPctToHitMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                increasesSpellPctToHitMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT, mask). */
    public int increasesSpellPctToHitBonus(int schoolMask) {
        return BorrowedStats.plus(unit, ownIncreasesSpellPctToHitBonus(schoolMask), unit -> unit.chances.increasesSpellPctToHitBonus(schoolMask));
    }

    private int ownIncreasesSpellPctToHitBonus(int schoolMask) {
        int sum = 0;
        for (int[] m : increasesSpellPctToHitMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_IGNORE_COMBAT_RESULT apply/unapply (misc = MeleeHitOutcome). */
    public void applyIgnoreCombatResultMod(int meleeHitOutcome, boolean apply) {
        if (meleeHitOutcome == 0) {
            return;
        }
        if (apply) {
            ignoreCombatResults.add(meleeHitOutcome);
            return;
        }
        ignoreCombatResults.remove((Integer) meleeHitOutcome);
    }

    /** CMaNGOS CanDodge/Parry/BlockAbility — attacker ignores unit MeleeHitOutcome. */
    public boolean ignoresCombatResult(int meleeHitOutcome) {
        return ignoreCombatResults.contains(meleeHitOutcome);
    }

    /** CMaNGOS SPELL_AURA_MOD_CRIT_PERCENT_VERSUS apply/unapply. */
    public void applyCritPercentVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            critPercentVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < critPercentVersusMods.size(); i++) {
            int[] m = critPercentVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                critPercentVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_CRIT_PERCENT_VERSUS, mask). */
    public int critPercentVersusBonus(int creatureTypeMask) {
        return BorrowedStats.plus(unit, ownCritPercentVersusBonus(creatureTypeMask), unit -> unit.chances.critPercentVersusBonus(creatureTypeMask));
    }

    private int ownCritPercentVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : critPercentVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS HandleModHitChance creature path / UpdateWeaponHitChances EquippedItemClass −1. */
    public void adjustWeaponHitChance(int attackType, float delta) {
        modWeaponHitChance[attackType] += delta;
    }

    /** CMaNGOS HandleModSpellHitChance creature path / UpdateSpellHitChances aura sum. */
    public void adjustSpellHitChance(float delta) {
        modSpellHitChance += delta;
    }

    /** Aura 52 on a creature: percent points of critical strikes on top of its own five. */
    public float critChanceBonus() {
        return critChanceBonus;
    }

    public void adjustCritChance(float delta) {
        critChanceBonus += delta;
    }

    /** Aura 49 on a creature. */
    public float dodgeBonus() {
        return dodgeBonus;
    }

    public void adjustDodge(float delta) {
        dodgeBonus += delta;
    }

    /** Aura 47 on a creature. */
    public float parryBonus() {
        return parryBonus;
    }

    public void adjustParry(float delta) {
        parryBonus += delta;
    }

    /** Aura 51 on a creature. */
    public float blockBonus() {
        return blockBonus;
    }

    public void adjustBlock(float delta) {
        blockBonus += delta;
    }

    /** CMaNGOS m_modSpellCritChance[school]. */
    public float spellCritChance(int school) {
        return modSpellCritChance[school];
    }

    /** CMaNGOS HandleModSpellCritChance creature path. */
    public void adjustSpellCritChance(int school, float delta) {
        modSpellCritChance[school] += delta;
    }
}
