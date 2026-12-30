package org.tbc.world.companion.role;

import org.tbc.world.spell.SpellInfo;

/** Capability tags derived from SpellInfo (no hard-coded spell ids). */
public enum AbilityTag {
    HEAL,
    HOT,
    SCHOOL_DAMAGE,
    WEAPON_DAMAGE,
    PERIODIC_DAMAGE,
    TAUNT,
    THREAT,
    /** Ends a cast: Kick, Counterspell, Earth Shock, and a silence. */
    INTERRUPT,
    /** Ends a cast because the enemy cannot act. */
    STUN,
    /** Only for an enemy at or below 20 percent: Execute, Hammer of Wrath. */
    ON_THE_WEAK,
    /** Beneficial APPLY_AURA / party / friend / pet area aura. Not a heal and not a debuff. */
    BUFF
}
