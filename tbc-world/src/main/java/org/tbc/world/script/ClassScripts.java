package org.tbc.world.script;

import java.util.Set;

/**
 * The spells of a few classes that do more than their row in Spell.dbc says: Execute, and the silence when Unstable
 * Affliction is dispelled. spec/05-domain/class-spell-scripts.md
 */
public final class ClassScripts {
    public static final int SPELL_EXECUTE = 5308;
    public static final int SPELL_EXECUTE_DAMAGE = 20647;
    public static final int SPELL_UNSTABLE_AFFLICTION = 30108;
    public static final int SPELL_UA_SILENCE = 31117;

    private static final Set<Integer> EXECUTE_RANKS = Set.of(5308, 20658, 20660, 20661, 20662, 25234, 25236);

    public static boolean isExecute(int spellId) {
        return EXECUTE_RANKS.contains(spellId);
    }

    /** {@code rage} is the bar after the cost, in tenths; {@code multiplier} is the rank's DmgMultiplier1. */
    public static int executeDamage(int base, int rage, float multiplier) {
        return base + (int) (Math.max(0, rage) * multiplier);
    }

    public static int unstableAfflictionDispel() {
        return SPELL_UA_SILENCE;
    }

    public static String key(int spellId) {
        return switch (spellId) {
            case SPELL_EXECUTE -> "spell_warrior_execute";
            case SPELL_EXECUTE_DAMAGE -> "spell_warrior_execute_damage";
            case SPELL_UNSTABLE_AFFLICTION -> "spell_unstable_affliction";
            default -> null;
        };
    }
}
