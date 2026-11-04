package org.tbc.world.spell;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spells that cast through walls: Spell.dbc {@code AttributesEx2} IGNORE_LOS
 * (CMaNGOS {@code IsIgnoreLosSpellCast}). Loaded from {@code spell_template}; empty in-memory.
 */
public final class SpellLosRules {
    /** SharedDefines SPELL_ATTR_EX2_IGNORE_LINE_OF_SIGHT. */
    public static final int ATTR_EX2_IGNORE_LOS = 0x4;

    private static final Set<Integer> IGNORING = ConcurrentHashMap.newKeySet();

    private SpellLosRules() {}

    public static void put(int spellId, int attributesEx2) {
        if ((attributesEx2 & ATTR_EX2_IGNORE_LOS) != 0) {
            IGNORING.add(spellId);
        } else {
            IGNORING.remove(spellId);
        }
    }

    public static boolean ignoresLos(int spellId) {
        return IGNORING.contains(spellId);
    }

    public static void clear() {
        IGNORING.clear();
    }
}
