package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

/** CMaNGOS SpellBonusWithCoeffs for catalog-authored spell and AP scaling. */
final class SpellBonusScaling {
    private SpellBonusScaling() {}

    static int damageBonus(Unit caster, SpellEngine.SpellInfo spell) {
        if (caster == null) {
            return 0;
        }
        int benefit = caster.spellBaseDamageBonusDone(spell.school());
        int bonus = (int) (benefit * spell.bonusCoefficient() * levelPenalty(caster, spell));
        if (spell.attackPowerCoefficient() > 0f) {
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
