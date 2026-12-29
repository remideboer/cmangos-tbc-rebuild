package org.tbc.world.entity;

import java.util.ArrayList;
import java.util.List;

/** Auras that work on the regeneration of mana: Mage Armor, Innervate, Dreamstate. On a companion they are on its body. */
public final class ManaAuras {
    private record FromStat(int stat, int amount) {
    }

    private static final int STATS = 5;
    private int whileCasting;
    private final List<FromStat> fromStats = new ArrayList<>();

    /** SPELL_AURA_MOD_MANA_REGEN_INTERRUPT: percent of the regeneration of spirit that goes on while casting. */
    public void whileCasting(int percent, boolean apply) {
        whileCasting += apply ? percent : -percent;
    }

    public int whileCasting() {
        return whileCasting;
    }

    /** SPELL_AURA_MOD_MANA_REGEN_FROM_STAT: percent of a stat every five seconds. */
    public void fromStat(int stat, int amount, boolean apply) {
        if (amount == 0 || stat < 0 || stat >= STATS) {
            return;
        }
        FromStat row = new FromStat(stat, amount);
        if (apply) {
            fromStats.add(row);
        } else {
            fromStats.remove(row);
        }
    }

    float perSecond(Player p) {
        float sum = 0f;
        for (FromStat row : fromStats) {
            sum += p.statWorth(row.stat) * row.amount / 500.0f;
        }
        return sum;
    }
}
