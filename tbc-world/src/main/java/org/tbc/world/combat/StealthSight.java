package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;

/** Unit::IsVisibleForOrDetect, for a creature that looks for somebody to attack. */
final class StealthSight {
    private static final int STEALTH_UNIT = 0;
    private static final int BASE_DETECTION = 30;
    private static final int DETECTION_PER_LEVEL = 5;
    private static final float YARDS_PER_POINT = 0.3f;

    private StealthSight() {
    }

    static boolean notices(Creature c, Unit target) {
        if (target.isFeigningDeath()) {
            return false;
        }
        return switch (target.visibility()) {
            case ON -> true;
            case GROUP_STEALTH -> target.inCombat || !c.stunnedOrConfused() && finds(c, target);
            case GROUP_NO_DETECT, GROUP_INVISIBILITY, OFF -> false;
        };
    }

    /** Never from behind, and from closer by the better the target hides. */
    private static boolean finds(Creature c, Unit target) {
        return Combat.hasInArc(c, target, (float) Math.PI)
                && (c.hasDetectStealth() || c.distance3d(target) <= range(c, target));
    }

    /** VisibilityData::GetStealthVisibilityDistance. */
    static float range(Creature c, Unit target) {
        int points = BASE_DETECTION + (c.level - 1) * DETECTION_PER_LEVEL + c.stealthDetectionStrength(STEALTH_UNIT)
                - target.stealthStrength(STEALTH_UNIT);
        return points * YARDS_PER_POINT;
    }
}
