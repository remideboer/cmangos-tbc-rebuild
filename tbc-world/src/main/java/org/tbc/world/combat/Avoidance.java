package org.tbc.world.combat;

import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Who can dodge, parry or block a blow at this moment. CMaNGOS Unit::CanDodgeInCombat, CanParryInCombat and
 * CanBlockInCombat: nobody parries or blocks what comes from behind. A creature does dodge it, a player does not, and a
 * companion stands for a player. Whoever is stunned, flees or casts does none of it.
 */
final class Avoidance {
    private static final int CANNOT_REACT = Unit.UNIT_FLAG_STUNNED | Unit.UNIT_FLAG_CONFUSED | Unit.UNIT_FLAG_FLEEING;
    private static final float HALF_CIRCLE = (float) Math.PI;

    private Avoidance() {
    }

    static boolean dodges(Unit attacker, Unit victim) {
        return reacts(victim) && (victim.holder() == null || front(attacker, victim));
    }

    static boolean parries(Unit attacker, Unit victim) {
        return reacts(victim) && (flags(victim) & Unit.UNIT_FLAG_DISARMED) == 0 && front(attacker, victim);
    }

    static boolean blocks(Unit attacker, Unit victim) {
        return reacts(victim) && front(attacker, victim);
    }

    private static boolean reacts(Unit victim) {
        return (flags(victim) & CANNOT_REACT) == 0 && !victim.busyCasting();
    }

    /** WorldObject::IsFacingTargetsFront. */
    private static boolean front(Unit attacker, Unit victim) {
        return MeleeReach.hasInArc(victim, attacker, HALF_CIRCLE) && MeleeReach.hasInArc(attacker, victim, HALF_CIRCLE);
    }

    private static int flags(Unit victim) {
        return victim.getInt(UpdateFields.UNIT_FIELD_FLAGS);
    }
}
