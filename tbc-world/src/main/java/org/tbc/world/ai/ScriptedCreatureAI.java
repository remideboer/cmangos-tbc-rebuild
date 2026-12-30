package org.tbc.world.ai;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.script.BossScript;

/** The brain of a boss whose {@link BossScript} casts a few spells at fixed intervals. */
public final class ScriptedCreatureAI implements UnitAI {
    private final BossScript script;

    public ScriptedCreatureAI(BossScript script) {
        this.script = script;
    }

    @Override
    public String aiName() {
        return "ScriptedAI";
    }

    @Override
    public void update(Creature c, Unit victim, int diffMs, EventAi.SpellCast cast, Runnable evade) {
        if (script == null || !c.inCombat) {
            return;
        }
        script.update(c, victim, diffMs, (cr, t, id) -> {
            if (cast != null) {
                cast.cast(cr, t, id);
            }
        });
    }
}
