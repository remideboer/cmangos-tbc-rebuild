package org.tbc.world.companion.role;

/** Party role for companion AI — drives ability selection and heal/DPS priorities. */
public enum CompanionRole {
    TANK,
    HEALER,
    DPS;

    public static CompanionRole parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return DPS;
        }
        return switch (raw.trim().toUpperCase()) {
            case "TANK" -> TANK;
            case "HEALER", "HEAL" -> HEALER;
            default -> DPS;
        };
    }
}
