package org.tbc.world.combat;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Whether a blow can reach: how far the arms of both sides go, whether a floor lies between them, and whether the
 * attacker faces the victim (CMaNGOS Unit::CanReachWithMeleeAttack, HasInArc).
 *
 * <p>Changes when: distance or facing in melee is worked out in another way.
 * <p>Works with: {@link Combat} (asks it before a swing), {@link MotionMaster} (sees a floor in between).
 */
public final class MeleeReach {
    /** Even the shortest arms reach this far. */
    public static final float ATTACK_DISTANCE = 5f;
    /** CMaNGOS CREATURE_Z_ATTACK_RANGE_MELEE. */
    public static final float CREATURE_Z_ATTACK_RANGE_MELEE = 3f;
    /** CMaNGOS UpdateMeleeAttackingState HasInArc(2π/3). */
    public static final float MELEE_FACING_ARC = (float) (2.0 * Math.PI / 3.0);
    /** CMaNGOS BASE_MELEERANGE_OFFSET */
    public static final float BASE_MELEERANGE_OFFSET = 1.33f;
    /** CMaNGOS MELEE_LEEWAY (8/3) when both units run. */
    public static final float MELEE_LEEWAY = 8.0f / 3.0f;

    /** CMaNGOS GetCombinedCombatReach(forMeleeRange=true). */
    public static float meleeRange(Unit attacker) {
        return meleeRange(attacker, null, false);
    }

    public static float meleeRange(Unit attacker, Unit victim) {
        return meleeRange(attacker, victim, false);
    }

    public static float meleeRange(Unit attacker, Unit victim, boolean movingLeeway) {
        float reach = attacker.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
        if (victim != null) {
            reach += victim.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
        }
        reach += BASE_MELEERANGE_OFFSET;
        if (reach < ATTACK_DISTANCE) {
            reach = ATTACK_DISTANCE;
        }
        if (movingLeeway) {
            reach += MELEE_LEEWAY;
        }
        return reach;
    }

    /**
     * CMaNGOS Unit::CanReachWithMeleeAttack: height counts for whoever a player controls, as it does in the client.
     * There it does not count for a creature at all, so that one strikes through a floor (D-101). Here no creature
     * strikes at who is a storey higher or lower. Equality hits so chase-stop can swing.
     */
    public static boolean canReachWithMeleeAttack(Unit attacker, Unit victim) {
        if (attacker == null || victim == null || !victim.alive()) {
            return false;
        }
        double away = attacker.playerControlled() ? attacker.distance3d(victim) : attacker.distance2d(victim);
        return away <= meleeRange(attacker, victim, meleeLeeway(attacker, victim))
                && !(attacker instanceof Creature c && !c.motion.onLevelWith(c, victim));
    }

    /** From {@code z}, {@code victim} is not further up or down than arms go; CMaNGOS uses it to give up a chase. */
    public static boolean withinHeight(Unit attacker, float z, Unit victim) {
        return Math.abs(z - victim.z) - attacker.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)
                - victim.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH) <= CREATURE_Z_ATTACK_RANGE_MELEE;
    }

    /** CMaNGOS UpdateMeleeAttackingState HasInArc — stacked targets count as facing. */
    public static boolean hasMeleeFacing(Unit attacker, Unit victim) {
        if (attacker == null || victim == null) {
            return false;
        }
        if (attacker.distance2d(victim) < 1e-4) {
            return true;
        }
        return hasInArc(attacker, victim, MELEE_FACING_ARC);
    }

    /** CMaNGOS WorldObject::HasInArc. */
    public static boolean hasInArc(Unit attacker, Unit victim, float arc) {
        if (attacker == null || victim == null) {
            return false;
        }
        if (attacker == victim) {
            return true;
        }
        arc = normalizeOrientation(arc);
        float angle = angleTo(attacker.x, attacker.y, victim.x, victim.y);
        angle -= attacker.o;
        angle = normalizeOrientation(angle);
        if (angle > Math.PI) {
            angle -= (float) (2.0 * Math.PI);
        }
        float half = arc / 2f;
        return angle >= -half && angle <= half;
    }

    public static float angleTo(float x, float y, float ox, float oy) {
        float ang = (float) Math.atan2(oy - y, ox - x);
        return ang >= 0 ? ang : (float) (2.0 * Math.PI + ang);
    }

    static float normalizeOrientation(float o) {
        double twoPi = Math.PI * 2.0;
        if (o < 0) {
            double mod = (-o) % twoPi;
            return (float) (-mod + twoPi);
        }
        return (float) (o % twoPi);
    }

    /** CMaNGOS CanReachWithMeleeAttack leeway: both moving and not walking. */
    public static boolean meleeLeeway(Unit a, Unit b) {
        return movingNotWalking(a) && movingNotWalking(b);
    }

    private static boolean movingNotWalking(Unit u) {
        if (u == null) {
            return false;
        }
        int f = u.movement.moveFlags;
        if ((f & org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_WALK_MODE) != 0) {
            return false;
        }
        int moving = org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_FORWARD
                | org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_BACKWARD
                | org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_STRAFE_LEFT
                | org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_STRAFE_RIGHT;
        return (f & moving) != 0;
    }

    private MeleeReach() {
    }
}
