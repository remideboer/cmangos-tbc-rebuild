package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_DUMMY;
import static org.tbc.world.spell.SpellEngine.EFFECT_SCRIPT;

import org.tbc.world.entity.Unit;
import org.tbc.world.script.ClassScripts;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.SpellEngine;

/** Effects 3 and 77 — dummy and script. Execute is the one scripted dummy. */
final class DummyEffects {

    private DummyEffects() {
    }

    static void register(EffectTable t) {
        t.register(EFFECT_DUMMY, DummyEffects::apply);
        t.register(EFFECT_SCRIPT, DummyEffects::apply);
    }

    private static int apply(SpellEngine engine, Unit caster, Unit target, SpellEngine.SpellInfo sp, long nowMs) {
        engine.catalogDummy(sp.effect());
        if (Judgement.isJudgement(sp.id())) {
            return Judgement.apply(engine, caster, target, nowMs);
        }
        if (sp.id() == ClassScripts.SPELL_EXECUTE) {
            ClassScripts.warriorExecute(100);
        }
        return 0;
    }
}
