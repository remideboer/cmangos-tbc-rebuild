package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_HEAL;
import static org.tbc.world.spell.SpellEngine.EFFECT_SCHOOL_DAMAGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_WEAPON_DAMAGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL;

/** School and weapon damage rolls plus direct heal (miss/crit paths stay on SpellEngine). */
final class CombatEffects {
    private CombatEffects() {}

    static void register(EffectTable t) {
        t.register(EFFECT_SCHOOL_DAMAGE, (e, caster, target, sp, now) -> e.applySchoolOrWeaponDamage(caster, target, sp));
        t.register(EFFECT_WEAPON_DAMAGE, (e, caster, target, sp, now) -> e.applySchoolOrWeaponDamage(caster, target, sp));
        t.register(EFFECT_WEAPON_DAMAGE_NOSCHOOL, (e, caster, target, sp, now) -> e.applySchoolOrWeaponDamage(caster, target, sp));
        t.register(EFFECT_HEAL, (e, caster, target, sp, now) -> e.applyHeal(caster, target, sp));
    }
}
