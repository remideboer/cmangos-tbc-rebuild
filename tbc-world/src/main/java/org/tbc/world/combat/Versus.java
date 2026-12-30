package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * What a blow is worth against this victim and nobody else, on top of the sheet: attack power against a kind of
 * creature or a marked target, and what the victim changes about blows. From CMaNGOS Unit::MeleeDamageBonusDone and
 * MeleeDamageBonusTaken.
 */
public final class Versus {
    private static final int HUMANOID = 7;
    private static final int PHYSICAL = 1;
    private static final float POWER_PER_DAMAGE = 14f;

    private Versus() {
    }

    /** Unit::GetCreatureTypeMask. */
    public static int kind(Unit victim) {
        int type = victim instanceof Creature c ? c.creatureType : victim instanceof Player ? HUMANOID : 0;
        return type <= 0 ? 0 : 1 << type - 1;
    }

    /** Hunter's Mark, Expose Weakness, and weapons or elixirs against demons, beasts or the undead. */
    public static int power(Unit attacker, Unit victim, boolean ranged) {
        return ranged ? victim.damageTaken.rangedAttackPowerAttackerBonus() + attacker.damageDone.rangedAttackPowerVersusBonus(kind(victim))
                : victim.damageTaken.meleeAttackPowerAttackerBonus() + attacker.damageDone.meleeAttackPowerVersusBonus(kind(victim));
    }

    /** Monster Slaying and Crusade. */
    public static float multiplier(Unit attacker, Unit victim) {
        return (100 + attacker.damageDone.damageDoneVersusBonus(kind(victim))) / 100f;
    }

    /** Also what the attacker adds to every spell of this school: Shadowform, Avenging Wrath, Bestial Wrath. */
    public static float multiplier(Unit attacker, Unit victim, int schoolMask) {
        return multiplier(attacker, victim) * attacker.damageDone.damageDonePctMultiplier(schoolMask);
    }

    /** A swing: {@code damage} from the range on the sheet, before armor. */
    static int swing(Unit attacker, Unit victim, boolean offhand, int damage) {
        int hand = offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK;
        return blow(attacker, victim, false, attacker.holder() != null ? attacker.holder().weaponPower.weaponSeconds(hand, false)
                : attacker.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + hand) / 1000f, damage);
    }

    /** {@code seconds} is the speed of the weapon that attack power counts for; 0 for a blow without a weapon. */
    public static int blow(Unit attacker, Unit victim, boolean ranged, float seconds, int damage) {
        int flat = seconds <= 0f ? 0 : attacker.damageDone.damageDoneCreatureBonus(kind(victim))
                + (int) (power(attacker, victim, ranged) / POWER_PER_DAMAGE * seconds);
        // The sheet of a player already has both.
        flat += attacker instanceof Player || seconds <= 0f ? 0 : attacker.spellBaseDamageBonusDone(PHYSICAL);
        float percent = attacker instanceof Player ? multiplier(attacker, victim)
                : multiplier(attacker, victim, PHYSICAL);
        int done = (int) (Math.max(0, damage + flat) * percent);
        int taken = done + (ranged ? victim.damageTaken.rangedDamageTakenBonus() : victim.damageTaken.meleeDamageTakenBonus());
        return Math.max(0, Math.round(taken * (ranged ? victim.damageTaken.rangedDamageTakenPctMultiplier()
                : victim.damageTaken.meleeDamageTakenPctMultiplier())));
    }
}
