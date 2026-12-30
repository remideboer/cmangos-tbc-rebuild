package org.tbc.world.spell.effects;

import org.tbc.world.spell.SpellInfo;

import static org.tbc.world.spell.SpellEngine.EFFECT_DUMMY;
import static org.tbc.world.spell.SpellEngine.EFFECT_SCRIPT;

import org.tbc.world.entity.Unit;
import org.tbc.world.spell.DummySpells;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.SpellEngine;

/** Effects 3 and 77 — dummy and script. The spells that do something live in {@link DummySpells}. */
final class DummyEffects {

    private DummyEffects() {
    }

    static void register(EffectTable t) {
        t.register(EFFECT_DUMMY, DummyEffects::apply);
        t.register(EFFECT_SCRIPT, DummyEffects::apply);
    }

    private static int apply(SpellEngine engine, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        engine.catalogDummy(sp.effect());
        if (Judgement.isJudgement(sp.id())) {
            return Judgement.apply(engine, caster, target, nowMs);
        }
        DummySpells.run(engine, caster, target, sp, nowMs);
        return 0;
    }
}
