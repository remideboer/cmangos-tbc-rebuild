package org.tbc.world.ai;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

/** A script from outside the server that listens to one creature, on top of its AI (docs/features/lua-scripts.md). */
public interface NpcScript {
    void aggro(Unit enemy, EventAi.SpellCast cast);

    void kill(Unit victim, EventAi.SpellCast cast);

    void death(Unit killer, EventAi.SpellCast cast);

    void evade(EventAi.SpellCast cast);

    void emote(Player from, int textEmote, EventAi.SpellCast cast);

    void spellHit(Unit caster, int spellId, EventAi.SpellCast cast);

    /** One step of a creature that can act: not stunned, not in fear. */
    void update(Creature c, int diffMs, EventAi.SpellCast cast);
}
