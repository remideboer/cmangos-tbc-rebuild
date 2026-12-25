package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/** Unit::ProcSkillsAndReactives: every blow, hit or miss, can raise the skill of the weapon and the defense of its target. */
public final class Practice {
    private DoubleSupplier roll = () -> ThreadLocalRandom.current().nextDouble();

    public void roll(DoubleSupplier roll) {
        this.roll = roll;
    }

    /** {@code hand}: the attack type of the ability. The player who learned from it, or null. */
    public Player ability(Unit from, Unit victim, int hand) {
        if (from instanceof Player p && teaches(victim)) {
            return p.updateCombatSkills(false, hand, roll) ? p : null;
        }
        return victim instanceof Player p && teaches(from) && p.updateCombatSkills(true, Unit.BASE_ATTACK, roll)
                ? p : null;
    }

    /** Neither a player nor a critter teaches anything. */
    static boolean teaches(Unit other) {
        return other instanceof Creature c && !c.isCritter();
    }
}
