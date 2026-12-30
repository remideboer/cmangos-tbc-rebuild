package org.tbc.world.ai;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.function.Consumer;

/**
 * What happens to an NPC, for whoever listens: its EventAI first, then its {@link NpcScript}. The world reports every
 * event here and does not ask who listens.
 *
 * <p>Changes when: scripts can hear about something new.
 * <p>Works with: {@link EventAi} and {@link NpcScript} (listen), {@code Combat}, {@code SpellHits} and
 * {@code CreatureTickService} (report).
 */
public final class NpcEvents {
    private NpcEvents() {
    }

    public static boolean heard(Creature c) {
        return c.eventAi != null || script(c) != null;
    }

    /** A pet, companion or totem has the body of an NPC, but not its script. */
    public static NpcScript script(Creature c) {
        return c.playerControlledPet || c.totem ? null : c.npcScript;
    }

    public static void aggro(Creature c, Unit enemy, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onAggro(c, enemy, cast);
        }
        if (script(c) != null) {
            script(c).aggro(enemy, cast);
        }
    }

    public static void death(Creature c, Unit killer, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onDeath(c, killer, sink(cast));
        }
        if (script(c) != null) {
            script(c).death(killer, sink(cast));
        }
    }

    /** A white blow of {@code c} was the last. A player is also reported by {@link #playerKilled}, whatever the cause. */
    public static void blowKilled(Creature c, Unit victim, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onKill(c, victim, sink(cast));
        }
        if (victim instanceof Creature && script(c) != null) {
            script(c).kill(victim, sink(cast));
        }
    }

    public static void playerKilled(Creature c, Player victim, EventAi.SpellCast cast) {
        if (c.ai != null) {
            c.ai.killed(c, victim, cast);
        }
        if (script(c) != null) {
            script(c).kill(victim, cast);
        }
    }

    public static void evade(Creature c, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onEvade(c, sink(cast));
        }
        if (script(c) != null) {
            script(c).evade(sink(cast));
        }
    }

    public static void reachedHome(Creature c, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onReachedHome(c, sink(cast));
        }
        if (script(c) != null) {
            script(c).home();
        }
    }

    public static void emote(Creature c, Unit victim, Player from, int textEmote, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onEmote(c, victim, from, textEmote, cast);
        }
        if (script(c) != null) {
            script(c).emote(from, textEmote, cast);
        }
    }

    public static void spellHit(Creature c, Unit caster, int spellId, int school, EventAi.SpellCast cast,
                                Consumer<Creature> whenKilled) {
        if (c.eventAi != null) {
            c.eventAi.whenKilled(whenKilled);
            c.eventAi.onSpellHit(c, caster, spellId, school, cast);
        }
        if (script(c) != null) {
            script(c).spellHit(caster, spellId, cast);
        }
    }

    public static void spellCast(Creature c, Unit target, int spellId, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onSpellCast(c, target, spellId, cast);
        }
    }

    public static void spellHitTarget(Creature c, Unit target, int spellId, int school, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onSpellHitTarget(c, target, spellId, school, cast);
        }
    }

    public static void castInterrupted(Creature c, Unit victim, int spellId, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onCastInterrupted(c, victim, spellId, cast);
        }
    }

    public static void summoned(boolean died, Creature by, Unit victim, Creature summoned, EventAi.SpellCast cast) {
        if (by.eventAi != null) {
            by.eventAi.onSummon(died, by, victim, summoned, cast);
        }
    }

    public static void aiEvent(Creature c, int type, Unit sender, Unit invoker, EventAi.SpellCast cast) {
        if (c.eventAi != null) {
            c.eventAi.onAiEvent(c, type, sender, invoker, cast);
        }
    }

    public static void respawned(Creature c) {
        if (script(c) != null) {
            script(c).respawned();
        }
    }

    public static void prepare(Creature c) {
        if (script(c) != null && c.alive()) {
            script(c).prepare();
        }
    }

    /** A dungeon or another NPC tells the script of {@code c} that something happened. */
    public static void signal(Creature c, String name, Unit from) {
        if (script(c) != null && c.alive()) {
            script(c).signal(name, from);
        }
    }

    /** @return whether its script leads the conversation, so that the standard menu stays away */
    public static boolean gossip(Creature c, Player p) {
        return script(c) != null && c.alive() && !c.inCombat && script(c).gossip(p);
    }

    /** @return false for a page that no script made */
    public static boolean gossipSelect(Creature c, Player p, int menu, int option) {
        return script(c) != null && script(c).gossipSelect(p, menu, option);
    }

    /** @param c null when an object gave the quest */
    public static void questAccepted(Creature c, Player p, int quest) {
        if (c != null && script(c) != null) {
            script(c).questAccepted(p, quest);
        }
    }

    /** @param c null when it was handed in to an object */
    public static void questRewarded(Creature c, Player p, int quest) {
        if (c != null && script(c) != null) {
            script(c).questRewarded(p, quest);
        }
    }

    public static boolean busy(Creature c) {
        return script(c) != null && script(c).busy();
    }

    public static void update(Creature c, int diffMs, EventAi.SpellCast cast) {
        if (script(c) != null) {
            script(c).update(c, diffMs, cast);
        }
    }

    private static EventAi.SpellCast sink(EventAi.SpellCast cast) {
        return cast == null ? EventAi.NOOP : cast;
    }
}
