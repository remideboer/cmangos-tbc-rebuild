package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

/**
 * Who catches a spell or blow that was meant for another, such as a Grounding Totem (CMaNGOS
 * Unit::SelectMagnetTarget).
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
        Unit magnet = victim.answers.takeSpellMagnet();
        return magnet != null ? magnet : victim;
    }

    /** Melee / physical school — ADD_CASTER_HIT_TRIGGER chance redirect. */
    static Unit redirectPhysical(Unit victim) {
        if (victim == null) {
            return null;
        }
        Unit magnet = victim.answers.takeCasterHitTrigger();
        return magnet != null ? magnet : victim;
    }

    /** Pick damage victim for school/weapon effects (SelectMagnetTarget). */
    static Unit selectVictim(SpellInfo sp, Unit target) {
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
