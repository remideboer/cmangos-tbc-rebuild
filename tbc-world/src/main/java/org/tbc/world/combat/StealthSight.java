package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Unit::IsVisibleForOrDetect, for a creature that looks for somebody to attack and for a player near a creature that
 * sneaks.
 */
public final class StealthSight {
    private static final int STEALTH_UNIT = 0;
    private static final int BASE_DETECTION = 30;
    private static final int DETECTION_PER_LEVEL = 5;
    /** MAX_PLAYER_STEALTH_DETECT_RANGE. */
    private static final float PLAYER_SIGHT = 45f;
    private static final float YARDS_PER_POINT = 0.3f;

    private StealthSight() {
    }

    static boolean notices(Creature c, Unit target) {
        if (target.isFeigningDeath() || c.separatedFrom(target)) {
            return false;
        }
        return switch (target.concealment.visibility()) {
            case ON -> true;
            case GROUP_INVISIBILITY -> target.concealment.isVisibleTo(c);
            case GROUP_STEALTH -> target.inCombat || !c.stunnedOrConfused() && finds(c, target);
            case GROUP_NO_DETECT, OFF -> false;
        };
    }

    /** Never from behind, and from closer by the better the target hides. */
    private static boolean finds(Creature c, Unit target) {
        return MeleeReach.hasInArc(c, target, (float) Math.PI)
                && (c.concealment.hasDetectStealth() || c.distance3d(target) <= range(c, target));
    }

    /** The client of {@code viewer} may show the sneaking {@code hidden}. */
    public static boolean sees(Player viewer, Creature hidden, LineOfSight los) {
        if (hidden.inCombat) {
            return true;
        }
        float distance = (float) viewer.distance3d(hidden);
        boolean stunned = (viewer.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_STUNNED) != 0;
        if (!viewer.alive() || stunned || distance > PLAYER_SIGHT || !MeleeReach.hasInArc(viewer, hidden, (float) Math.PI)) {
            return false;
        }
        float found = Math.max(viewer.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH), range(viewer, hidden));
        return viewer.concealment.hasDetectStealth() || distance <= found && los.clear(viewer, hidden);
    }

    /** VisibilityData::GetStealthVisibilityDistance. */
    static float range(Unit c, Unit target) {
        int points = BASE_DETECTION + (c.level - 1) * DETECTION_PER_LEVEL + c.concealment.stealthDetectionStrength(STEALTH_UNIT)
                - target.concealment.stealthStrength(STEALTH_UNIT);
        return points * YARDS_PER_POINT;
    }
}
