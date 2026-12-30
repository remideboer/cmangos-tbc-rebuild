package org.tbc.world.spell;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spells that go through walls (Spell.dbc {@code AttributesEx2} IGNORE_LOS; CMaNGOS {@code IsIgnoreLosSpellCast}).
 * Comes from {@code spell_template}; empty without a database.
 */
public final class SpellLosRules {
    /** SharedDefines SPELL_ATTR_EX2_IGNORE_LINE_OF_SIGHT. */
    public static final int ATTR_EX2_IGNORE_LOS = 0x4;

    /** IsIgnoreLosSpell: Blackfathom's shrine, Magic Wings, the Green and Arcane Beams, a cannon; their target stands inside an object. */
    private static final Set<Integer> INTO_AN_OBJECT =
            Set.of(8733, 8735, 24742, 31628, 31630, 31631, 36795, 40639, 42867);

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
        return IGNORING.contains(spellId) || INTO_AN_OBJECT.contains(spellId);
    }

    public static void clear() {
        IGNORING.clear();
    }
}
