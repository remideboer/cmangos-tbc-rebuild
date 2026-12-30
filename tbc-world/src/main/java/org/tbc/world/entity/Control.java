package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * What keeps a unit from doing what it wants: roots, stuns, fear, silence and the like. Several auras can hold it at
 * once; it is free when the last one ends.
 *
 * <p>Changes when: a unit can be held in another way. Whether it is immune is in {@link Immunities}.
 */
public final class Control {
    private final Unit unit;

    Control(Unit unit) {
        this.unit = unit;
    }

    /** Active SPELL_AURA_MOD_ROOT holders — SetImmobilizedState stacking. */
    private int rootAuraCount;
    /** Active SPELL_AURA_MOD_STUN holders — HasAuraType stacking before SetStunned(false). */
    private int stunAuraCount;
    /** Active SPELL_AURA_MOD_FEAR holders — HasAuraType for PREVENTS_FLEEING. */
    private int fearAuraCount;

    /** Stacking SPELL_AURA_MOD_ROOT — CMaNGOS HasAuraType before SetImmobilizedState(false). */
    public int rootAuraCount() {
        return rootAuraCount;
    }

    /** @return true if unit was the first root (should SendMoveRoot true). */
    public boolean addRootAura() {
        rootAuraCount++;
        unit.rooted = true;
        return rootAuraCount == 1;
    }

    /** @return true if no MOD_ROOT remain (should SendMoveRoot false). */
    public boolean removeRootAura() {
        if (rootAuraCount > 0) {
            rootAuraCount--;
        }
        if (rootAuraCount == 0) {
            unit.rooted = false;
            return true;
        }
        return false;
    }

    /** Stacking SPELL_AURA_MOD_STUN — CMaNGOS HasAuraType before SetStunned(false). */
    public int stunAuraCount() {
        return stunAuraCount;
    }

    /** @return true if unit was the first stun. */
    public boolean addStunAura() {
        stunAuraCount++;
        return stunAuraCount == 1;
    }

    /** @return true if no MOD_STUN remain (should SetStunned(false) + maybe unroot). */
    public boolean removeStunAura() {
        if (stunAuraCount > 0) {
            stunAuraCount--;
        }
        return stunAuraCount == 0;
    }

    /** Stacking SPELL_AURA_MOD_FEAR — CMaNGOS HasAuraType for HandlePreventFleeing. */
    public int fearAuraCount() {
        return fearAuraCount;
    }

    public boolean addFearAura() {
        fearAuraCount++;
        return fearAuraCount == 1;
    }

    /** @return true if no MOD_FEAR remain. */
    public boolean removeFearAura() {
        if (fearAuraCount > 0) {
            fearAuraCount--;
        }
        return fearAuraCount == 0;
    }

    /** CMaNGOS Unit::SetStunned — ApplyModFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_STUNNED, apply). */
    public void setStunned(boolean apply) {
        int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        unit.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | Unit.UNIT_FLAG_STUNNED : flags & ~Unit.UNIT_FLAG_STUNNED);
    }

    /** CMaNGOS HandleAuraModSilence — SetFlag/RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_SILENCED). */
    public void setSilenced(boolean apply) {
        int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        unit.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | Unit.UNIT_FLAG_SILENCED : flags & ~Unit.UNIT_FLAG_SILENCED);
    }

    /** CMaNGOS HandleAuraModPacify — SetFlag/RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_PACIFIED). */
    public void setPacified(boolean apply) {
        int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        unit.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | Unit.UNIT_FLAG_PACIFIED : flags & ~Unit.UNIT_FLAG_PACIFIED);
    }

    /** CMaNGOS Unit::SetFleeing — SetFlag/RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_FLEEING). */
    public void setFleeing(boolean apply) {
        int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        unit.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | Unit.UNIT_FLAG_FLEEING : flags & ~Unit.UNIT_FLAG_FLEEING);
    }

    /** CMaNGOS Unit::SetConfused — SetFlag/RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_CONFUSED). */
    public void setConfused(boolean apply) {
        int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        unit.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | Unit.UNIT_FLAG_CONFUSED : flags & ~Unit.UNIT_FLAG_CONFUSED);
    }

    /** CMaNGOS HandleAuraModDisarm — ApplyModFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_DISARMED, apply). */
    public void setDisarmed(boolean apply) {
        int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        unit.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | Unit.UNIT_FLAG_DISARMED : flags & ~Unit.UNIT_FLAG_DISARMED);
    }

    /** CMaNGOS HandleModUnattackable — ApplyModFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_UNTARGETABLE, apply). */
    public void setUntargetable(boolean apply) {
        int flags = unit.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        unit.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | Unit.UNIT_FLAG_UNTARGETABLE : flags & ~Unit.UNIT_FLAG_UNTARGETABLE);
    }
}
