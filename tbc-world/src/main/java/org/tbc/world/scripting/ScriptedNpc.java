package org.tbc.world.scripting;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.NpcScript;
import org.tbc.world.ai.RangedMode;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

/**
 * One creature and the script that listens to it.
 *
 * <p>Changes when: a script has to hear another event, or a creature with a script takes part in a fight in another
 * way.
 * <p>Works with: {@link ScriptHost} (calls the script for it), {@link ScriptSpec} (which events the script wants),
 * {@link ScriptedStance} (what the script changed about its fight), {@link ScriptTimers} and {@link ScriptTalk} (its
 * timers and conversations), {@link CreatureCasts} (does what the script asks).
 */
public final class ScriptedNpc implements NpcScript {
    final Creature creature;
    final ScriptSpec spec;
    final ScriptTimers timers = new ScriptTimers();
    final ScriptedStance stance = new ScriptedStance();
    final ScriptTalk talk = new ScriptTalk();
    private final ScriptHost host;
    private final ScriptProgram program;
    private CreatureCasts casts;
    /** Null when it walks up to its victim like any other NPC. */
    private RangedMode ranged;
    private Life life = new Life();
    /** The script was loaded in the middle of the fight. */
    private boolean joinsFight;
    /** Its script does not know yet that it is there for a new fight. */
    private boolean unprepared = true;
    /** On its way for {@code move_to}. */
    private boolean walking;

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
    public void home() {
        unprepared = true;
    }

    @Override
    public void respawned() {
        timers.clear();
        ranged = null;
        creature.motion.keepDistance(0f);
        walking = false;
        stance.forget(creature);
        life = new Life();
        unprepared = true;
    }

    @Override
    public void prepare() {
        if (unprepared) {
            unprepared = false;
            fire(ScriptEvents.RESET, null);
        }
        if (stance.takeLastStand(creature)) {
            fire(ScriptEvents.LAST_STAND, null);
        }
    }

    @Override
    public void signal(String name, Unit from) {
        prepare();
        fire(ScriptEvents.SIGNAL, null, name, ref(from));
    }

    @Override
    public boolean gossip(Player p) {
        if (!spec.hears(ScriptEvents.GOSSIP)) {
            return false;
        }
        prepare();
        talk.forget(p);
        fire(ScriptEvents.GOSSIP, null, ref(p));
        return talk.with(p);
    }

    @Override
    public boolean gossipSelect(Player p, int menu, int option) {
        if (!ScriptTalk.owns(menu)) {
            return false;
        }
        ScriptTalk.Option picked = talk.pick(p, menu, option);
        if (picked != null) {
            reach(null);
            host.call(this, () -> program.run(picked.run()));
        }
        if (!talk.with(p)) {
            ScriptTalk.sendClosed(p);
        }
        return true;
    }

    @Override
    public void questAccepted(Player p, int quest) {
        fire(ScriptEvents.QUEST_ACCEPT, null, ref(p), (long) quest);
    }

    @Override
    public void questRewarded(Player p, int quest) {
        fire(ScriptEvents.QUEST_REWARD, null, ref(p), (long) quest);
    }

    @Override
    public boolean busy() {
        return walking || timers.running();
    }

    @Override
    public void aggro(Unit enemy, EventAi.SpellCast cast) {
        prepare();
        joinsFight = false;
        fire(ScriptEvents.AGGRO, cast, ref(enemy));
    }

    @Override
    public void kill(Unit victim, EventAi.SpellCast cast) {
        fire(ScriptEvents.KILL, cast, ref(victim));
    }

    @Override
    public void death(Unit killer, EventAi.SpellCast cast) {
        stop(null);
        fire(ScriptEvents.DEATH, cast, ref(killer));
        life = new Life();
    }

    @Override
    public void evade(EventAi.SpellCast cast) {
        stop(null);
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
        if (walking && creature.motion.type() != MotionMaster.POINT) {
            walking = false;
            fire(ScriptEvents.ARRIVE, cast);
        }
        if (ranged != null && !stance.away()) {
            ranged.update(creature, host.unit(casts.map(), c.victim), casts);
        }
        timers.advance(diffMs, creature, function -> host.call(this, () -> program.run(function)));
    }

    /**
     * What the script started in this fight ends.
     *
     * @param victim whom it goes on fighting without this script, or null
     */
    void stop(Unit victim) {
        timers.clear();
        walking = false;
        if (stance.changed()) {
            reach(null);
            stance.end(creature, casts);
        }
        if (ranged != null) {
            ranged.set(creature, victim, RangedMode.NONE, 0);
            ranged = null;
        }
    }

    /**
     * From {@code yards} at most as long as {@code spells} work; without mana or silenced it walks up to its victim.
     *
     * @param close it also turns to blows when its victim stands beside it, until that one walks away
     */
    void fightFrom(Unit victim, int yards, List<Integer> spells, boolean close) {
        ranged = new RangedMode();
        spells.forEach(ranged::addMainSpell);
        ranged.set(creature, victim, close ? RangedMode.PROXIMITY : RangedMode.FULL_CASTER, yards);
    }

    boolean atRange() {
        return ranged != null && ranged.atRange();
    }

    void walkTo(float x, float y, float z) {
        casts.walkTo(creature, x, y, z);
        walking = true;
    }

    /** @return whether it began to cast */
    boolean cast(Unit victim, Unit target, int spell) {
        EventAi.CastResult result = casts.tryCast(creature, target, spell);
        if (ranged != null) {
            ranged.casted(creature, victim, spell, result);
        }
        return result == EventAi.CastResult.OK;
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
