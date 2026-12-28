package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

/** What a cast or a shot of a player must see (Spell::CheckCast and CheckRange, SPELL_FAILED_LINE_OF_SIGHT). */
public final class CastSight {
    public static final int SPELL_FAILED_LINE_OF_SIGHT = 0x2C;
    /** SpellRange.dbc 13, anywhere: such a spell needs no sight (IsIgnoreLosSpellCast). */
    private static final float ANYWHERE = 50000f;

    /** The vmaps; without them everything is in sight. */
    public interface Eyes {
        /** WorldObject::IsWithinLOSInMap: only a building is in the way. */
        boolean unit(Unit from, Unit to);

        /** WorldObject::IsWithinLOS to a spot on the ground: a tree or a crate too. */
        boolean ground(Unit from, float x, float y, float z);
    }

    public Eyes eyes = new Eyes() {
        @Override
        public boolean unit(Unit from, Unit to) {
            return true;
        }

        @Override
        public boolean ground(Unit from, float x, float y, float z) {
            return true;
        }
    };

    /** 0 when the spell may go ahead. {@code target} counts only when the client aimed at it. */
    int castError(Unit caster, Unit target, SpellEngine.SpellInfo sp, SpellCastTargets targets) {
        if (SpellLosRules.ignoresLos(sp.id())) {
            return 0;
        }
        boolean aimed = target != caster && target.guid == targets.unitGuid && sp.maxRange() < ANYWHERE;
        boolean seen = !aimed || eyes.unit(caster, target);
        if (targets.mask == SpellCastTargets.DEST_LOCATION) {
            seen = eyes.ground(caster, targets.destX, targets.destY, targets.destZ);
        }
        return seen ? 0 : SPELL_FAILED_LINE_OF_SIGHT;
    }

    /** Auto Shot and Shoot. */
    public boolean shot(Unit from, Unit target) {
        return eyes.unit(from, target);
    }
}
