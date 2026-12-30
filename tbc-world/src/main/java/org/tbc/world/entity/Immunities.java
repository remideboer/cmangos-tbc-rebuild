package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;

/**
 * What cannot touch a unit: effects, auras, schools of damage, dispels and mechanics such as stun or fear. Every aura
 * that gives an immunity counts for itself, so the immunity lasts until the last one ends.
 *
 * <p>Changes when: auras can make a unit immune to another kind of thing.
 */
public final class Immunities {
    private final Unit unit;

    Immunities(Unit unit) {
        this.unit = unit;
    }

    /** CMaNGOS m_spellImmune[IMMUNITY_EFFECT] types (SpellEffects). */
    private final java.util.ArrayList<Integer> effectImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_STATE] types (AuraType). */
    private final java.util.ArrayList<Integer> stateImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_SCHOOL] school masks. */
    private final java.util.ArrayList<Integer> schoolImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_DAMAGE] school masks. */
    private final java.util.ArrayList<Integer> damageImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_DISPEL] DispelType values. */
    private final java.util.ArrayList<Integer> dispelImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_MECHANIC] Mechanics. */
    private final java.util.ArrayList<Integer> mechanicImmunities = new java.util.ArrayList<>();
    /** SPELL_AURA_MECHANIC_IMMUNITY_MASK — misc bitmask of convertEnumToFlag(mechanic). */
    private final java.util.ArrayList<Integer> mechanicImmunityMasks = new java.util.ArrayList<>();
    private static final int MECHANIC_SHIELD = 19;
    private static final int MECHANIC_INVULNERABILITY = 25;

    /** CMaNGOS ApplySpellImmune(IMMUNITY_EFFECT, effect). */
    public void applyEffectImmunity(int effect, boolean apply) {
        if (effect == 0) {
            return;
        }
        if (apply) {
            effectImmunities.add(effect);
            return;
        }
        effectImmunities.remove((Integer) effect);
    }

    /** CMaNGOS IsImmuneToSpellEffect — m_spellImmune[IMMUNITY_EFFECT] contains effect. */
    public boolean isImmuneToEffect(int effect) {
        return effect != 0 && effectImmunities.contains(effect);
    }

    /** CMaNGOS ApplySpellImmune(IMMUNITY_STATE, auraType). */
    public void applyStateImmunity(int auraType, boolean apply) {
        if (auraType == 0) {
            return;
        }
        if (apply) {
            stateImmunities.add(auraType);
            return;
        }
        stateImmunities.remove((Integer) auraType);
    }

    /** CMaNGOS IsImmuneToSpellEffect — m_spellImmune[IMMUNITY_STATE] contains ApplyAuraName. */
    public boolean isImmuneToAura(int auraType) {
        return auraType != 0 && stateImmunities.contains(auraType);
    }

    /**
     * CMaNGOS ApplySpellImmune(IMMUNITY_SCHOOL) + SetFlag/RemoveFlag UNIT_FLAG_IMMUNE
     * when the last school-immunity aura drops.
     */
    public void applySchoolImmunity(int schoolMask, boolean apply) {
        if (schoolMask == 0) {
            return;
        }
        if (apply) {
            schoolImmunities.add(schoolMask);
            int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
            unit.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags | Unit.UNIT_FLAG_IMMUNE);
            return;
        }
        schoolImmunities.remove((Integer) schoolMask);
        if (schoolImmunities.isEmpty()) {
            int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
            unit.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags & ~Unit.UNIT_FLAG_IMMUNE);
        }
    }

    /** CMaNGOS IsImmuneToSchool — any stored mask overlaps schoolMask. */
    public boolean isImmuneToSchool(int schoolMask) {
        if (schoolMask == 0) {
            return false;
        }
        for (int mask : schoolImmunities) {
            if ((mask & schoolMask) != 0) {
                return true;
            }
        }
        return false;
    }

    /** CMaNGOS ApplySpellImmune(IMMUNITY_DAMAGE, schoolMask). */
    public void applyDamageImmunity(int schoolMask, boolean apply) {
        if (schoolMask == 0) {
            return;
        }
        if (apply) {
            damageImmunities.add(schoolMask);
            return;
        }
        damageImmunities.remove((Integer) schoolMask);
    }

    /** CMaNGOS IsImmuneToDamage — any stored mask overlaps schoolMask; immunity to a school covers its damage. */
    public boolean isImmuneToDamage(int schoolMask) {
        if (isImmuneToSchool(schoolMask)) {
            return true;
        }
        for (int mask : damageImmunities) {
            if ((mask & schoolMask) != 0) {
                return true;
            }
        }
        return false;
    }

    /** CMaNGOS ApplySpellDispelImmunity → ApplySpellImmune(IMMUNITY_DISPEL, type). */
    public void applyDispelImmunity(int dispelType, boolean apply) {
        if (dispelType == 0) {
            return;
        }
        if (apply) {
            dispelImmunities.add(dispelType);
            return;
        }
        dispelImmunities.remove((Integer) dispelType);
    }

    /** CMaNGOS IsImmuneToSpell — m_spellImmune[IMMUNITY_DISPEL] matches spell Dispel. */
    public boolean isImmuneToDispel(int dispelType) {
        return dispelType != 0 && dispelImmunities.contains(dispelType);
    }

    /** CMaNGOS ApplySpellImmune(IMMUNITY_MECHANIC, mechanic). */
    public void applyMechanicImmunity(int mechanic, boolean apply) {
        if (mechanic == 0) {
            return;
        }
        if (apply) {
            mechanicImmunities.add(mechanic);
        } else {
            mechanicImmunities.remove((Integer) mechanic);
        }
        // Aura::HandleModMechanicImmunity: Forbearance and Weakened Soul grey the buttons they refuse.
        int state = mechanic == MECHANIC_INVULNERABILITY ? AuraStates.AURA_STATE_FORBEARANCE
                : mechanic == MECHANIC_SHIELD ? AuraStates.AURA_STATE_WEAKENED_SOUL : 0;
        if (state != 0) {
            int bit = 1 << state - 1;
            int bits = unit.getInt(UpdateFields.UNIT_FIELD_AURASTATE) & ~bit;
            unit.setInt(UpdateFields.UNIT_FIELD_AURASTATE, mechanicImmunities.contains(mechanic) ? bits | bit : bits);
        }
    }

    /** CMaNGOS SPELL_AURA_MECHANIC_IMMUNITY_MASK apply/unapply. */
    public void applyMechanicImmunityMask(int mask, boolean apply) {
        if (mask == 0) {
            return;
        }
        if (apply) {
            mechanicImmunityMasks.add(mask);
            return;
        }
        mechanicImmunityMasks.remove((Integer) mask);
    }

    /**
     * CMaNGOS IsImmuneToSpell / spell effect — m_spellImmune[IMMUNITY_MECHANIC]
     * or MECHANIC_IMMUNITY_MASK & convertEnumToFlag(mechanic).
     */
    public boolean isImmuneToMechanic(int mechanic) {
        if (mechanic == 0) {
            return false;
        }
        if (mechanicImmunities.contains(mechanic)) {
            return true;
        }
        int flag = 1 << (mechanic - 1);
        for (int mask : mechanicImmunityMasks) {
            if ((mask & flag) != 0) {
                return true;
            }
        }
        return false;
    }
}
