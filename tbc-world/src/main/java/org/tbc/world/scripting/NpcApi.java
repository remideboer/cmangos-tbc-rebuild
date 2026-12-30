package org.tbc.world.scripting;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.content.Content;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a script can do with an NPC, whatever the language (docs/features/lua-scripts.md).
 *
 * <p>Changes when: scripts get a new function, or one works in another way. Every function is described in
 * docs/features/lua-scripts.md.
 * <p>Works with: {@link ScriptHost} (makes it), {@code LuavaProgram} (offers the functions to a script),
 * {@link ScriptedNpc} (the creature they are about), {@link ScriptArgs} (reads what a script passes),
 * {@link ScriptFault} (what a mistake looks like).
 */
public final class NpcApi {
    /** What only the NPC of the script itself has. */
    public static final List<String> NPC_METHODS = List.of("say", "yell", "emote", "cast", "stop_casting", "victim",
            "random_enemy", "after", "every", "in_combat", "distance", "in_melee", "cast_around", "fight_from",
            "at_range", "when_below", "text_emote", "casting", "remove_aura", "wounded_friend", "join_zone_combat",
            "call_help", "find", "signal", "signal_dungeon", "face", "pose", "move_to", "passive", "stop_fighting",
            "play_dead", "fight_on", "cannot_die", "talk", "complete_quest", "fail_quest", "credit");
    /** What the NPC has like every other unit. */
    public static final List<String> UNIT_METHODS = List.of("name", "level", "health_pct", "alive", "is_player",
            "has_aura", "quest_status");

    /** Whether two handles name one unit; a script writes ==. */
    public static final String SAME = "same";

    /** broadcast_text.ChatTypeID. */
    private static final int CHAT_SAY = 0;
    private static final int CHAT_YELL = 1;
    private static final int CHAT_TEXT_EMOTE = 2;
    /** Farther than any spell reaches. */
    private static final int MAX_YARDS = 100;
    /** Unit.UNIT_STAND_STATE_*. */
    private static final int LAST_POSE = Posture.UNIT_STAND_STATE_KNEEL;
    private static final Set<String> ENEMY_OPTIONS = Set.of("except_top", "players");
    private static final Set<String> RANGE_OPTIONS = Set.of("melee_when_close");

    private final World world;

    NpcApi(World world) {
        this.world = world;
    }

    /**
     * @param on the {@link ScriptedNpc} itself, or a {@link UnitRef}
     * @throws ScriptFault for wrong arguments
     */
    public Object call(Object on, String method, List<Object> args) {
        ScriptArgs given = new ScriptArgs(method, args);
        if (SAME.equals(method)) {
            return guid(on) == guid(given.at(0));
        }
        if (on instanceof UnitRef ref) {
            return ofUnit(ref.by().find(ref), method, given);
        }
        ScriptedNpc npc = (ScriptedNpc) on;
        Creature c = npc.creature;
        return switch (method) {
            case "say" -> speak(npc, given, CHAT_SAY);
            case "yell" -> speak(npc, given, CHAT_YELL);
            case "text_emote" -> speak(npc, given, CHAT_TEXT_EMOTE);
            case "emote" -> {
                npc.casts().emote(c, given.whole(0, 0, Integer.MAX_VALUE));
                yield null;
            }
            case "cast" -> cast(npc, given);
            case "stop_casting" -> {
                npc.casts().stopCasting(c);
                yield null;
            }
            case "victim" -> npc.ref(world.maps.unitByGuid(npc.casts().map(), c.victim));
            case "random_enemy" -> npc.ref(enemy(npc, given));
            case "after" -> {
                int ms = given.whole(0, ScriptTimers.MIN_MS, ScriptTimers.MAX_MS);
                yield timer(npc, ms, ms, false, given.function(1));
            }
            case "every" -> {
                int min = given.whole(0, ScriptTimers.MIN_MS, ScriptTimers.MAX_MS);
                yield timer(npc, min, given.whole(1, min, ScriptTimers.MAX_MS), true, given.function(2));
            }
            case "when_below" -> {
                int pct = given.whole(0, 1, 99);
                Object function = given.function(1);
                if (c.alive()) {
                    npc.timers.below(pct, function);
                }
                yield null;
            }
            case "in_combat" -> c.inCombat;
            case "casting" -> c.busyCasting();
            case "at_range" -> npc.atRange();
            case "distance" -> {
                Unit other = given.unit(npc, 0);
                yield other == null ? null : (double) c.distance2d(other);
            }
            case "in_melee" -> {
                Unit other = given.unit(npc, 0);
                yield other != null && MeleeReach.canReachWithMeleeAttack(c, other);
            }
            case "cast_around" -> {
                int spell = spell(method, given.whole(0, 1, Integer.MAX_VALUE));
                yield npc.casts().tryCastAround(c, given.whole(1, 1, MAX_YARDS), spell);
            }
            case "fight_from" -> {
                int yards = given.whole(0, 1, MAX_YARDS);
                List<Integer> spells = given.wholes(1);
                spells.forEach(spell -> spell(method, spell));
                boolean close = Boolean.TRUE.equals(given.options(2, RANGE_OPTIONS).get("melee_when_close"));
                npc.fightFrom(world.maps.unitByGuid(npc.casts().map(), c.victim), yards, spells, close);
                yield null;
            }
            default -> onScene(npc, method, given);
        };
    }

    /** What a boss does besides its spells: its place, its bearing, and the others. */
    private Object onScene(ScriptedNpc npc, String method, ScriptArgs given) {
        Creature c = npc.creature;
        switch (method) {
            case "wounded_friend" -> {
                return npc.ref(npc.casts().woundedFriend(c, given.whole(0, 1, MAX_YARDS),
                        given.whole(1, 1, Integer.MAX_VALUE), false, false));
            }
            case "find" -> {
                return npc.ref(nearest(npc, given.whole(0, 1, Integer.MAX_VALUE)));
            }
            case "remove_aura" -> npc.casts().removeAura(c, spell(method, given.whole(0, 1, Integer.MAX_VALUE)));
            case "join_zone_combat" -> npc.casts().joinZoneCombat(c);
            case "call_help" -> callHelp(npc, given.whole(0, 1, MAX_YARDS), given.wholes(1));
            case "signal" -> {
                Unit to = given.unit(npc, 0);
                String name = given.text(1);
                if (to instanceof Creature other) {
                    NpcEvents.signal(other, name, c);
                }
            }
            case "signal_dungeon" -> {
                String name = given.text(0);
                if (npc.casts().map().instance != null) {
                    npc.casts().map().instance.onSignal(c, name);
                }
            }
            case "face" -> {
                Unit at = given.unit(npc, 0);
                if (at != null && at != c) {
                    npc.casts().face(c, at);
                }
            }
            case "pose" -> npc.stance.pose(c, npc.casts(), given.whole(0, 0, LAST_POSE));
            case "move_to" -> moveTo(npc, given);
            case "passive" -> npc.stance.passive(c);
            case "stop_fighting" -> npc.stance.standAside(c, npc.casts());
            case "play_dead" ->
                    npc.stance.playDead(c, npc.casts(), given.has(0) ? given.whole(0, 0, Integer.MAX_VALUE) : 0);
            case "fight_on" -> npc.stance.fightOn(c, npc.casts());
            case "talk" -> talk(npc, given);
            case "complete_quest" -> decide(npc, given, true);
            case "fail_quest" -> decide(npc, given, false);
            case "credit" -> {
                int entry = given.whole(1, 1, Integer.MAX_VALUE);
                if (given.unit(npc, 0) instanceof Player p) {
                    world.content.scriptedQuests.credit(p, npc.casts().map(), entry, c.guid, Broadcaster.sink(p));
                }
            }
            case "cannot_die" -> npc.stance.cannotDie(c, given.yes(0));
            default -> {
                return ofUnit(c, method, given);
            }
        }
        return null;
    }

    /** talk(player, text, options): a page of a conversation, as an answer to on_gossip or to a picked option. */
    private void talk(ScriptedNpc npc, ScriptArgs given) {
        Unit with = given.unit(npc, 0);
        String text = given.text(1, ScriptArgs.MAX_PAGE);
        List<ScriptTalk.Option> options = given.talkOptions(2);
        if (with instanceof Player p) {
            npc.talk.show(npc.creature, p, text, options, world);
        }
    }

    private static Creature nearest(ScriptedNpc npc, int entry) {
        return npc.casts().map().creatures.values().stream()
                .filter(c -> c.entry == entry && c.alive() && c != npc.creature)
                .min(Comparator.comparingDouble(npc.creature::distance2d)).orElse(null);
    }

    private void callHelp(ScriptedNpc npc, int yards, List<Integer> entries) {
        CreatureCasts act = npc.casts();
        Unit victim = world.maps.unitByGuid(act.map(), npc.creature.victim);
        for (Creature friend : List.copyOf(act.map().nearbyCreatures(npc.creature, yards))) {
            if (friend == npc.creature || !entries.contains(friend.entry) || !friend.alive() || friend.evading) {
                continue;
            }
            act.joinZoneCombat(friend);
            if (!friend.inCombat && victim != null) {
                act.attack(friend, victim);
            }
        }
    }

    /** move_to(x, y, z), or move_to(unit, yards): beside the unit, on the side where the NPC is now. */
    private static void moveTo(ScriptedNpc npc, ScriptArgs given) {
        Creature c = npc.creature;
        if (given.at(0) instanceof Number) {
            npc.walkTo(given.number(0), given.number(1), given.number(2));
            return;
        }
        Unit to = given.unit(npc, 0);
        float yards = given.has(1) ? given.whole(1, 0, MAX_YARDS) : 0;
        if (to != null) {
            double angle = Math.atan2(c.y - to.y, c.x - to.x);
            npc.walkTo(to.x + yards * (float) Math.cos(angle), to.y + yards * (float) Math.sin(angle), to.z);
        }
    }

    private static long guid(Object handle) {
        return handle instanceof UnitRef ref ? ref.guid() : handle instanceof ScriptedNpc npc ? npc.creature.guid : 0;
    }

    private Object ofUnit(Unit u, String method, ScriptArgs given) {
        if (u == null) {
            return null;
        }
        return switch (method) {
            case "name" -> u.name;
            case "level" -> (long) u.level;
            case "health_pct" -> u.maxHealth() <= 0 ? 0.0 : 100.0 * u.health() / u.maxHealth();
            case "alive" -> u.alive();
            case "is_player" -> u instanceof Player;
            case "has_aura" -> u.hasAura(spell(method, given.whole(0, 1, Integer.MAX_VALUE)));
            case "quest_status" -> u instanceof Player p ? questStatus(p, given.whole(0, 1, Integer.MAX_VALUE)) : null;
            default -> throw new ScriptFault("unknown method " + method);
        };
    }

    private static String questStatus(Player p, int quest) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            if (p.questLogId[slot] == quest) {
                return switch (p.questLogState[slot]) {
                    case Content.QUEST_STATE_COMPLETE -> "complete";
                    case Content.QUEST_STATE_FAIL -> "failed";
                    default -> "active";
                };
            }
        }
        return p.rewardedQuests.contains(quest) ? "done" : "none";
    }

    /** complete_quest(player, quest) and fail_quest(player, quest); nothing for who does not have the quest. */
    private void decide(ScriptedNpc npc, ScriptArgs given, boolean ok) {
        int quest = given.whole(1, 1, Integer.MAX_VALUE);
        QuestExtras extras = world.objectMgr.questExtras.get(quest);
        if (ok && (extras == null || !extras.exploreOrEvent())) {
            throw new ScriptFault("complete_quest: quest " + quest + " is not for a script to decide (scripted: true)");
        }
        if (given.unit(npc, 0) instanceof Player p) {
            world.content.scriptedQuests.decide(p, npc.casts().map(), quest, ok, Broadcaster.sink(p));
        }
    }

    private static Object speak(ScriptedNpc npc, ScriptArgs given, int chatType) {
        String text = given.text(0);
        int sound = given.has(1) ? given.whole(1, 0, Integer.MAX_VALUE) : 0;
        npc.casts().say(npc.creature, null, new BroadcastText(0, text, "", chatType, 0, sound, 0));
        return null;
    }

    private Object cast(ScriptedNpc npc, ScriptArgs given) {
        Unit target = given.unit(npc, 0);
        int spell = spell("cast", given.whole(1, 1, Integer.MAX_VALUE));
        return target != null && npc.creature.alive() && target.alive()
                && npc.cast(world.maps.unitByGuid(npc.casts().map(), npc.creature.victim), target, spell);
    }

    private int spell(String method, int id) {
        if (world.spells.catalog.info(id) == null) {
            throw new ScriptFault(method + ": there is no spell " + id);
        }
        return id;
    }

    private Unit enemy(ScriptedNpc npc, ScriptArgs given) {
        Map<?, ?> options = given.options(0, ENEMY_OPTIONS);
        boolean below = Boolean.TRUE.equals(options.get("except_top"));
        boolean players = Boolean.TRUE.equals(options.get("players"));
        int kind = below ? players ? EventAi.TARGET_HOSTILE_RANDOM_NOT_TOP_PLAYER : EventAi.TARGET_HOSTILE_RANDOM_NOT_TOP
                : players ? EventAi.TARGET_HOSTILE_RANDOM_PLAYER : EventAi.TARGET_HOSTILE_RANDOM;
        Creature c = npc.creature;
        return npc.casts().pick(c, world.maps.unitByGuid(npc.casts().map(), c.victim), kind);
    }

    private static Object timer(ScriptedNpc npc, int min, int max, boolean repeats, Object function) {
        if (npc.creature.alive()) {
            npc.timers.add(min, max, repeats, function);
        }
        return null;
    }
}
