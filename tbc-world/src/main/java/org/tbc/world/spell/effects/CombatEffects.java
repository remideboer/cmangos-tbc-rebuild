package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_HEAL;
import static org.tbc.world.spell.SpellEngine.EFFECT_SCHOOL_DAMAGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_WEAPON_DAMAGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL;

import org.tbc.world.spell.DirectDamage;
import org.tbc.world.spell.DirectHeal;

/** School and weapon damage, and direct heals. */
final class CombatEffects {
    private CombatEffects() {}

    static void register(EffectTable t) {
        t.register(EFFECT_SCHOOL_DAMAGE, (e, caster, target, sp, now) -> DirectDamage.deal(e, caster, target, sp));
        t.register(EFFECT_WEAPON_DAMAGE, (e, caster, target, sp, now) -> DirectDamage.deal(e, caster, target, sp));
        t.register(EFFECT_WEAPON_DAMAGE_NOSCHOOL, (e, caster, target, sp, now) -> DirectDamage.deal(e, caster, target, sp));
        t.register(EFFECT_HEAL, (e, caster, target, sp, now) -> DirectHeal.heal(e, caster, target, sp));
    }
}
