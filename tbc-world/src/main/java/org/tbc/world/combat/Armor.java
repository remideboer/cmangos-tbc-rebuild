package org.tbc.world.combat;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/** How much of a physical blow the armor of the victim takes away. CMaNGOS Unit::CalcArmorReducedDamage. */
public final class Armor {
    private static final int SCHOOL_MASK_NORMAL = 1;
    private static final float MAX_REDUCTION = 0.75f;

    private Armor() {
    }

    /** What is left of a physical hit. A hit that lands does at least 1. */
    public static int reduce(Unit attacker, Unit victim, int damage) {
        if (attacker == null || victim == null || damage <= 0) {
            return damage;
        }
        // Armor penetration is a negative number on the attacker.
        Player holder = attacker.holder();
        int ignored = holder == null ? 0 : holder.getInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_PHYSICAL_RESISTANCE);
        float armor = Math.max(0, victim.getInt(UpdateFields.UNIT_FIELD_RESISTANCES) + ignored);
        float level = attacker.level;
        if (level > 59) {
            level += 4.5f * (level - 59);
        }
        float x = 0.1f * armor / (8.5f * level + 40);
        float reduction = Math.min(x / (1f + x), MAX_REDUCTION);
        return Math.max(1, (int) (damage - damage * reduction));
    }

    /** Armor counts for a school mask that contains physical; 0 is an unset school and means physical. */
    public static int reduce(Unit attacker, Unit victim, int damage, int schoolMask) {
        return schoolMask == 0 || (schoolMask & SCHOOL_MASK_NORMAL) != 0 ? reduce(attacker, victim, damage) : damage;
    }
}
