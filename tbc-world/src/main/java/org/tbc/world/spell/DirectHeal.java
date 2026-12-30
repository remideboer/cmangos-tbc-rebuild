package org.tbc.world.spell;

import org.tbc.world.classless.CasterArmorPolicy;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.training.FreeEquipment;

/**
 * What one heal of a spell does: the amount with what the caster brings, whether it is critical, and landing it.
 *
 * <p>Changes when: something else counts for a heal that lands at once. A tick belongs in {@link PeriodicAuraTicks}.
 * <p>Works with: {@link SpellBonusScaling} (what healing power adds), {@link SpellTraits} (the chance of a critical
 * heal), {@link HealThreat} (lands the heal, and the threat for it).
 */
public final class DirectHeal {

    private DirectHeal() {
    }

    public static int heal(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        int heal = ItemUses.potion(e, caster, sp, SpellBonusScaling.healingAmount(e, caster, target, sp));
        float chance = e.rules.traits.chance(caster, sp);
        boolean critical = chance > 0f && e.missRoll.getAsDouble() * 100 < chance;
        if (critical) {
            heal += heal / 2;
        }
        if (caster instanceof Player cp) {
            heal = CasterArmorPolicy.scaleCasterAmount(cp, heal, sp, e.objectMgr());
        }
        e.rules.healThreat.land(caster, target, e.rules.area.scaled(FreeEquipment.spell(caster, sp, heal)), critical, sp);
        return 0;
    }
}
