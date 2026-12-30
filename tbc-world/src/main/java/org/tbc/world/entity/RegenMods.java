package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * What auras change about the health and power that a unit regains by itself, also in a fight.
 *
 * <p>Changes when: an aura can speed up, allow or stop regeneration in another way. For mana see {@link ManaAuras}.
 */
public final class RegenMods {
    /** SPELL_AURA_MOD_REGEN_DURING_COMBAT — GetTotalAuraModifier in RegenerateHealth. */
    private int regenDuringCombat;
    /** SPELL_AURA_MOD_HEALTH_REGEN_PERCENT — product (100+amount)/100 in RegenerateHealth. */
    private final java.util.ArrayList<Integer> healthRegenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT — flat in RegenerateHealth while in combat. */
    private int healthRegenInCombat;
    /** SPELL_AURA_INTERRUPT_REGEN holders — HasAuraType in Player::RegenerateAll. */
    private int interruptRegenCount;
    /** SPELL_AURA_MOD_POWER_REGEN_PERCENT — [powerType, amount] product (100+amount)/100. */
    private final java.util.ArrayList<int[]> powerRegenPctMods = new java.util.ArrayList<>();

    /** CMaNGOS SPELL_AURA_MOD_REGEN_DURING_COMBAT apply/unapply. */
    public void applyRegenDuringCombatMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        regenDuringCombat += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_REGEN_DURING_COMBAT). */
    public int regenDuringCombatBonus() {
        return regenDuringCombat;
    }

    /** CMaNGOS HasAuraType(SPELL_AURA_MOD_REGEN_DURING_COMBAT). */
    public boolean hasRegenDuringCombat() {
        return regenDuringCombat != 0;
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALTH_REGEN_PERCENT apply/unapply. */
    public void applyHealthRegenPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            healthRegenPctMods.add(amount);
            return;
        }
        healthRegenPctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS Player::RegenerateHealth OOC loop over SPELL_AURA_MOD_HEALTH_REGEN_PERCENT.
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float healthRegenPctMultiplier() {
        float mult = 1.0f;
        for (int amount : healthRegenPctMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT apply/unapply. */
    public void applyHealthRegenInCombatMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        healthRegenInCombat += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT). */
    public int healthRegenInCombatBonus() {
        return healthRegenInCombat;
    }

    /** CMaNGOS SPELL_AURA_INTERRUPT_REGEN apply/unapply. */
    public void applyInterruptRegen(boolean apply) {
        if (apply) {
            interruptRegenCount++;
            return;
        }
        if (interruptRegenCount > 0) {
            interruptRegenCount--;
        }
    }

    /** CMaNGOS HasAuraType(SPELL_AURA_INTERRUPT_REGEN). */
    public boolean interruptRegen() {
        return interruptRegenCount > 0;
    }

    /** CMaNGOS SPELL_AURA_MOD_POWER_REGEN_PERCENT apply/unapply (misc = Powers). */
    public void applyPowerRegenPctMod(int powerType, int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            powerRegenPctMods.add(new int[]{powerType, amount});
            return;
        }
        for (int i = 0; i < powerRegenPctMods.size(); i++) {
            int[] m = powerRegenPctMods.get(i);
            if (m[0] == powerType && m[1] == amount) {
                powerRegenPctMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS GetTotalAuraMultiplierByMiscValue(SPELL_AURA_MOD_POWER_REGEN_PERCENT, power).
     */
    public float powerRegenPctMultiplier(int powerType) {
        float mult = 1.0f;
        for (int[] m : powerRegenPctMods) {
            if (m[0] == powerType) {
                mult *= (100.0f + m[1]) / 100.0f;
            }
        }
        return mult;
    }
}
