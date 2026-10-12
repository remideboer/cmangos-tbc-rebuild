package org.tbc.world.companion.role;

import java.util.List;

/**
 * Tunables for a companion role — loaded from YAML under {@code content/companions/roles/}.
 * Thresholds that are ≤0 fall back to {@link org.tbc.world.companion.CompanionHealPolicy} constants.
 */
public record RoleProfile(
        CompanionRole role,
        float combatMinMissingPct,
        float healEfficiencyMin,
        float selfCriticalPct,
        boolean dpsWhenIdle,
        List<AbilityTag> damagePriority,
        List<AbilityTag> healPriority
) {
    public RoleProfile {
        damagePriority = damagePriority == null ? List.of() : List.copyOf(damagePriority);
        healPriority = healPriority == null ? List.of() : List.copyOf(healPriority);
    }

    public static RoleProfile defaults(CompanionRole role) {
        return switch (role) {
            case TANK -> new RoleProfile(CompanionRole.TANK, 0.15f, 0.50f, 0.40f, false,
                    List.of(AbilityTag.TAUNT, AbilityTag.THREAT, AbilityTag.WEAPON_DAMAGE,
                            AbilityTag.SCHOOL_DAMAGE, AbilityTag.PERIODIC_DAMAGE),
                    List.of(AbilityTag.HEAL));
            case HEALER -> new RoleProfile(CompanionRole.HEALER, 0.15f, 0.50f, 0.40f, true,
                    List.of(AbilityTag.SCHOOL_DAMAGE, AbilityTag.WEAPON_DAMAGE, AbilityTag.PERIODIC_DAMAGE),
                    List.of(AbilityTag.HEAL, AbilityTag.HOT));
            case DPS -> new RoleProfile(CompanionRole.DPS, 0.15f, 0.50f, 0.40f, true,
                    List.of(AbilityTag.PERIODIC_DAMAGE, AbilityTag.SCHOOL_DAMAGE, AbilityTag.WEAPON_DAMAGE),
                    List.of(AbilityTag.HEAL));
        };
    }
}
