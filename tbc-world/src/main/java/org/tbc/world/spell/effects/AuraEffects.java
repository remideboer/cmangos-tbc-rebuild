package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_APPLY_AREA_AURA_ENEMY;
import static org.tbc.world.spell.SpellEngine.EFFECT_APPLY_AREA_AURA_FRIEND;
import static org.tbc.world.spell.SpellEngine.EFFECT_APPLY_AREA_AURA_OWNER;
import static org.tbc.world.spell.SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY;
import static org.tbc.world.spell.SpellEngine.EFFECT_APPLY_AREA_AURA_PET;
import static org.tbc.world.spell.SpellEngine.EFFECT_APPLY_AURA;

import org.tbc.world.spell.AuraLanding;

/**
 * Effects that put an aura on a unit, one by one or for an area.
 */
final class AuraEffects {
    private AuraEffects() {}

    static void register(EffectTable t) {
        EffectHandler apply = (e, caster, target, sp, now) -> AuraLanding.land(e, caster, target, sp, now);
        t.register(EFFECT_APPLY_AURA, apply);
        t.register(EFFECT_APPLY_AREA_AURA_PARTY, apply);
        t.register(EFFECT_APPLY_AREA_AURA_FRIEND, apply);
        t.register(EFFECT_APPLY_AREA_AURA_ENEMY, apply);
        t.register(EFFECT_APPLY_AREA_AURA_PET, apply);
        t.register(EFFECT_APPLY_AREA_AURA_OWNER, apply);
    }
}
