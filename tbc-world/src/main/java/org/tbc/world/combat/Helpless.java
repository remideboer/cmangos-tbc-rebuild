package org.tbc.world.combat;

import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/** A unit that lost control of itself. CMaNGOS UNIT_STAT_CAN_NOT_REACT. */
public final class Helpless {
    private static final int OUT_OF_ACTION = Unit.UNIT_FLAG_STUNNED | Unit.UNIT_FLAG_CONFUSED;

    private Helpless() {
    }

    /**
     * Stunned, confused or feared. Fear is read from its auras: a companion that runs away at low health carries the
     * same flag, and keeps it after it was healed.
     */
    public static boolean is(Unit u) {
        return (flags(u) & OUT_OF_ACTION) != 0 || u.control.fearAuraCount() > 0;
    }

    /** Unit::AttackerStateUpdate: no blow lands from a unit in this state, and the swing is lost. */
    public static boolean cannotStrike(Unit u) {
        return !u.alive() || is(u) || (flags(u) & Unit.UNIT_FLAG_PACIFIED) != 0;
    }

    private static int flags(Unit u) {
        return u.getInt(UpdateFields.UNIT_FIELD_FLAGS);
    }
}
