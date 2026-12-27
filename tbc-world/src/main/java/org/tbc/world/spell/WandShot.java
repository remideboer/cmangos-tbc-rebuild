package org.tbc.world.spell;

import org.tbc.world.combat.CritRules;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.training.FreeEquipment;

/**
 * Shoot 5019 of a priest, mage or warlock: the damage and school of the wand, but it hits as a spell and armor does not
 * stop it. CMaNGOS Unit::GetCritChance takes the ranged crit chance for it, CalculateCritAmount that of a spell.
 */
public final class WandShot {
    public static final int SPELL_ID = 5019;

    private WandShot() {
    }

    /** The spell as the log shows it: in the school of the wand. */
    public static SpellInfo of(SpellInfo shoot, Player shooter) {
        return new SpellInfo(shoot.id(), shoot.effect(), shoot.aura(), shooter.ranged.school(), 0, shoot.minDmg(),
                shoot.maxDmg(), shoot.maxRange(), shoot.misc(), shoot.equippedItemClass());
    }

    public static MeleeAbility.Hit strike(SpellEngine e, Player shooter, Unit target, SpellInfo sp) {
        if (e.rules.immunity.whole(e, shooter, target, sp)) {
            return MeleeAbility.Hit.IMMUNE;
        }
        if (e.rules.resists.whole(e, shooter, target, sp)) {
            return MeleeAbility.Hit.RESIST;
        }
        int amount = Math.max(1, (int) shooter.ranged.damage(false, e.missRoll.getAsDouble()));
        double chance = shooter.getFloat(UpdateFields.PLAYER_RANGED_CRIT_PERCENTAGE)
                + CritRules.chance(target, CritRules.Blow.SPELL, sp.school());
        boolean crit = !FreeEquipment.untrained(shooter, Unit.RANGED_ATTACK) && e.missRoll.getAsDouble() * 100 < chance;
        if (crit) {
            amount = CritRules.damage(shooter, target, amount, 1.5f, CritRules.Blow.SPELL, sp.school());
        }
        int[] absorbed = {0};
        int dealt = DamageRage.taken(shooter, target, SchoolAbsorbs.deal(shooter, target, sp.school(), amount,
                e.rules.resists.part(e, shooter, target, sp, false), a -> absorbed[0] = a));
        Pushback.hit(e, shooter, target, dealt, sp.id());
        return new MeleeAbility.Hit(0, dealt, absorbed[0], 0, crit, e.rules.resists.last());
    }
}
