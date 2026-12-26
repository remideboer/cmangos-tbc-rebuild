package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;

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
        int school = victim.absorbSchoolDamage(schoolMask, damage);
        int absorbed = school + victim.absorbManaShieldDamage(schoolMask, damage - school);
        return victim instanceof Player p && p.deathWard != null && damage - absorbed >= p.health()
                ? absorbed + p.deathWard.applyAsInt(damage - absorbed) : absorbed;
    }

    /**
     * Consume absorb then apply remaining damage to health.
     *
     * @return dealt (after absorb)
     */
    public static int deal(Unit victim, int school, int damage, IntConsumer absorbed) {
        return deal(victim, school, damage, amount -> 0, absorbed);
    }

    /** {@code resisted} says what the victim resists of the damage, before its shields see it. */
    public static int deal(Unit victim, int school, int damage, IntUnaryOperator resisted, IntConsumer absorbed) {
        if (victim == null) {
            if (absorbed != null) {
                absorbed.accept(0);
            }
            return 0;
        }
        int mask = schoolMaskOrNormal(school);
        int scaled = Math.max(0, Math.round(damage * victim.damageTakenPctMultiplier(mask) * TalentAuras.cheating(victim)));
        scaled -= resisted.applyAsInt(scaled);
        int absorb = consume(victim, mask, scaled);
        if (absorbed != null) {
            absorbed.accept(absorb);
        }
        int afterAbsorb = Math.max(0, scaled - absorb);
        int afterFlat = victim.applySplitDamageFlat(mask, afterAbsorb);
        int dealt = victim.applySplitDamagePct(mask, afterFlat);
        victim.setHealth(victim.health() - dealt);
        return dealt;
    }
}
