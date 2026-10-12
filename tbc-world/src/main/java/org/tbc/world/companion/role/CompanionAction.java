package org.tbc.world.companion.role;

import org.tbc.world.spell.SpellEngine;

/** Selected companion cast from a role strategy. */
public record CompanionAction(Kind kind, int spellId, SpellEngine.SpellInfo spell, long targetGuid) {
    public enum Kind {
        HEAL,
        DAMAGE
    }
}
