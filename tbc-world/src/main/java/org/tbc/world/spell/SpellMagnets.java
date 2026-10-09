package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

/**
 * SPELL_AURA_SPELL_MAGNET — CMaNGOS Unit::SelectMagnetTarget magic path.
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
}
