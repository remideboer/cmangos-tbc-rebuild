package org.tbc.world.ai;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;

/** The brain of a creature that follows rows of the database. The work is done by {@link EventAi}. */
public final class EventCreatureAI implements UnitAI {
    @Override
    public String aiName() {
        return "EventAI";
    }

    @Override
    public void update(Creature c, Unit victim, int diffMs, EventAi.SpellCast cast, Runnable evade) {
        if (c.eventAi != null) {
            c.eventAi.update(c, victim, diffMs, cast, evade);
        }
    }
}
