package org.tbc.world.spell;

import org.tbc.world.entity.Player;

/** What Spell::CheckCast asks of the caster before it looks at a target or a price. */
final class CastReadiness {
    /** SpellDefines.h. */
    static final int SPELL_FAILED_CASTER_DEAD = 0x15;

    private CastReadiness() {
    }

    /** @return the SpellCastResult to refuse with, 0 when the caster may go on. */
    static int error(SpellEngine e, Player caster, SpellEngine.SpellInfo sp, int castCount, boolean fromItem, long nowMs) {
        int spell = sp.id();
        if (!(fromItem || spell == SpellEngine.LOGINEFFECT || caster.spells.contains(spell))) {
            return SpellEngine.SPELL_FAILED_NOT_KNOWN;
        }
        if (castCount != 0 && e.castBar.running(caster)) {
            return SpellCastBar.SPELL_FAILED_SPELL_IN_PROGRESS;
        }
        if (!e.rules.interrupts.ready(caster, sp, e.categories.category(spell), nowMs)
                || caster.cooldowns.hasGcd(SpellCooldowns.GCD_CATEGORY_NORMAL, nowMs) && sp.gcdMs() > 0) {
            return SpellEngine.SPELL_FAILED_NOT_READY;
        }
        return caster.alive() || e.rules.auraTargets.castableWhileDead(spell) ? 0 : SPELL_FAILED_CASTER_DEAD;
    }
}
