package org.tbc.world.companion.role;

import java.util.Optional;

/** Pluggable companion AI role — swap implementations without growing CompanionBehavior. */
public interface CompanionRoleStrategy {
    CompanionRole role();

    /** Next heal cast, or empty to skip (regen / idle DPS). */
    Optional<CompanionAction> decideHeal(CompanionCombatContext ctx);

    /** Next hostile cast against prey, or empty to melee-only. */
    Optional<CompanionAction> decideDamage(CompanionCombatContext ctx);
}
