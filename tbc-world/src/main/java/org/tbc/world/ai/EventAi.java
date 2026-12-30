package org.tbc.world.ai;

import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellLosRules;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * The behaviour of one creature by the rows of the database: when something happens or a time is up, it casts, speaks,
 * flees or changes its phase. Most creatures with a will of their own are made this way.
 * spec/05-domain/eventai-catalog.md
 *
 * <p>Changes when: a new kind of event, condition or action of the table creature_ai_scripts has to work.
 * <p>Works with: {@link EventAiStore} (the rows), {@link NpcEvents} (tells what happened), {@code CreatureCasts} and
 * {@code EventAiCommands} (carry out what it decides), {@link RangedMode} (keeps a caster at a distance).
 */
public final class EventAi {
    public static final int EVENT_UPDATE_TIME = 500;
    public static final int MAX_ACTIONS = 3;
    public static final int MAX_PHASE = 32;
    private static final int MAX_EVENT_DEPTH = 4;
    private static final int BEHIND = 0;
    private static final int FACING_RANGE = 5;

    public static final int EVENT_TIMER_IN_COMBAT = 0;
    public static final int EVENT_TIMER_OOC = 1;
    public static final int EVENT_HP = 2;
    public static final int EVENT_MANA = 3;
    public static final int EVENT_AGGRO = 4;
    public static final int EVENT_KILL = 5;
    public static final int EVENT_DEATH = 6;
    public static final int EVENT_EVADE = 7;
    public static final int EVENT_SPELLHIT = 8;
    public static final int EVENT_RANGE = 9;
    public static final int EVENT_OOC_LOS = 10;
    public static final int EVENT_SPAWNED = 11;
    public static final int EVENT_TARGET_HP = 12;
    /** The victim casts or channels a spell. */
    public static final int EVENT_TARGET_CASTING = 13;
    public static final int EVENT_FRIENDLY_HP = 14;
    /** A friend in the fight that is held, slowed or helpless. */
    public static final int EVENT_FRIENDLY_IS_CC = 15;
    public static final int EVENT_FRIENDLY_MISSING_BUFF = 16;
    /** Param1 entry, param2 and 3 repeat time: a creature it summoned is there. */
    public static final int EVENT_SUMMONED_UNIT = 17;
    public static final int EVENT_TARGET_MANA = 18;
    public static final int EVENT_REACHED_HOME = 21;
    /** EVENT_T_RECEIVE_EMOTE: param1 = text emote of a player at this creature, param2 = condition. */
    public static final int EVENT_RECEIVE_EMOTE = 22;
    public static final int EVENT_AURA = 23;
    public static final int EVENT_TARGET_AURA = 24;
    /** Param1 entry, param2 and 3 repeat time: a creature it summoned died. */
    public static final int EVENT_SUMMONED_JUST_DIED = 25;
    public static final int EVENT_MISSING_AURA = 27;
    public static final int EVENT_TARGET_MISSING_AURA = 28;
    public static final int EVENT_TIMER_GENERIC = 29;
    /** EVENT_T_RECEIVE_AI_EVENT: param1 = AIEventType, param2 = entry of the sender or 0. */
    public static final int EVENT_RECEIVE_AI_EVENT = 30;
    /** Anyone it hates between param1 and param2 yards away. */
    public static final int EVENT_SELECT_ATTACKING_TARGET = 32;
    /** In melee range behind (param1 0) or in front of (1) its victim. */
    public static final int EVENT_FACING_TARGET = 33;
    /** Its spell landed on somebody. */
    public static final int EVENT_SPELLHIT_TARGET = 34;
    public static final int EVENT_TARGET_NOT_REACHABLE = 36;
    /** It cast this spell. */
    public static final int EVENT_SPELL_CAST = 37;

    public static final int ACTION_NONE = 0;
    public static final int ACTION_TEXT = 1;
    public static final int ACTION_SET_FACTION = 2;
    /** Param1 creature entry, or param2 display id; neither = its own look again. */
    public static final int ACTION_MORPH = 3;
    public static final int ACTION_SOUND = 4;
    public static final int ACTION_EMOTE = 5;
    public static final int ACTION_RANDOM_SOUND = 9;
    public static final int ACTION_RANDOM_EMOTE = 10;
    public static final int ACTION_CAST = 11;
    /** 0 = runs along its path from now on, 1 = walks. The settings for the chase do not occur in the database. */
    public static final int ACTION_SET_WALK = 58;
    /** 1 = nailed to the ground, 0 = free again. */
    public static final int ACTION_SET_IMMOBILIZED = 61;
    /** 0 = its formation walks on without it, 1 = it joins again. */
    public static final int ACTION_SET_FOLLOW = 64;
    /** Param1 entry, param2 whom it attacks (0 = nobody), param3 lifetime in ms outside a fight. */
    public static final int ACTION_SPAWN = 12;
    public static final int ACTION_THREAT_SINGLE = 13;
    public static final int ACTION_THREAT_ALL_PCT = 14;
    /** Param1 quest, param2 target. */
    public static final int ACTION_QUEST_EVENT = 15;
    public static final int ACTION_SET_UNIT_FIELD = 17;
    public static final int ACTION_SET_UNIT_FLAG = 18;
    public static final int ACTION_REMOVE_UNIT_FLAG = 19;
    /** ACTION_T_AUTO_ATTACK: param1 0 = no melee swings, anything else = swings again. */
    public static final int ACTION_AUTO_ATTACK = 20;
    public static final int ACTION_SET_REACT_STATE = 50;
    public static final int ACTION_COMBAT_MOVEMENT = 21;
    public static final int ACTION_SET_PHASE = 22;
    public static final int ACTION_INC_PHASE = 23;
    public static final int ACTION_EVADE = 24;
    /** ACTION_T_FLEE_FOR_ASSIST. */
    public static final int ACTION_FLEE = 25;
    /** Param1 target, param2 spell. */
    public static final int ACTION_REMOVE_AURAS = 28;
    public static final int ACTION_RANDOM_PHASE = 30;
    public static final int ACTION_RANDOM_PHASE_RANGE = 31;
    /** Quest credit for param1, as if that creature was killed. */
    public static final int ACTION_KILLED_MONSTER = 33;
    /** As {@link #ACTION_SPAWN}, at the place and for the lifetime of row param3 of creature_ai_summons. */
    public static final int ACTION_SUMMON_ID = 32;
    public static final int ACTION_UPDATE_TEMPLATE = 36;
    public static final int ACTION_DIE = 37;
    public static final int ACTION_ZONE_COMBAT_PULSE = 38;
    public static final int ACTION_CALL_FOR_HELP = 39;
    public static final int ACTION_SET_SHEATH = 40;
    /** Param1 ms until the creature is gone. */
    public static final int ACTION_FORCE_DESPAWN = 41;
    /** Param1 0-off/1-on: damage leaves the creature at 1 health. */
    public static final int ACTION_SET_DEATH_PREVENTION = 42;
    /** As ACTION_MORPH, for what it rides; neither = off its mount. */
    public static final int ACTION_MOUNT = 43;
    public static final int ACTION_THROW_AI_EVENT = 45;
    public static final int ACTION_SET_STAND_STATE = 47;
    public static final int ACTION_CHANGE_MOVEMENT = 48;
    public static final int ACTION_PAUSE_WAYPOINTS = 51;
    public static final int ACTION_INTERRUPT_SPELL = 52;
    public static final int ACTION_START_RELAY_SCRIPT = 53;
    /** ACTION_T_TEXT_NEW: param1 = text, param2 = target, param3 = template of texts instead. */
    public static final int ACTION_TEXT_NEW = 54;
    public static final int ACTION_ATTACK_START = 55;
    /** Param1 entry, 0 = every creature it summoned. */
    public static final int ACTION_DESPAWN_GUARDIANS = 56;
    public static final int ACTION_SET_RANGED_MODE = 57;
    /** Param1 target, param2 1 = back to how it stood. */
    public static final int ACTION_SET_FACING = 59;

    public static final int TARGET_SELF = 0;
    public static final int TARGET_HOSTILE = 1;
    public static final int TARGET_HOSTILE_SECOND_AGGRO = 2;
    public static final int TARGET_HOSTILE_LAST_AGGRO = 3;
    public static final int TARGET_HOSTILE_RANDOM = 4;
    public static final int TARGET_HOSTILE_RANDOM_NOT_TOP = 5;
    public static final int TARGET_INVOKER = 6;
    /** The player behind a pet, else the invoker itself. */
    public static final int TARGET_INVOKER_OWNER = 7;
    public static final int TARGET_HOSTILE_RANDOM_PLAYER = 8;
    public static final int TARGET_HOSTILE_RANDOM_NOT_TOP_PLAYER = 9;
    /** Who sent the AI event of EVENT_RECEIVE_AI_EVENT. */
    public static final int TARGET_EVENT_SENDER = 10;
    /** Who summoned it. */
    public static final int TARGET_SPAWNER = 11;
    /** Who the event is about: the friend of EVENT_FRIENDLY_HP. */
    public static final int TARGET_EVENT_SPECIFIC = 12;
    /** The player who claimed it. */
    public static final int TARGET_PLAYER_INVOKER = 13;
    public static final int TARGET_PLAYER_TAPPED = 14;
    /** No explicit target: the spell itself decides. */
    public static final int TARGET_NONE = 15;
    public static final int TARGET_HOSTILE_RANDOM_MANA = 16;
    /** Somebody must be there, but the spell itself decides whom it reaches. */
    public static final int TARGET_NEAREST_AOE = 17;
    public static final int TARGET_HOSTILE_FARTHEST = 18;

    /** CMaNGOS CAST_TRIGGERED: skips Spell::CheckCast, so no line-of-sight gate. */
    public static final int CAST_TRIGGERED = 2;
    public static final int CAST_FORCE_CAST = 4;
    public static final int CAST_FORCE_TARGET_SELF = 16;
    public static final int CAST_AURA_NOT_PRESENT = 32;
    public static final int CAST_MAIN_SPELL = 256;

    public static final int EFLAG_REPEATABLE = 1;
    public static final int EFLAG_RANDOM_ACTION = 32;
    public static final int EFLAG_DEBUG_ONLY = 128;
    public static final int EFLAG_RANGED_MODE_ONLY = 256;
    public static final int EFLAG_MELEE_MODE_ONLY = 512;
    public static final int EFLAG_COMBAT_ACTION = 1024;

    public static final SpellCast NOOP = (c, t, id) -> {};

    public record Action(int type, int param1, int param2, int param3) {
        public static Action none() {
            return new Action(ACTION_NONE, 0, 0, 0);
        }

        public static Action cast(int spellId, int target) {
            return new Action(ACTION_CAST, spellId, target, 0);
        }

        public static Action setPhase(int phase) {
            return new Action(ACTION_SET_PHASE, phase, 0, 0);
        }

        public static Action incPhase(int step) {
            return new Action(ACTION_INC_PHASE, step, 0, 0);
        }

        public static Action evade() {
            return new Action(ACTION_EVADE, 0, 0, 0);
        }

        public static Action setFaction(int factionId) {
            return new Action(ACTION_SET_FACTION, factionId, 0, 0);
        }

        public static Action threatSingle(int threat, int target, boolean direct) {
            return new Action(ACTION_THREAT_SINGLE, threat, target, direct ? 1 : 0);
        }

        public static Action threatAllPct(int percent) {
            return new Action(ACTION_THREAT_ALL_PCT, percent, 0, 0);
        }

        public static Action setUnitFlag(int flags) {
            return new Action(ACTION_SET_UNIT_FLAG, flags, TARGET_SELF, 0);
        }

        public static Action removeUnitFlag(int flags) {
            return new Action(ACTION_REMOVE_UNIT_FLAG, flags, TARGET_SELF, 0);
        }

        public static Action randomPhase(int a, int b, int c) {
            return new Action(ACTION_RANDOM_PHASE, a, b, c);
        }

        public static Action randomPhaseRange(int min, int max) {
            return new Action(ACTION_RANDOM_PHASE_RANGE, min, max, 0);
        }

        public static Action die() {
            return new Action(ACTION_DIE, 0, 0, 0);
        }

        public static Action cast(int spellId, int target, int castFlags) {
            return new Action(ACTION_CAST, spellId, target, castFlags);
        }
    }

    /** One creature_ai_scripts row. */
    public record Script(
            int eventType,
            int inversePhaseMask,
            int chance,
            int flags,
            int param1,
            int param2,
            int param3,
            int param4,
            int param5,
            int param6,
            Action a1,
            Action a2,
            Action a3) {
        public Script(int eventType, int inversePhaseMask, int chance, int flags,
                int param1, int param2, int param3, int param4,
                Action a1, Action a2, Action a3) {
            this(eventType, inversePhaseMask, chance, flags, param1, param2, param3, param4, 0, 0, a1, a2, a3);
        }

        public Action action(int i) {
            if (i <= 0) {
                return a1;
            }
            if (i == 1) {
                return a2;
            }
            return a3;
        }

        public static Script aggroCast(int spellId) {
            return new Script(EVENT_AGGRO, 0, 100, 0, 0, 0, 0, 0,
                    Action.cast(spellId, TARGET_SELF), Action.none(), Action.none());
        }

        /** EVENT_T_SPAWNED → ACTION_T_CAST (e.g. Permanent Feign Death 29266). */
        public static Script spawnedCast(int spellId, int castFlags) {
            return new Script(EVENT_SPAWNED, 0, 100, 0, 0, 0, 0, 0,
                    Action.cast(spellId, TARGET_SELF, castFlags), Action.none(), Action.none());
        }

        public static Script timerInCombat(int initMin, int repeatMin, int spellId, int target) {
            return new Script(EVENT_TIMER_IN_COMBAT, 0, 100, EFLAG_REPEATABLE,
                    initMin, initMin, repeatMin, repeatMin,
                    Action.cast(spellId, target), Action.none(), Action.none());
        }

        public static Script timerOoc(int initMin, int repeatMin, int spellId, int target) {
            return new Script(EVENT_TIMER_OOC, 0, 100, EFLAG_REPEATABLE,
                    initMin, initMin, repeatMin, repeatMin,
                    Action.cast(spellId, target), Action.none(), Action.none());
        }

        public static Script timerGeneric(int initMin, int repeatMin, int spellId, int target) {
            return new Script(EVENT_TIMER_GENERIC, 0, 100, EFLAG_REPEATABLE,
                    initMin, initMin, repeatMin, repeatMin,
                    Action.cast(spellId, target), Action.none(), Action.none());
        }
    }

    private static final class Holder {
        final Script script;
        boolean enabled = true;
        int timer;

        Holder(Script script) {
            this.script = script;
        }
    }

    private final IntSupplier urand;
    private final List<Holder> holders = new ArrayList<>();
    private boolean inCombat;
    private int phase;
    private int spawnFaction = -1;
    private int eventUpdateTime = EVENT_UPDATE_TIME;
    private int eventDiff;
    private boolean hasOocLos;
    /** Set while an AI event is handled. */
    private Unit eventSender;
    /** Set while an event with a target of its own is handled. */
    private Unit eventTarget;
    private final RangedMode ranged = new RangedMode();
    private int eventDepth;
    /** Caster→target sight for ACTION_T_CAST (Spell::CheckCast LINE_OF_SIGHT). Null = no vmaps. */
    private BiPredicate<Creature, Unit> castLos;
    /** ACTION_DIE: world sets the decay timer and broadcasts MonsterMoveStop. */
    private Consumer<Creature> killed;

    public EventAi() {
        this(() -> ThreadLocalRandom.current().nextInt());
    }

    public EventAi(IntSupplier urand) {
        this.urand = urand == null ? () -> ThreadLocalRandom.current().nextInt() : urand;
    }

    /** Bind the map's vmap sight so non-triggered casts stop at walls. */
    public void lineOfSight(BiPredicate<Creature, Unit> los) {
        this.castLos = los;
    }

    /** World binds this so ACTION_DIE uses the same death path as a killing blow. */
    public void whenKilled(Consumer<Creature> hook) {
        this.killed = hook;
    }

    /** One script action, the same path {@link #update} uses. */
    public boolean apply(Action a, Creature c) {
        return processAction(a, c, null, null, NOOP, () -> {});
    }

    public void load(List<Script> scripts) {
        holders.clear();
        ranged.clear();
        hasOocLos = false;
        if (scripts == null) {
            return;
        }
        for (Script s : scripts) {
            if (s == null || (s.flags() & EFLAG_DEBUG_ONLY) != 0) {
                continue;
            }
            Holder h = new Holder(s);
            h.timer = initialTimer(s);
            holders.add(h);
            for (int i = 0; i < MAX_ACTIONS; i++) {
                Action a = s.action(i);
                if (a.type() == ACTION_CAST && (a.param3() & CAST_MAIN_SPELL) != 0) {
                    ranged.addMainSpell(a.param1());
                }
            }
            if (s.eventType() == EVENT_OOC_LOS) {
                hasOocLos = true;
            }
        }
    }

    public boolean hasOocLos() {
        return hasOocLos;
    }

    /** CreatureEventAI::JustRespawned: every script line counts again. */
    public void onSpawned(Creature c, SpellCast cast) {
        rememberFaction(c);
        inCombat = false;
        phase = 0;
        for (Holder h : holders) {
            rearm(h);
        }
        ranged.reset(c);
        if (c != null) {
            c.react = Creature.REACT_AGGRESSIVE;
            c.immobilized = false;
            c.staysBehind = false;
        }
        processImmediate(EVENT_SPAWNED, c, null, null, cast, null);
    }

    public void onAggro(Creature c, Unit victim, SpellCast cast) {
        rememberFaction(c);
        inCombat = true;
        for (Holder h : holders) {
            if (h.script.eventType() == EVENT_TIMER_IN_COMBAT || h.script.eventType() == EVENT_AGGRO) {
                rearm(h);
            } else if (looksAround(h.script.eventType())) {
                h.enabled = true;
                h.timer = between(h.script.param3(), h.script.param4());
            }
        }
        processImmediate(EVENT_AGGRO, c, victim, victim, cast, null);
    }

    /** The events that search for a target of their own; their first turn comes one repeat time after the pull. */
    private static boolean looksAround(int type) {
        return type == EVENT_FRIENDLY_HP || type == EVENT_FRIENDLY_IS_CC || type == EVENT_FRIENDLY_MISSING_BUFF
                || type == EVENT_SELECT_ATTACKING_TARGET;
    }

    /** These rows replace those of a creature in the middle of a fight. */
    public void continueFight() {
        inCombat = true;
    }

    /** CreatureEventAI::JustDied: the phase still decides which death lines run, and is over after them. */
    public void onDeath(Creature c, Unit killer, SpellCast cast) {
        rearmAfterFight();
        processImmediate(EVENT_DEATH, c, killer, killer, cast, null);
        inCombat = false;
        phase = 0;
    }

    /** CreatureEventAI::Reset: what ran once in a fight may run in the next. Death counts once per life. */
    private void rearmAfterFight() {
        for (Holder h : holders) {
            int type = h.script.eventType();
            if (type != EVENT_TIMER_IN_COMBAT && type != EVENT_TIMER_GENERIC && type != EVENT_AGGRO
                    && type != EVENT_DEATH) {
                rearm(h);
            }
        }
    }

    private void rearm(Holder h) {
        h.enabled = true;
        h.timer = initialTimer(h.script);
    }

    public void onKill(Creature c, Unit victim, SpellCast cast) {
        rememberFaction(c);
        for (Holder h : holders) {
            if (!h.enabled || h.script.eventType() != EVENT_KILL || h.timer > 0) {
                continue;
            }
            if (h.script.param3() == 1 && !(victim instanceof Player)) {
                continue;
            }
            processEvent(h, c, victim, victim, cast, null);
        }
    }

    /** CreatureEventAI::SpellHit. A script that answers with a spell on itself ends after a few rounds. */
    public void onSpellHit(Creature c, Unit caster, int spellId, int school, SpellCast cast) {
        if (eventDepth >= MAX_EVENT_DEPTH) {
            return;
        }
        eventDepth++;
        rememberFaction(c);
        for (Holder h : holders) {
            if (!h.enabled || h.script.eventType() != EVENT_SPELLHIT || h.timer > 0) {
                continue;
            }
            if (h.script.param1() != 0 && h.script.param1() != spellId) {
                continue;
            }
            if (h.script.param2() != 0 && (school & h.script.param2()) == 0) {
                continue;
            }
            processEvent(h, c, caster, caster, cast, null);
        }
        eventDepth--;
    }

    /** CreatureEventAI::JustSummoned and SummonedCreatureJustDied. */
    public void onSummon(boolean died, Creature c, Unit victim, Creature summoned, SpellCast cast) {
        rememberFaction(c);
        int type = died ? EVENT_SUMMONED_JUST_DIED : EVENT_SUMMONED_UNIT;
        for (Holder h : holders) {
            if (h.enabled && h.timer == 0 && h.script.eventType() == type && h.script.param1() == summoned.entry) {
                processEvent(h, c, victim, summoned, cast, null);
            }
        }
    }

    /** CreatureEventAI::ReceiveEmote. */
    public void onEmote(Creature c, Unit victim, Player from, int textEmote, SpellCast cast) {
        onSignal(EVENT_RECEIVE_EMOTE, textEmote, c, victim, from, cast);
    }

    /** CreatureEventAI::OnSpellCast. */
    public void onSpellCast(Creature c, Unit target, int spellId, SpellCast cast) {
        onSignal(EVENT_SPELL_CAST, spellId, c, target, target, cast);
    }

    /** Rows of one event type whose param1 is {@code id}. A row that causes its own event ends after a few rounds. */
    private void onSignal(int type, int id, Creature c, Unit victim, Unit invoker, SpellCast cast) {
        if (eventDepth >= MAX_EVENT_DEPTH) {
            return;
        }
        eventDepth++;
        rememberFaction(c);
        for (Holder h : holders) {
            if (h.enabled && h.script.eventType() == type && h.script.param1() == id) {
                processEvent(h, c, victim, invoker, cast, null);
            }
        }
        eventDepth--;
    }

    /** CreatureEventAI::SpellHitTarget. */
    public void onSpellHitTarget(Creature c, Unit target, int spellId, int school, SpellCast cast) {
        if (eventDepth >= MAX_EVENT_DEPTH) {
            return;
        }
        eventDepth++;
        for (Holder h : holders) {
            Script s = h.script;
            if (h.enabled && h.timer == 0 && s.eventType() == EVENT_SPELLHIT_TARGET
                    && (s.param1() == 0 || s.param1() == spellId) && (s.param2() & school) != 0) {
                processEvent(h, c, target, target, cast, null);
            }
        }
        eventDepth--;
    }

    /** CreatureEventAI::ReceiveAIEvent. An event that sends itself on ends after a few rounds. */
    public void onAiEvent(Creature c, int type, Unit sender, Unit invoker, SpellCast cast) {
        if (eventDepth >= MAX_EVENT_DEPTH) {
            return;
        }
        rememberFaction(c);
        Unit before = eventSender;
        eventSender = sender;
        eventDepth++;
        for (Holder h : holders) {
            Script s = h.script;
            if (h.enabled && s.eventType() == EVENT_RECEIVE_AI_EVENT && s.param1() == type
                    && (s.param2() == 0 || sender instanceof Creature from && from.entry == s.param2())) {
                processEvent(h, c, invoker, invoker, cast, null);
            }
        }
        eventDepth--;
        eventSender = before;
    }

    public void onOocLos(Creature c, Unit who, SpellCast cast) {
        onOocLos(c, who, cast, null);
    }

    /**
     * Range is checked before the vmap ray. {@code los} null means LOS calc disabled (in-memory tests).
     */
    public void onOocLos(Creature c, Unit who, SpellCast cast, BiPredicate<Creature, Unit> los) {
        if (inCombat || who == null || c == null) {
            return;
        }
        rememberFaction(c);
        for (Holder h : holders) {
            if (!h.enabled || h.script.eventType() != EVENT_OOC_LOS || h.timer > 0) {
                continue;
            }
            if (!cast.conditionMet(h.script.param6(), who, c)) {
                continue;
            }
            if (h.script.param5() != 0 && !(who instanceof Player)) {
                continue;
            }
            boolean hostile = cast.hostile(c, who);
            if (h.script.param1() == 0) {
                if (!hostile) {
                    continue;
                }
            } else if (hostile) {
                continue;
            }
            if (c.distance2d(who) > h.script.param2()) {
                continue;
            }
            if (los != null && !los.test(c, who)) {
                continue;
            }
            processEvent(h, c, who, who, cast, null);
        }
    }

    public void onEvade(Creature c, SpellCast cast) {
        processImmediate(EVENT_EVADE, c, null, null, cast, null);
        inCombat = false;
        for (Holder h : holders) {
            if (h.script.eventType() == EVENT_TIMER_OOC) {
                rearm(h);
            }
        }
    }

    public void onReachedHome(Creature c, SpellCast cast) {
        ranged.reset(c);
        processImmediate(EVENT_REACHED_HOME, c, null, null, cast, null);
        rearmAfterFight();
    }

    /** UnitAI::OnSpellInterrupt. */
    public void onCastInterrupted(Creature c, Unit victim, int spell, SpellCast cast) {
        ranged.interrupted(c, victim, spell, cast);
    }

    public void update(Creature c, Unit victim, int diffMs, SpellCast cast) {
        update(c, victim, diffMs, cast, null);
    }

    public void update(Creature c, Unit victim, int diffMs, SpellCast cast, Runnable evadeAction) {
        rememberFaction(c);
        if (diffMs <= 0) {
            return;
        }
        ranged.update(c, victim, cast);
        if (eventUpdateTime < diffMs) {
            eventDiff += diffMs;
            for (Holder h : holders) {
                if (!h.enabled) {
                    continue;
                }
                if ((h.script.inversePhaseMask() & (1 << phase)) != 0) {
                    continue;
                }
                if (h.timer > 0) {
                    if (h.timer > eventDiff) {
                        h.timer -= eventDiff;
                    } else {
                        h.timer = 0;
                    }
                }
                if (h.timer == 0 && isTimerExecuted(h.script.eventType())) {
                    processEvent(h, c, victim, victim, cast, evadeAction);
                }
            }
            eventDiff = 0;
            eventUpdateTime = EVENT_UPDATE_TIME;
        } else {
            eventDiff += diffMs;
            eventUpdateTime -= diffMs;
        }
    }

    public void reset() {
        inCombat = false;
        phase = 0;
        spawnFaction = -1;
        eventUpdateTime = EVENT_UPDATE_TIME;
        eventDiff = 0;
        for (Holder h : holders) {
            rearm(h);
        }
    }

    private void processImmediate(int eventType, Creature c, Unit victim, Unit invoker, SpellCast cast, Runnable evadeAction) {
        rememberFaction(c);
        for (Holder h : holders) {
            if (h.enabled && h.script.eventType() == eventType) {
                processEvent(h, c, victim, invoker, cast, evadeAction);
            }
        }
    }

    private void processEvent(Holder h, Creature c, Unit victim, Unit invoker, SpellCast cast, Runnable evadeAction) {
        if (!h.enabled) {
            return;
        }
        if ((h.script.inversePhaseMask() & (1 << phase)) != 0) {
            return;
        }
        if ((h.script.flags() & EFLAG_COMBAT_ACTION) != 0 && (!inCombat || c.stunnedOrConfused() || c.busyCasting())) {
            return;
        }
        if ((h.script.flags() & (ranged.atRange() ? EFLAG_MELEE_MODE_ONLY : EFLAG_RANGED_MODE_ONLY)) != 0) {
            return;
        }
        if (!checkEvent(h, c, victim, invoker, cast)) {
            return;
        }
        Unit about = null;
        if (looksAround(h.script.eventType())) {
            about = search(h.script, c, cast);
            if (about == null) {
                return;
            }
        }
        Unit before = eventTarget;
        eventTarget = about;
        runActions(h, c, victim, invoker, cast, evadeAction);
        eventTarget = before;
    }

    private Unit search(Script s, Creature c, SpellCast cast) {
        return switch (s.eventType()) {
            case EVENT_FRIENDLY_HP -> woundedFriend(s, c, cast);
            case EVENT_FRIENDLY_IS_CC -> cast.heldFriend(c, s.param2());
            case EVENT_FRIENDLY_MISSING_BUFF -> cast.friendWithout(c, s.param1(), c.inCombat);
            default -> cast.hatedWithin(c, s.param1(), s.param2());
        };
    }

    private Unit woundedFriend(Script s, Creature c, SpellCast cast) {
        boolean butNotSelf = false;
        for (int i = 0; i < MAX_ACTIONS; i++) {
            Action a = s.action(i);
            butNotSelf |= a.type() == ACTION_CAST && a.param2() == TARGET_EVENT_SPECIFIC && cast.excludesCaster(a.param1());
        }
        return cast.woundedFriend(c, s.param2(), s.param1(), s.param5() != 0, butNotSelf);
    }

    private void runActions(Holder h, Creature c, Unit victim, Unit invoker, SpellCast cast, Runnable evadeAction) {
        int chanceRoll = urand.getAsInt();
        if (chanceRoll < 0) {
            chanceRoll = -chanceRoll;
        }
        if (h.script.chance() <= chanceRoll % 100) {
            resetEvent(h);
            return;
        }
        boolean success;
        if ((h.script.flags() & EFLAG_RANDOM_ACTION) != 0) {
            success = processRandomAction(h, c, victim, invoker, cast, evadeAction);
        } else {
            success = processAction(h.script.a1(), c, victim, invoker, cast, evadeAction);
            if ((h.script.flags() & EFLAG_COMBAT_ACTION) == 0 || success) {
                processAction(h.script.a2(), c, victim, invoker, cast, evadeAction);
                processAction(h.script.a3(), c, victim, invoker, cast, evadeAction);
            }
        }
        if (success || (h.script.flags() & EFLAG_COMBAT_ACTION) == 0) {
            resetEvent(h);
        }
    }

    private boolean checkEvent(Holder h, Creature c, Unit victim, Unit invoker, SpellCast cast) {
        int type = h.script.eventType();
        if (type == EVENT_TIMER_IN_COMBAT) {
            return inCombat;
        }
        if (type == EVENT_FRIENDLY_MISSING_BUFF) {
            return c != null && buffsNow(h.script.param5());
        }
        if (looksAround(type)) {
            return inCombat && c != null;
        }
        if (type == EVENT_TARGET_CASTING) {
            return inCombat && victim != null && cast.casting(victim);
        }
        if (type == EVENT_FACING_TARGET) {
            return inCombat && c != null && victim != null && standsAt(c, victim, h.script.param1() == BEHIND);
        }
        if (type == EVENT_TARGET_NOT_REACHABLE) {
            return inCombat && c != null && victim != null && c.combatMovement && c.chaseUnreachable;
        }
        if (type == EVENT_RECEIVE_EMOTE) {
            return cast.conditionMet(h.script.param2(), invoker, c);
        }
        if (type == EVENT_DEATH) {
            return cast.conditionMet(h.script.param1(), invoker, c);
        }
        if (type == EVENT_TIMER_OOC) {
            return !inCombat;
        }
        if (type == EVENT_TIMER_GENERIC) {
            return true;
        }
        if (type == EVENT_HP) {
            return inCombat && inPercentBand(c, h.script.param1(), h.script.param2());
        }
        if (type == EVENT_MANA) {
            return inCombat && inPowerBand(c, h.script.param1(), h.script.param2());
        }
        if (type == EVENT_TARGET_HP) {
            return inCombat && inPercentBand(victim, h.script.param1(), h.script.param2());
        }
        if (type == EVENT_TARGET_MANA) {
            return inCombat && inPowerBand(victim, h.script.param1(), h.script.param2());
        }
        if (type == EVENT_AURA) {
            return auraStacks(c, h.script.param1()) >= Math.max(1, h.script.param2());
        }
        if (type == EVENT_MISSING_AURA) {
            return auraStacks(c, h.script.param1()) < Math.max(1, h.script.param2());
        }
        if (type == EVENT_TARGET_AURA) {
            return inCombat && auraStacks(victim, h.script.param1()) >= Math.max(1, h.script.param2());
        }
        if (type == EVENT_TARGET_MISSING_AURA) {
            return inCombat && auraStacks(victim, h.script.param1()) < Math.max(1, h.script.param2());
        }
        if (type == EVENT_RANGE) {
            if (!inCombat || c == null || victim == null) {
                return false;
            }
            double d = c.distance2d(victim);
            return d >= h.script.param1() && d <= h.script.param2();
        }
        return true;
    }

    /** EVENT_T_FRIENDLY_MISSING_BUFF flags: 1 = always, 2 = only outside a fight, else only in one. */
    private boolean buffsNow(int flags) {
        return (flags & 1) != 0 || ((flags & 2) != 0) != inCombat;
    }

    /** WorldObject::isInBack and isInFront, seen from the victim. */
    private static boolean standsAt(Creature c, Unit victim, boolean behind) {
        double gap = c.distance2d(victim) - c.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)
                - victim.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
        return gap <= FACING_RANGE && MeleeReach.hasInArc(victim, c, (float) Math.PI) != behind;
    }

    private boolean processRandomAction(Holder h, Creature c, Unit victim, Unit invoker, SpellCast cast, Runnable evadeAction) {
        int count = 0;
        for (int i = 0; i < MAX_ACTIONS; i++) {
            if (h.script.action(i).type() != ACTION_NONE) {
                count++;
            }
        }
        if (count == 0) {
            return false;
        }
        int pick = urand.getAsInt();
        if (pick < 0) {
            pick = -pick;
        }
        pick %= count;
        int seen = 0;
        for (int i = 0; i < MAX_ACTIONS; i++) {
            Action a = h.script.action(i);
            if (a.type() == ACTION_NONE) {
                continue;
            }
            if (seen == pick) {
                return processAction(a, c, victim, invoker, cast, evadeAction);
            }
            seen++;
        }
        return false;
    }

    private boolean processAction(Action a, Creature c, Unit victim, Unit invoker, SpellCast cast, Runnable evadeAction) {
        if (a == null || a.type() == ACTION_NONE) {
            return false;
        }
        if (a.type() == ACTION_CAST) {
            return processCast(a, c, victim, invoker, cast);
        }
        if (a.type() == ACTION_TEXT) {
            return processText(a, c, victim, invoker, cast);
        }
        if (a.type() == ACTION_SET_PHASE) {
            phase = clampPhase(a.param1());
            return true;
        }
        if (a.type() == ACTION_INC_PHASE) {
            phase = clampPhase(phase + a.param1());
            return true;
        }
        if (a.type() == ACTION_EVADE) {
            inCombat = false;
            if (evadeAction != null) {
                evadeAction.run();
            }
            return true;
        }
        if (a.type() == ACTION_SET_FACTION) {
            return processSetFaction(c, a.param1());
        }
        if (a.type() == ACTION_THREAT_SINGLE) {
            if (c == null) {
                return false;
            }
            if (a.param3() != 0) {
                c.threat += a.param1();
            } else {
                c.threat = c.threat * (100 + a.param1()) / 100;
            }
            return true;
        }
        if (a.type() == ACTION_THREAT_ALL_PCT) {
            if (c == null) {
                return false;
            }
            c.threat = c.threat * (100 + a.param1()) / 100;
            return true;
        }
        if (a.type() == ACTION_SET_UNIT_FLAG) {
            Unit t = a.param2() == TARGET_HOSTILE ? victim : c;
            if (t == null) {
                return false;
            }
            t.setInt(UpdateFields.UNIT_FIELD_FLAGS, t.getInt(UpdateFields.UNIT_FIELD_FLAGS) | a.param1());
            return true;
        }
        if (a.type() == ACTION_REMOVE_UNIT_FLAG) {
            Unit t = a.param2() == TARGET_HOSTILE ? victim : c;
            if (t == null) {
                return false;
            }
            t.setInt(UpdateFields.UNIT_FIELD_FLAGS, t.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~a.param1());
            return true;
        }
        if (a.type() == ACTION_RANDOM_PHASE) {
            int rnd = urand.getAsInt();
            if (rnd < 0) {
                rnd = -rnd;
            }
            int which = rnd % 3;
            int next = which == 0 ? a.param1() : which == 1 ? a.param2() : a.param3();
            phase = clampPhase(next);
            return true;
        }
        if (a.type() == ACTION_RANDOM_PHASE_RANGE) {
            if (a.param2() <= a.param1()) {
                return false;
            }
            int rnd = urand.getAsInt();
            if (rnd < 0) {
                rnd = -rnd;
            }
            int span = a.param2() - a.param1() + 1;
            phase = clampPhase(a.param1() + rnd % span);
            return true;
        }
        if (a.type() == ACTION_THROW_AI_EVENT || a.type() == ACTION_START_RELAY_SCRIPT || a.type() == ACTION_TEXT_NEW) {
            return processMessage(a, c, victim, invoker, cast);
        }
        if (a.type() == ACTION_FLEE) {
            return cast.flee(c);
        }
        if (a.type() == ACTION_DIE) {
            if (c == null || !c.alive()) {
                return false;
            }
            // Unit::Suicide is INSTAKILL: death prevention does not stop it.
            boolean prevented = c.unkillable;
            c.unkillable = false;
            c.setHealth(0);
            c.unkillable = prevented;
            if (killed != null) {
                killed.accept(c);
            }
            return true;
        }
        if (a.type() == ACTION_SET_DEATH_PREVENTION) {
            if (c == null) {
                return false;
            }
            c.unkillable = a.param1() != 0;
            return true;
        }
        if (a.type() == ACTION_FORCE_DESPAWN) {
            if (c == null || cast == null) {
                return false;
            }
            cast.despawn(c, a.param1());
            return true;
        }
        if (a.type() == ACTION_SET_RANGED_MODE) {
            return c != null && ranged.set(c, victim, a.param1(), a.param2());
        }
        if (a.type() == ACTION_SET_WALK || a.type() == ACTION_SET_IMMOBILIZED || a.type() == ACTION_SET_FOLLOW) {
            return setGait(a, c);
        }
        if (a.type() == ACTION_SET_REACT_STATE) {
            if (c != null) {
                c.react = a.param1();
            }
            return c != null;
        }
        if (a.type() == ACTION_AUTO_ATTACK) {
            return c != null && setMelee(c, victim, a.param1() != 0, cast);
        }
        if (a.type() == ACTION_COMBAT_MOVEMENT) {
            if (c == null) {
                return false;
            }
            c.combatMovement = a.param1() != 0;
            if (!c.combatMovement) {
                c.motion.moveIdle();
            }
            return true;
        }
        return processWorldAction(a, c, victim, invoker, cast);
    }

    private static boolean setGait(Action a, Creature c) {
        if (c == null) {
            return false;
        }
        boolean on = a.param1() != 0;
        switch (a.type()) {
            case ACTION_SET_WALK -> c.motion.running(!on);
            case ACTION_SET_IMMOBILIZED -> c.immobilized = on;
            default -> c.staysBehind = !on;
        }
        return true;
    }

    /** The actions that need nothing of this script but their target. */
    private boolean processWorldAction(Action a, Creature c, Unit victim, Unit invoker, SpellCast cast) {
        if (cast == null || c == null) {
            return false;
        }
        int targetType = switch (a.type()) {
            case ACTION_REMOVE_AURAS, ACTION_ATTACK_START, ACTION_SET_FACING -> a.param1();
            case ACTION_KILLED_MONSTER, ACTION_QUEST_EVENT, ACTION_SPAWN, ACTION_SUMMON_ID -> a.param2();
            case ACTION_SET_UNIT_FIELD -> a.param3();
            default -> TARGET_SELF;
        };
        boolean faceHome = a.type() == ACTION_SET_FACING && a.param2() != 0;
        Unit t = faceHome ? c : resolveCastTarget(targetType, 0, c, victim, invoker, cast);
        boolean withoutTarget = a.type() == ACTION_KILLED_MONSTER || a.type() == ACTION_SPAWN
                || a.type() == ACTION_SUMMON_ID;
        if (t == null && !withoutTarget) {
            return false;
        }
        return switch (a.type()) {
            case ACTION_RANDOM_EMOTE -> cast.act(c, t, new Action(ACTION_EMOTE, oneOf(a), 0, 0));
            case ACTION_RANDOM_SOUND -> cast.act(c, t, new Action(ACTION_SOUND, oneOf(a), 0, 0));
            default -> cast.act(c, t, a);
        };
    }

    /** GetRandActionParam. */
    private int oneOf(Action a) {
        int[] all = {a.param1(), a.param2(), a.param3()};
        return all[(urand.getAsInt() >>> 1) % all.length];
    }

    /** UnitAI::SetMeleeEnabled. */
    private static boolean setMelee(Creature c, Unit victim, boolean on, SpellCast cast) {
        if (c.meleeEnabled != on) {
            c.meleeEnabled = on;
            if (c.inCombat && victim != null && cast != null) {
                cast.melee(c, victim, on);
            }
        }
        return true;
    }

    /** The actions that reach further than the creature: an AI event, a relay script, a line of text. */
    private boolean processMessage(Action a, Creature c, Unit victim, Unit invoker, SpellCast cast) {
        int targetType = a.type() == ACTION_THROW_AI_EVENT ? a.param3() : a.param2();
        Unit t = resolveCastTarget(targetType, 0, c, victim, invoker, cast);
        if (t == null || cast == null) {
            return false;
        }
        switch (a.type()) {
            case ACTION_THROW_AI_EVENT -> cast.throwAiEvent(c, a.param1(), a.param2(), t);
            case ACTION_START_RELAY_SCRIPT -> cast.relay(c, t, a.param1());
            default -> {
                if (a.param3() != 0) {
                    cast.sayTemplate(c, t, a.param3());
                } else {
                    cast.say(c, t, a.param1());
                }
            }
        }
        return true;
    }

    /** ACTION_T_TEXT: one of the filled lines, to the player who caused it. */
    private boolean processText(Action a, Creature c, Unit victim, Unit invoker, SpellCast cast) {
        if (a.param1() == 0 || cast == null) {
            return false;
        }
        int line = a.param1();
        if (a.param2() != 0) {
            int roll = urand.getAsInt() >>> 1;
            line = a.param3() != 0 ? new int[] {a.param1(), a.param2(), a.param3()}[roll % 3]
                    : roll % 2 != 0 ? a.param2() : a.param1();
        }
        Unit to = invoker != null ? invoker : victim;
        cast.say(c, to instanceof Player ? to : null, line);
        return true;
    }

    private boolean processCast(Action a, Creature c, Unit victim, Unit invoker, SpellCast cast) {
        if (a.param1() == 0 || cast == null) {
            return false;
        }
        boolean around = a.param2() == TARGET_NEAREST_AOE;
        boolean spellPicks = (a.param2() == TARGET_NONE || around) && (a.param3() & CAST_FORCE_TARGET_SELF) == 0;
        if (spellPicks && around && victim == null) {
            return false;
        }
        Unit t = spellPicks ? c : resolveCastTarget(a.param2(), a.param3(), c, victim, invoker, cast);
        if (t == null) {
            return false;
        }
        if ((a.param3() & CAST_AURA_NOT_PRESENT) != 0 && auraStacks(t, a.param1()) > 0) {
            return false;
        }
        if (castBlockedByWall(a, c, t)) {
            return false;
        }
        Unit on = spellPicks ? null : t;
        if ((a.param3() & (CAST_TRIGGERED | CAST_FORCE_CAST)) != 0) {
            cast.cast(c, on, a.param1());
            return true;
        }
        CastResult result = cast.tryCast(c, on, a.param1());
        ranged.casted(c, victim, a.param1(), result);
        return result == CastResult.OK;
    }

    /** Spell::CheckCast SPELL_FAILED_LINE_OF_SIGHT: untriggered, non-self, spell not IGNORE_LOS. */
    private boolean castBlockedByWall(Action a, Creature c, Unit t) {
        if (castLos == null || t == c || (a.param3() & CAST_TRIGGERED) != 0) {
            return false;
        }
        return !SpellLosRules.ignoresLos(a.param1()) && !castLos.test(c, t);
    }

    private Unit resolveCastTarget(int targetType, int castFlags, Creature c, Unit victim, Unit invoker,
            SpellCast cast) {
        if ((castFlags & CAST_FORCE_TARGET_SELF) != 0 || targetType == TARGET_SELF) {
            return c;
        }
        if (targetType == TARGET_HOSTILE) {
            return victim;
        }
        if (targetType >= TARGET_HOSTILE_SECOND_AGGRO && targetType <= TARGET_HOSTILE_RANDOM_NOT_TOP
                || targetType == TARGET_HOSTILE_RANDOM_PLAYER || targetType == TARGET_HOSTILE_RANDOM_NOT_TOP_PLAYER
                || targetType == TARGET_HOSTILE_RANDOM_MANA || targetType == TARGET_HOSTILE_FARTHEST) {
            return cast.pick(c, victim, targetType);
        }
        if (targetType == TARGET_INVOKER_OWNER || targetType == TARGET_SPAWNER || targetType == TARGET_PLAYER_INVOKER
                || targetType == TARGET_PLAYER_TAPPED) {
            return cast.related(c, invoker != null ? invoker : victim, targetType);
        }
        if (targetType == TARGET_EVENT_SENDER) {
            return eventSender;
        }
        if (targetType == TARGET_EVENT_SPECIFIC) {
            return eventTarget;
        }
        if (targetType == TARGET_INVOKER) {
            return invoker != null ? invoker : victim;
        }
        return c;
    }

    private boolean processSetFaction(Creature c, int factionId) {
        if (c == null) {
            return false;
        }
        rememberFaction(c);
        int next = factionId == 0 ? spawnFaction : factionId;
        c.faction = next;
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, next);
        return true;
    }

    private void rememberFaction(Creature c) {
        if (c != null && spawnFaction < 0) {
            spawnFaction = c.faction;
        }
    }

    private static boolean inPercentBand(Unit u, int maxPct, int minPct) {
        if (u == null || u.maxHealth() <= 0) {
            return false;
        }
        int pct = (u.health() * 100) / u.maxHealth();
        return pct <= maxPct && pct >= minPct;
    }

    private static boolean inPowerBand(Unit u, int maxPct, int minPct) {
        if (u == null || u.maxPower() <= 0) {
            return false;
        }
        int pct = (u.power() * 100) / u.maxPower();
        return pct <= maxPct && pct >= minPct;
    }

    private static int auraStacks(Unit u, int spellId) {
        if (u == null) {
            return 0;
        }
        int n = 0;
        for (Unit.Aura a : u.auras) {
            if (a.spellId() == spellId) {
                n += Math.max(1, a.stacks());
            }
        }
        return n;
    }

    private void resetEvent(Holder h) {
        if (isTimerBased(h.script.eventType())) {
            boolean first = h.script.eventType() == EVENT_KILL || h.script.eventType() == EVENT_TARGET_CASTING;
            h.timer = first ? between(h.script.param1(), h.script.param2())
                    : aboutSummons(h.script.eventType()) ? between(h.script.param2(), h.script.param3())
                    : between(h.script.param3(), h.script.param4());
        }
        if (isRepeatableType(h.script.eventType()) && (h.script.flags() & EFLAG_REPEATABLE) == 0) {
            h.enabled = false;
        }
        if (!isRepeatableType(h.script.eventType())) {
            h.enabled = false;
        }
    }

    /** urand(min, max). */
    private int between(int min, int max) {
        return max <= min ? min : min + (urand.getAsInt() >>> 1) % (max - min + 1);
    }

    private int initialTimer(Script s) {
        if (s.eventType() == EVENT_TIMER_IN_COMBAT || s.eventType() == EVENT_TIMER_OOC
                || s.eventType() == EVENT_TIMER_GENERIC) {
            return between(s.param1(), s.param2());
        }
        return 0;
    }

    private static boolean isTimerExecuted(int type) {
        return type == EVENT_TIMER_IN_COMBAT || type == EVENT_TIMER_OOC || type == EVENT_TIMER_GENERIC
                || type == EVENT_HP || type == EVENT_MANA || type == EVENT_TARGET_HP || type == EVENT_TARGET_MANA
                || type == EVENT_AURA || type == EVENT_TARGET_AURA || type == EVENT_MISSING_AURA
                || type == EVENT_TARGET_MISSING_AURA || type == EVENT_RANGE || type == EVENT_TARGET_CASTING
                || type == EVENT_FACING_TARGET || type == EVENT_TARGET_NOT_REACHABLE || looksAround(type);
    }

    private static boolean aboutSummons(int type) {
        return type == EVENT_SUMMONED_UNIT || type == EVENT_SUMMONED_JUST_DIED;
    }

    private static boolean isTimerBased(int type) {
        return isTimerExecuted(type) && type != EVENT_TARGET_NOT_REACHABLE || type == EVENT_SPELLHIT
                || type == EVENT_SPELLHIT_TARGET || type == EVENT_KILL || type == EVENT_OOC_LOS || aboutSummons(type);
    }

    private static boolean isRepeatableType(int type) {
        return type != EVENT_SPAWNED && type != EVENT_DEATH && type != EVENT_AGGRO
                && type != EVENT_EVADE && type != EVENT_REACHED_HOME;
    }

    private static int clampPhase(int p) {
        if (p < 0) {
            return 0;
        }
        if (p >= MAX_PHASE) {
            return MAX_PHASE - 1;
        }
        return p;
    }

    /** CanCastResult, as far as the script cares. */
    public enum CastResult {
        OK, NO_POWER, TOO_FAR, TOO_CLOSE, PREVENTED, OTHER
    }

    @FunctionalInterface
    public interface SpellCast {
        /** {@code target} null: the spell picks its own. */
        void cast(Creature c, Unit target, int spellId);

        /** A spell the creature casts of its own accord: only within range, not silenced, and paid with its mana. */
        default CastResult tryCast(Creature c, Unit target, int spellId) {
            cast(c, target, spellId);
            return CastResult.OK;
        }

        /** Silenced or pacified for this spell. */
        default boolean prevented(Creature c, int spellId) {
            return false;
        }

        default int manaCost(Creature c, int spellId) {
            return 0;
        }

        default float minRange(int spellId) {
            return 0f;
        }

        /** The friend within {@code radius} that misses the most health, and more than {@code missing}; or null. */
        default Unit woundedFriend(Creature c, double radius, int missing, boolean percent, boolean butNotSelf) {
            return null;
        }

        default boolean excludesCaster(int spellId) {
            return false;
        }

        /** Carries out an action that only the world around the creature can; {@code target} as the row names it. */
        default boolean act(Creature c, Unit target, Action a) {
            return false;
        }

        /** The victim is behind a cast bar or channels. */
        default boolean casting(Unit u) {
            return false;
        }

        /** A friend in a fight that is held, slowed or helpless; or null. */
        default Unit heldFriend(Creature c, double radius) {
            return null;
        }

        /** A friend in reach of {@code spellId} that does not carry its aura; or null. */
        default Unit friendWithout(Creature c, int spellId, boolean inCombat) {
            return null;
        }

        /** Someone on the threat list between {@code min} and {@code max} yards away; or null. */
        default Unit hatedWithin(Creature c, int min, int max) {
            return null;
        }

        /** The TARGET_* types that name somebody by what they are to the creature or the invoker; or null. */
        default Unit related(Creature c, Unit invoker, int targetType) {
            return targetType == TARGET_INVOKER_OWNER ? invoker : null;
        }

        default boolean conditionMet(int id, Unit target, Creature c) {
            return id == 0;
        }

        default boolean hostile(Creature c, Unit who) {
            return c.faction != who.faction;
        }

        /** One broadcast_text line. */
        default void say(Creature c, Unit target, int textId) {
        }

        /** One line of a dbscript_random_templates text group. */
        default void sayTemplate(Creature c, Unit target, int templateId) {
        }

        /** dbscripts_on_relay with {@code source} as the source and the creature as the target. */
        default void relay(Creature c, Unit source, int relayId) {
        }

        /** UnitAI::SendAIEventAround. */
        default void throwAiEvent(Creature c, int type, int radius, Unit invoker) {
        }

        /** Creature::ForcedDespawn after {@code delayMs}. */
        default void despawn(Creature c, int delayMs) {
        }

        /** The creature starts or stops its melee swings at {@code victim} in the middle of a fight. */
        default void melee(Creature c, Unit victim, boolean on) {
        }

        /** UnitAI::DoFlee: run in fear for a while. @return false when the creature cannot */
        default boolean flee(Creature c) {
            return false;
        }

        /** Someone on the threat list for the TARGET_HOSTILE_* types, or null when nobody fits. */
        default Unit pick(Creature c, Unit victim, int targetType) {
            return targetType == TARGET_HOSTILE_LAST_AGGRO || targetType == TARGET_HOSTILE_RANDOM
                    || targetType == TARGET_HOSTILE_RANDOM_PLAYER ? victim : null;
        }
    }
}
