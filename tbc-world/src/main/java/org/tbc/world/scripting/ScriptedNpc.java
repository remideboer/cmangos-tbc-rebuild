package org.tbc.world.scripting;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.NpcScript;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.world.CreatureCasts;

/** One creature and the script that listens to it. */
public final class ScriptedNpc implements NpcScript {
    final Creature creature;
    final ScriptSpec spec;
    final ScriptTimers timers = new ScriptTimers();
    private final ScriptHost host;
    private final ScriptProgram program;
    private CreatureCasts casts;
    private Life life = new Life();
    /** The script was loaded in the middle of the fight. */
    private boolean joinsFight;

    /** What the script knows as self: a new one, with empty data, for every life. */
    private static final class Life {
        Object self;
    }

    ScriptedNpc(ScriptHost host, ScriptProgram program, ScriptSpec spec, Creature creature) {
        this.host = host;
        this.program = program;
        this.spec = spec;
        this.creature = creature;
        this.joinsFight = creature.inCombat && creature.alive();
    }

    @Override
    public void aggro(Unit enemy, EventAi.SpellCast cast) {
        joinsFight = false;
        fire(ScriptEvents.AGGRO, cast, ref(enemy));
    }

    @Override
    public void kill(Unit victim, EventAi.SpellCast cast) {
        fire(ScriptEvents.KILL, cast, ref(victim));
    }

    @Override
    public void death(Unit killer, EventAi.SpellCast cast) {
        timers.clear();
        fire(ScriptEvents.DEATH, cast, ref(killer));
        life = new Life();
    }

    @Override
    public void evade(EventAi.SpellCast cast) {
        timers.clear();
        fire(ScriptEvents.EVADE, cast);
    }

    @Override
    public void emote(Player from, int textEmote, EventAi.SpellCast cast) {
        fire(ScriptEvents.EMOTE, cast, ref(from), (long) textEmote);
    }

    @Override
    public void spellHit(Unit caster, int spellId, EventAi.SpellCast cast) {
        fire(ScriptEvents.SPELL_HIT, cast, ref(caster), (long) spellId);
    }

    @Override
    public void update(Creature c, int diffMs, EventAi.SpellCast cast) {
        if (spec.off()) {
            host.release(c, cast);
            return;
        }
        reach(cast);
        if (joinsFight) {
            aggro(host.unit(casts.map(), c.victim), cast);
        }
        timers.advance(diffMs, function -> host.call(this, () -> program.run(function)));
    }

    private void fire(String event, EventAi.SpellCast cast, Object... args) {
        if (!spec.hears(event)) {
            return;
        }
        reach(cast);
        Life now = life;
        host.call(this, () -> {
            if (now.self == null) {
                now.self = program.open(this);
            }
            program.fire(spec, event, now.self, args);
            return null;
        });
    }

    private void reach(EventAi.SpellCast cast) {
        if (cast instanceof CreatureCasts reaching) {
            casts = reaching;
        } else if (casts == null) {
            casts = host.casts(creature);
        }
    }

    CreatureCasts casts() {
        return casts;
    }

    UnitRef ref(Unit unit) {
        return unit == null ? null : new UnitRef(this, unit.guid);
    }

    /** @return null when it is no longer on the map */
    Unit find(UnitRef ref) {
        return host.unit(casts.map(), ref.guid());
    }
}
