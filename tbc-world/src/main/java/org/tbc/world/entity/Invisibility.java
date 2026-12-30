package org.tbc.world.entity;

/**
 * The kinds of invisibility a unit is under (Spell.dbc misc value 0 to 31) and how strong each is. Every kind has its
 * own way to see through it: Spectral Essence shows the dead of Caer Darrow and not a mage.
 */
final class Invisibility {
    private final int[] auras = new int[Concealment.INVISIBILITY_TYPE_MAX];
    private final int[] strength = new int[Concealment.INVISIBILITY_TYPE_MAX];

    /** A negative amount only weakens what hides the unit. */
    void change(int type, int amount, boolean apply) {
        if (type < 0 || type >= auras.length) {
            return;
        }
        strength[type] += apply ? amount : -amount;
        if (amount >= 0) {
            auras[type] = Math.max(0, auras[type] + (apply ? 1 : -1));
        }
    }

    private boolean under(int type) {
        return auras[type] > 0 && strength[type] >= 0;
    }

    /** Unit::IsVisibleForOrDetect: units under different kinds, or only one of them under any, are apart. */
    static boolean separates(Unit one, Unit other) {
        boolean any = false;
        for (int type = 0; type < Concealment.INVISIBILITY_TYPE_MAX; type++) {
            boolean first = one.invisibility.under(type);
            boolean second = other.invisibility.under(type);
            if (first && second || first && detects(other, one, type) || second && detects(one, other, type)) {
                return false;
            }
            any |= first || second;
        }
        return any;
    }

    private static boolean detects(Unit viewer, Unit hidden, int type) {
        return viewer.concealment.hasInvisibilityDetectMask(type)
                && hidden.invisibility.strength[type] <= viewer.concealment.invisibilityDetectValue(type);
    }
}
