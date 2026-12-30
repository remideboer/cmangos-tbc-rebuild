package org.tbc.world.spell.effects;

import org.tbc.world.spell.SpellEngine.SpellInfo;

/** How much an effect does when nothing else counts for it. */
final class EffectAmount {

    private EffectAmount() {
    }

    /** CMaNGOS CalculateDamage: the middle of the range, never below 0. */
    static int of(SpellInfo sp) {
        return Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2);
    }
}
