package org.tbc.world.combat;

import org.tbc.world.content.CombatRatings;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

/**
 * What the victim changes about a critical hit: Unit::GetCritTakenChance, and Unit::CalculateCritAmount for the damage.
 * One percent of resilience takes one percent off the chance and two off the damage, up to a quarter.
 */
public final class CritRules {
    /** SpellDmgClass of the blow. */
    public enum Blow {
        MELEE(CombatRatings.CR_CRIT_TAKEN_MELEE),
        RANGED(CombatRatings.CR_CRIT_TAKEN_RANGED),
        SPELL(CombatRatings.CR_CRIT_TAKEN_SPELL);

        private final int rating;

        Blow(int rating) {
            this.rating = rating;
        }
    }

    private static final float MAX_RESILIENCE_DAMAGE = 25f;

    private CritRules() {
    }

    /** Percent on top of the attacker's own chance. */
    public static float chance(Unit victim, Blow blow, int schoolMask) {
        int auras = switch (blow) {
            case MELEE -> victim.chances.attackerMeleeCritChanceBonus();
            case RANGED -> victim.chances.attackerRangedCritChanceBonus();
            case SPELL -> victim.chances.attackerSpellCritChanceBonus(schoolMask);
        };
        return auras + victim.chances.attackerSpellAndWeaponCritChanceBonus() - resilience(victim, blow);
    }

    /** {@code multiplier} is 2 for a weapon and 1.5 for a spell. Never less than the normal hit. */
    public static int damage(Unit attacker, Unit victim, int normal, float multiplier, Blow blow, int schoolMask) {
        int auras = switch (blow) {
            case MELEE -> victim.damageDone.attackerMeleeCritDamageBonus();
            case RANGED -> victim.damageDone.attackerRangedCritDamageBonus();
            case SPELL -> victim.damageDone.attackerSpellCritDamageBonus(schoolMask);
        };
        float taken = 100f + auras - Math.min(MAX_RESILIENCE_DAMAGE, 2f * resilience(victim, blow));
        int outgoing = (int) (normal * multiplier * (100f + attacker.damageDone.critDamageBonus()
                + attacker.chances.critPercentVersusBonus(Versus.kind(victim))) / 100f);
        return Math.max(normal, (int) (outgoing * taken / 100f));
    }

    /** Unit::GetResilienceRatingDamageReduction: a tick loses one percent for each percent of resilience. */
    public static int tick(Unit victim, int damage) {
        return damage - (int) (damage * Math.min(100f, resilience(victim, Blow.SPELL)) / 100f);
    }

    /** Percent of resilience against melee. */
    public static float meleeResilience(Unit victim) {
        return resilience(victim, Blow.MELEE);
    }

    private static float resilience(Unit victim, Blow blow) {
        Player holder = victim.holder();
        return holder == null ? 0f : holder.ratingBonus(blow.rating);
    }
}
