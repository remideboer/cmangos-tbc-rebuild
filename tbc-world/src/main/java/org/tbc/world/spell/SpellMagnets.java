package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

/**
 * CMaNGOS Unit::SelectMagnetTarget — magic (SPELL_MAGNET) and melee/ranged (ADD_CASTER_HIT_TRIGGER).
 */
final class SpellMagnets {
    private SpellMagnets() {
    }

    /**
     * If {@code victim} has a live magnet caster, consume one magnet and return that caster;
     * otherwise return {@code victim}.
     */
    static Unit redirectMagic(Unit victim) {
        if (victim == null) {
            return null;
        }
        Unit magnet = victim.takeSpellMagnet();
        return magnet != null ? magnet : victim;
    }

    /** Melee / physical school — ADD_CASTER_HIT_TRIGGER chance redirect. */
    static Unit redirectPhysical(Unit victim) {
        if (victim == null) {
            return null;
        }
        Unit magnet = victim.takeCasterHitTrigger();
        return magnet != null ? magnet : victim;
    }

    /** Pick damage victim for school/weapon effects (SelectMagnetTarget). */
    static Unit selectVictim(SpellEngine.SpellInfo sp, Unit target) {
        if (sp == null || target == null) {
            return target;
        }
        if (sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE && sp.school() != 0) {
            return redirectMagic(target);
        }
        if (sp.effect() == SpellEngine.EFFECT_WEAPON_DAMAGE
                || sp.effect() == SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL
                || (sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE && sp.school() == 0)) {
            return redirectPhysical(target);
        }
        return target;
    }
}
