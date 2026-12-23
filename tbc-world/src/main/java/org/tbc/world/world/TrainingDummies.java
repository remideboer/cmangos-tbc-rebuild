package org.tbc.world.world;

import org.tbc.world.ai.EventAi;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

/** An unkillable creature is full again after a hit that would have killed it, or when nobody hits it any more. */
final class TrainingDummies {
    static final int QUIET_MS = 10_000;

    private TrainingDummies() {
    }

    static void tick(World world, GameMap m, Creature c, EventAi.SpellCast sink) {
        if (!c.unkillable || !c.inCombat) {
            return;
        }
        boolean quiet = c.auras.isEmpty() && world.nowMs() - c.lastHitMs > QUIET_MS;
        if (c.deathPrevented || quiet) {
            c.deathPrevented = false;
            world.enterEvadeMode(m, c, sink);
        }
    }
}
