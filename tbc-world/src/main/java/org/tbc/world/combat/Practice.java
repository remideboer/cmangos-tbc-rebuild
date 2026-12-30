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
        Player student = from.holder();
        boolean defends = student == null || !teaches(victim);
        if (defends) {
            student = teaches(from) ? victim.holder() : null;
        }
        if (student == null || !student.skills.updateCombatSkills(defends, defends ? Unit.BASE_ATTACK : hand, roll)) {
            return null;
        }
        if (student != from && student != victim) {
            student.companionSavePending = true;
        }
        return student;
    }

    /** Neither a player, a companion nor a critter teaches anything. */
    static boolean teaches(Unit other) {
        return other instanceof Creature c && c.holder() == null && !c.isCritter();
    }
}
