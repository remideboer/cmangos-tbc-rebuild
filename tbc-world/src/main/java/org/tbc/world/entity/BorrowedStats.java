package org.tbc.world.entity;

import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

/**
 * Lets a companion and a totem count with what somebody else has. The talents, racial traits and gear of a companion
 * are on its character and the buffs on its body, so both count; a totem casts with the power of its shaman alone.
 *
 * <p>Changes when: another part of a character has to count for its companion or its totem, or it has to be added in
 * another way.
 * <p>Works with: {@link Creature} (whose character and whose totem it is), {@link Unit} (asks for the sums).
 */
final class BorrowedStats {
    private BorrowedStats() {
    }

    /** The character of a companion; null for anyone else, also for a player. */
    private static Player character(Unit unit) {
        return unit instanceof Creature body ? body.holder() : null;
    }

    static int plus(Unit unit, int own, ToIntFunction<Unit> of) {
        Player lender = character(unit);
        return lender == null ? own : own + of.applyAsInt(lender);
    }

    static float times(Unit unit, float own, ToDoubleFunction<Unit> of) {
        Player lender = character(unit);
        return lender == null ? own : own * (float) of.applyAsDouble(lender);
    }

    /** The strongest decrease of the two, for auras that do not add up. */
    static int least(Unit unit, int own, ToIntFunction<Unit> of) {
        Player lender = character(unit);
        return lender == null ? own : Math.min(own, of.applyAsInt(lender));
    }

    static int spellDamage(Creature body, int own, int schoolMask) {
        if (body.totemOf != null) {
            return body.totemOf.spellBaseDamageBonusDone(schoolMask);
        }
        // The weapon damage of a companion has the physical part of its gear already.
        int magic = schoolMask & ~1;
        return magic == 0 ? own : plus(body, own, character -> character.spellBaseDamageBonusDone(magic));
    }

    static int healing(Creature body, int own, int schoolMask) {
        return body.totemOf != null ? body.totemOf.spellBaseHealingBonusDone(schoolMask)
                : plus(body, own, character -> character.spellBaseHealingBonusDone(schoolMask));
    }

    static float healingFactor(Creature body, float own) {
        return body.totemOf != null ? body.totemOf.healingDonePctMultiplier()
                : times(body, own, Unit::healingDonePctMultiplier);
    }

    static float spellHit(Creature body, float own) {
        if (body.totemOf != null) {
            return body.totemOf.spellHitChance();
        }
        return own + (body.holder() == null ? 0f : body.holder().spellHitChance());
    }
}
