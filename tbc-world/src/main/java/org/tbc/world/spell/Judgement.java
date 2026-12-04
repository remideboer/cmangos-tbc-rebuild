package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

import java.util.Map;

/**
 * CMaNGOS spell_judgement (20271). The seal's third effect names the judgement spell.
 * Rank-1 hero seal 20154 has that effect cleared in spell_template; 21084 still points at 20187.
 */
public final class Judgement {
    public static final int SPELL = 20271;
    /** Trainer template spell. CMaNGOS teaches this instead of 20271; the client shows a blank tip. */
    public static final int TRAINER_SPELL = 10321;

    /** Seal of Righteousness rank → Judgement of Righteousness, matching the YAML {@code $spell} tokens. */
    private static final Map<Integer, Integer> SEAL_TO_JUDGEMENT = Map.of(
            20154, 20187,
            21084, 20187,
            20287, 20280,
            20288, 20281,
            20289, 20282,
            20290, 20283,
            20291, 20284,
            20292, 20285,
            20293, 20286,
            27155, 27157);

    private Judgement() {}

    public static boolean isJudgement(int spellId) {
        return spellId == SPELL || spellId == TRAINER_SPELL;
    }

    /** Holy damage of the seal's judgement spell, or 0 when no Seal of Righteousness is up. */
    public static int apply(SpellEngine engine, Unit caster, Unit target) {
        if (engine == null || caster == null || target == null) {
            return 0;
        }
        int judged = 0;
        for (Unit.Aura aura : caster.auras) {
            int spell = SEAL_TO_JUDGEMENT.getOrDefault(aura.spellId(), 0);
            if (spell != 0) {
                judged = spell;
                break;
            }
        }
        if (judged == 0) {
            return 0;
        }
        SpellMeleeProcs.dropSeal(caster);
        SpellEngine.SpellInfo jor = engine.info(judged);
        if (jor == null || jor.effect() != SpellEngine.EFFECT_SCHOOL_DAMAGE) {
            return 0;
        }
        return engine.applySchoolOrWeaponDamage(caster, target, jor);
    }
}
