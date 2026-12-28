package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;

/**
 * CMaNGOS Unit::MeleeSpellHitResult: one roll for miss, resist, dodge, parry and full block of a melee ability. The crit is
 * a roll of its own, and an ability never glances or crushes. Results are SpellMissInfo values.
 */
public final class AbilityTable {
    public static final int LANDED = 0;
    public static final int MISS = 1;
    public static final int RESIST = 2;
    public static final int DODGE = 3;
    public static final int PARRY = 4;
    public static final int BLOCK = 5;
    public static final int EVADE = 6;
    public static final int IMMUNE = 7;

    /**
     * What the ability's own attributes allow the victim to do about it. {@code resist}: the chance, from 0 to 1, that
     * the victim resists its mechanic, such as a stun, or its kind, such as poison.
     */
    public record Defenses(boolean canMiss, boolean canDodge, boolean canParry, boolean canBlockFully, double resist) {
    }

    private AbilityTable() {
    }

    public static int roll(double roll, Unit attacker, Unit victim, boolean offhand, Defenses rules) {
        if (victim instanceof Creature c && (c.evading || c.evadeTimerMs > 0)) {
            return EVADE;
        }
        double edge = rules.canMiss() ? MeleeTable.abilityMissChance(attacker, victim, offhand) : 0;
        if (roll < edge) {
            return MISS;
        }
        edge += rules.resist();
        if (roll < edge) {
            return RESIST;
        }
        if (rules.canDodge() && Avoidance.dodges(attacker, victim)) {
            edge += MeleeTable.dodgeChance(attacker, victim, offhand);
            if (roll < edge) {
                return DODGE;
            }
        }
        if (rules.canParry() && Avoidance.parries(attacker, victim)) {
            edge += MeleeTable.parryChance(attacker, victim, offhand);
            if (roll < edge) {
                return PARRY;
            }
        }
        if (rules.canBlockFully() && Avoidance.blocks(attacker, victim)) {
            edge += MeleeTable.blockChance(attacker, victim);
            if (roll < edge) {
                return BLOCK;
            }
        }
        return LANDED;
    }

    /** A shot: nobody dodges or parries it. */
    public static int rollShot(double roll, Unit attacker, Unit victim, boolean canMiss, double resist) {
        if (victim instanceof Creature c && (c.evading || c.evadeTimerMs > 0)) {
            return EVADE;
        }
        double edge = canMiss ? MeleeTable.shotMissChance(attacker, victim) : 0;
        return roll < edge ? MISS : roll < edge + resist ? RESIST : LANDED;
    }

    public static double shotMissChance(Unit attacker, Unit victim) {
        return MeleeTable.shotMissChance(attacker, victim);
    }

    public static double critChance(Unit attacker, Unit victim, boolean offhand) {
        return MeleeTable.critChance(attacker, victim, offhand);
    }

    /** Chance of a partial block. Only players and companions carry a block value. */
    public static double partialBlockChance(Unit attacker, Unit victim) {
        return victim.holder() != null && Avoidance.blocks(attacker, victim)
                ? MeleeTable.blockChance(attacker, victim) : 0;
    }

    /** The SpellMissInfo of a next-swing ability that used the white table; 0 when it connected. */
    public static int missInfo(MeleeTable.Outcome outcome) {
        return switch (outcome) {
            case MISS -> MISS;
            case DODGE -> DODGE;
            case PARRY -> PARRY;
            case EVADE -> EVADE;
            case IMMUNE -> IMMUNE;
            default -> LANDED;
        };
    }
}
