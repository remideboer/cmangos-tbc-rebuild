package org.tbc.world.companion.role;

import org.tbc.world.companion.CompanionHealPolicy;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellInfo;

/**
 * How much a healer holds back its heals while an enemy is after it: every blow sets back a long cast, and a big heal
 * only binds the enemy more. docs/features/companion-healer-with-aggro.md
 *
 * <p>Changes when: a healer under attack may heal more, or less.
 */
public enum HealRestraint {
    NONE,
    /** Quick heals, and whatever helps someone who is about to die. */
    QUICK,
    /** It is running: it only stops for a friend who is about to die. */
    RUNNING;

    private static final int LONGEST_QUICK_MS = 2_000;

    boolean allows(SpellInfo heal, boolean forGroup, Unit friend, Unit healer) {
        return switch (this) {
            case NONE -> true;
            case QUICK -> CompanionHealPolicy.inDanger(friend) || quick(heal, forGroup);
            case RUNNING -> friend != healer && CompanionHealPolicy.inDanger(friend);
        };
    }

    static boolean quick(SpellInfo heal, boolean forGroup) {
        return !forGroup && heal.castTimeMs() <= LONGEST_QUICK_MS;
    }
}
