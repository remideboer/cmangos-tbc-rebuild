package org.tbc.world.spell;

import static org.tbc.world.spell.SpellEngine.EFFECT_SCHOOL_DAMAGE;

import org.tbc.world.classless.CasterArmorPolicy;
import org.tbc.world.combat.Armor;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.training.FreeEquipment;

/**
 * What one hit of a spell does: rolls the amount, adds what the caster and the talents bring, takes off armor,
 * resistance and absorption, and deals the rest.
 *
 * <p>Changes when: something else counts for the damage of a spell that hits at once. A tick belongs in
 * {@link PeriodicAuraTicks}.
 * <p>Works with: {@link SpellBonusScaling} (what spell power adds), {@link SpellTraits} (what auras and talents do to
 * the amount), {@link SpellResists} (the part that is resisted), {@link SchoolAbsorbs} (shields, and dealing the rest),
 * {@link Pushback} (the cast that the victim was busy with).
 */
public final class DirectDamage {

    private DirectDamage() {
    }

    public static int deal(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        Unit victim = SpellMagnets.selectVictim(sp, target);
        int dmg = Math.max(1, SpellMods.rolled(e, sp));
        dmg += (sp.effect() == EFFECT_SCHOOL_DAMAGE ? SpellBonusScaling.damageBonus(e, caster, victim, sp) + e.rules.shots.steady(e, caster, victim, sp) : 0) + e.combo.script(e, caster, target, sp, dmg);
        if (sp.effect() == EFFECT_SCHOOL_DAMAGE && caster instanceof Player cp) {
            dmg = CasterArmorPolicy.scaleCasterAmount(cp, dmg, sp, e.objectMgr());
        }
        dmg = e.rules.traits.damage(e, caster, victim, sp, FreeEquipment.spell(caster, sp, dmg));
        int dealt = DamageRage.taken(caster, victim, SchoolAbsorbs.deal(caster, victim, sp.school(), Armor.reduce(caster, victim, e.rules.area.scaled(dmg), sp.school()),
                e.rules.resists.part(e, caster, victim, sp, false), a -> e.lastAbsorb = a));
        Pushback.hit(e, caster, victim, dealt, sp.id());
        return dealt;
    }
}
