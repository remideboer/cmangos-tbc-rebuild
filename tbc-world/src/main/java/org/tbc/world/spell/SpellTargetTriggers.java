package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * CMaNGOS Spell::ProcSpellAuraTriggers — SPELL_AURA_ADD_TARGET_TRIGGER on successful hit.
 */
final class SpellTargetTriggers {
    private SpellTargetTriggers() {}

    static void proc(SpellEngine eng, Player caster, Unit target, SpellEngine.SpellInfo hitSpell) {
        if (eng == null || caster == null || target == null || !target.alive() || hitSpell == null) {
            return;
        }
        List<Unit.Aura> held = new ArrayList<>(caster.auras);
        for (Unit.Aura aura : held) {
            SpellEngine.SpellInfo auraSp = eng.info(aura.spellId());
            if (auraSp == null || auraSp.aura() != AuraEngine.SPELL_AURA_ADD_TARGET_TRIGGER) {
                continue;
            }
            int triggerId = eng.triggerSpellId(aura.spellId());
            if (triggerId == 0) {
                continue;
            }
            int chance = (auraSp.minDmg() + auraSp.maxDmg()) / 2;
            if (chance <= 0) {
                continue;
            }
            if (chance < 100 && ThreadLocalRandom.current().nextInt(100) >= chance) {
                continue;
            }
            SpellEngine.SpellInfo nested = eng.info(triggerId);
            if (nested != null && !eng.rules.resists.whole(eng, caster, target, nested)) {
                eng.apply(caster, target, nested);
            }
        }
    }
}
