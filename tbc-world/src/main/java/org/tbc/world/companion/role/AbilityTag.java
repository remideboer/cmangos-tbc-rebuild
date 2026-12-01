package org.tbc.world.companion.role;

/** Capability tags derived from SpellInfo (no hard-coded spell ids). */
public enum AbilityTag {
    HEAL,
    HOT,
    SCHOOL_DAMAGE,
    WEAPON_DAMAGE,
    PERIODIC_DAMAGE,
    TAUNT,
    THREAT,
    /** Beneficial APPLY_AURA / party / friend / pet area aura. Not a heal and not a debuff. */
    BUFF
}
