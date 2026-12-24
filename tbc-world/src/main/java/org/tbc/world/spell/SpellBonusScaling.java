package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

/** CMaNGOS SpellBonusWithCoeffs for catalog-authored spell and AP scaling. */
final class SpellBonusScaling {
    private SpellBonusScaling() {}

    static int damageBonus(Unit caster, SpellEngine.SpellInfo spell) {
        int benefit = caster == null ? 0 : caster.spellBaseDamageBonusDone(spell.school());
        return coefficientBonus(caster, spell, benefit, true);
    }

    /** Unit::SpellHealingBonusDone: the part of the healer. */
    static int healingDone(Unit caster, SpellEngine.SpellInfo spell, int base) {
        int bonus = coefficientBonus(caster, spell, caster.spellBaseHealingBonusDone(spell.school()), true);
        return Math.max(0, (int) ((base + bonus) * caster.healingDonePctMultiplier()));
    }

    static int healingAmount(Unit caster, Unit target, SpellEngine.SpellInfo spell) {
        int base = Math.max(1, (spell.minDmg() + spell.maxDmg()) / 2);
        int doneBenefit = caster == null ? 0 : caster.spellBaseHealingBonusDone(spell.school());
        int heal = base + coefficientBonus(caster, spell, doneBenefit, true);
        if (caster != null) {
            heal = (int) (heal * caster.healingDonePctMultiplier());
        }
        heal += coefficientBonus(caster, spell, target.healingTakenBonus(spell.school()), false);
        return Math.max(0, (int) (heal * target.healingTakenPctMultiplier()));
    }

    private static int coefficientBonus(Unit caster, SpellEngine.SpellInfo spell, int benefit, boolean includeAp) {
        if (caster == null) {
            return 0;
        }
        int bonus = (int) (benefit * spell.bonusCoefficient() * levelPenalty(caster, spell));
        if (includeAp && spell.attackPowerCoefficient() > 0f) {
            bonus += (int) (caster.totalAttackPowerValue() * spell.attackPowerCoefficient());
        }
        return bonus;
    }

    static float levelPenalty(Unit caster, SpellEngine.SpellInfo spell) {
        if (spell.spellLevel() <= 0 || spell.spellLevel() >= spell.maxLevel()) {
            return 1.0f;
        }
        float penalty = spell.spellLevel() < 20
                ? (20.0f - spell.spellLevel()) * 3.75f
                : 0.0f;
        float levelFactor = Math.min(1.0f, (spell.maxLevel() + 6.0f) / caster.level);
        return (100.0f - penalty) * levelFactor / 100.0f;
    }
}
