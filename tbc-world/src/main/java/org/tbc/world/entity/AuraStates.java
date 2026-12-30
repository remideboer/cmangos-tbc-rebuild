package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

import java.util.HashMap;
import java.util.Map;

/**
 * The states that make a spell usable on a unit or by it, such as less than a fifth of its health, or Forbearance.
 *
 * <p>Changes when: a spell can ask for another state.
 */
public final class AuraStates {
    private final Unit unit;

    AuraStates(Unit unit) {
        this.unit = unit;
    }

    /** SpellAuraDefines.h AuraState. State n is bit n-1 of UNIT_FIELD_AURASTATE; the client greys spells by it. */
    public static final int AURA_STATE_HEALTHLESS_20_PERCENT = 2;
    public static final int AURA_STATE_HEALTHLESS_35_PERCENT = 13;
    public static final int AURA_STATE_FORBEARANCE = 17;
    public static final int AURA_STATE_WEAKENED_SOUL = 18;
    /** The auras that Conflagrate, Swiftmend and Envenom need, with the AuraState each one gives. */
    public final Map<Integer, Integer> statesByAura = new HashMap<>();

    public boolean hasAuraState(int state) {
        return (unit.getInt(UpdateFields.UNIT_FIELD_AURASTATE) & (1 << (state - 1))) != 0;
    }

    /** Unit::Update: under 20% (Execute, Hammer of Wrath) and under 35%. A corpse has neither. */
    void refreshHealthAuraStates() {
        int hp = unit.health();
        int bits = unit.getInt(UpdateFields.UNIT_FIELD_AURASTATE);
        int low20 = 1 << (AURA_STATE_HEALTHLESS_20_PERCENT - 1);
        int low35 = 1 << (AURA_STATE_HEALTHLESS_35_PERCENT - 1);
        bits = hp > 0 && hp < unit.maxHealth() * 0.20f ? bits | low20 : bits & ~low20;
        bits = hp > 0 && hp < unit.maxHealth() * 0.35f ? bits | low35 : bits & ~low35;
        unit.setInt(UpdateFields.UNIT_FIELD_AURASTATE, bits);
    }
}
