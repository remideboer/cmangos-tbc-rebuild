package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

/**
 * A debuff whose ticks are worth what the blow behind it was worth, such as Ignite and Deep Wounds. A second one takes
 * the place of the first; Ignite carries what the first still had to do (Unit::AddSpellAuraHolder).
 */
final class RollingDamage {
    private static final int IGNITE = 12654;

    private RollingDamage() {
    }

    /** What the ticks that are still to come would do. */
    static int left(Unit victim, int spell, long nowMs) {
        for (Unit.Aura a : victim.auras) {
            if (spell == IGNITE && a.spellId() == spell && a.amplitudeMs() > 0 && a.expireAtMs() >= a.nextTickAtMs()
                    && !Procs.over(a, nowMs)) {
                return victim.applied.given(spell) * (int) ((a.expireAtMs() - a.nextTickAtMs()) / a.amplitudeMs() + 1);
            }
        }
        return 0;
    }

    /** Starts the ticks of {@code sp} anew. */
    static void put(Unit victim, SpellInfo sp, int carried, long nowMs) {
        for (int i = 0; i < victim.auras.size(); i++) {
            Unit.Aura a = victim.auras.get(i);
            if (a.spellId() == sp.id() && a.amplitudeMs() > 0) {
                int ticks = Math.max(1, a.durationMs() / a.amplitudeMs());
                victim.applied.give(sp.id(), TriggeredSpells.worth(sp) + carried / ticks);
                victim.auras.set(i, new Unit.Aura(a.spellId(), a.durationMs(), 1, a.mechanic(), a.expireAtMs(),
                        a.amplitudeMs(), nowMs + a.amplitudeMs(), a.casterGuid()));
            }
        }
    }
}
