package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;

/**
 * Hunter's Mark: every shot that hits the marked target makes the mark a tenth stronger, up to four times what it began
 * with. From CMaNGOS HuntersMark::OnProc.
 */
final class HuntersMarks {
    private static final int HUNTER = 9;
    private static final long FLAG = 0x400L;
    private static final int STEPS = 10;
    private static final int LIMIT = 4;

    private HuntersMarks() {
    }

    static boolean is(SpellRules rules, int spell) {
        SpellRules.Row row = rules.of(spell);
        return row.family() == HUNTER && (row.familyFlags() & FLAG) != 0;
    }

    static void answer(SpellEngine e, Procs.Blow blow) {
        boolean hit = (blow.ex() & (ProcRules.HIT | ProcRules.CRIT)) != 0;
        if (!hit || (blow.takes() & (ProcRules.TAKE_SHOT | ProcRules.TAKE_RANGED_ABILITY)) == 0) {
            return;
        }
        Unit marked = blow.to();
        for (Unit.Aura aura : marked.auras) {
            if (is(e.rules, aura.spellId())) {
                for (SpellInfo held : List.copyOf(marked.applied.of(aura.spellId()))) {
                    if (held.aura() != AuraEngine.SPELL_AURA_MOD_STALKED) {
                        int began = marked.applied.began(held);
                        AuraModifiers.become(e, marked, held, Math.min(LIMIT * began,
                                TriggeredSpells.worth(held) + began / STEPS));
                    }
                }
            }
        }
    }
}
