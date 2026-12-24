package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

import java.util.Set;

/**
 * Priest.cpp ShadowWordDeath::OnHit: a second later the priest takes what the spell did, absorbed damage included,
 * unless the target died of it.
 */
final class ShadowWordDeath {
    static final int BACKLASH = 32409;
    private static final Set<Integer> RANKS = Set.of(32379, 32996);

    private ShadowWordDeath() {
    }

    static void landed(SpellEngine engine, Unit priest, Unit target, int spell, int damage, long nowMs) {
        SpellEngine.SpellInfo backlash = RANKS.contains(spell) ? engine.info(BACKLASH) : null;
        if (backlash == null || damage <= 0 || !target.alive()) {
            return;
        }
        engine.apply(priest, priest, backlash, nowMs);
        priest.applied.give(BACKLASH, damage);
    }
}
