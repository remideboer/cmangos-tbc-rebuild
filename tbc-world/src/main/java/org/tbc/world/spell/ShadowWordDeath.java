package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

import java.util.Set;
import java.util.function.IntSupplier;

/**
 * Priest.cpp ShadowWordDeath::OnHit: a second later the priest takes what the spell did, absorbed damage included,
 * unless the target died of it.
 */
public final class ShadowWordDeath {
    static final int BACKLASH = 32409;
    private static final Set<Integer> RANKS = Set.of(32379, 32996);

    /** Bonuses and a critical strike stay below this many times the damage of the row. */
    private static final int WORST = 3;

    private ShadowWordDeath() {
    }

    /** A companion keeps enough health to survive the answer, unless its owner tells it to cast. */
    public static boolean safe(Unit priest, SpellEngine.SpellInfo sp) {
        return !RANKS.contains(sp.id())
                || priest.health() * 2 >= priest.maxHealth() && priest.health() > sp.maxDmg() * WORST;
    }

    /** The {@code blow} of a companion, which gives its damage: the priest pays for what a shield took as well. */
    public static int paid(SpellEngine engine, Unit priest, Unit target, int spell, long nowMs, IntSupplier blow) {
        engine.lastAbsorb = 0;
        int damage = blow.getAsInt();
        landed(engine, priest, target, spell, damage + engine.lastAbsorb, nowMs);
        return damage;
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
