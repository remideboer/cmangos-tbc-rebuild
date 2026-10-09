package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

import java.util.function.IntConsumer;

/**
 * SPELL_AURA_SCHOOL_ABSORB absorb (CMaNGOS Unit::CalculateAbsorbAndResist school-absorb loop).
 */
public final class SchoolAbsorbs {
    private SchoolAbsorbs() {
    }

    /** SpellInfo.school 0 → SPELL_SCHOOL_MASK_NORMAL (1). */
    public static int schoolMaskOrNormal(int school) {
        return school != 0 ? school : 1;
    }

    /**
     * Absorb matching schoolMask shields on {@code victim}.
     *
     * @return total absorbed (≤ damage)
     */
    public static int consume(Unit victim, int schoolMask, int damage) {
        if (victim == null) {
            return 0;
        }
        return victim.absorbSchoolDamage(schoolMask, damage);
    }

    /**
     * Consume absorb then apply remaining damage to health.
     *
     * @return dealt (after absorb)
     */
    public static int deal(Unit victim, int school, int damage, IntConsumer absorbed) {
        if (victim == null) {
            if (absorbed != null) {
                absorbed.accept(0);
            }
            return 0;
        }
        int absorb = consume(victim, schoolMaskOrNormal(school), damage);
        if (absorbed != null) {
            absorbed.accept(absorb);
        }
        int dealt = Math.max(0, damage - absorb);
        victim.setHealth(victim.health() - dealt);
        return dealt;
    }
}
