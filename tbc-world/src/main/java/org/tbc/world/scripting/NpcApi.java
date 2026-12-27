package org.tbc.world.scripting;

import org.tbc.world.ai.EventAi;
import org.tbc.world.combat.Combat;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.world.World;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** What a script can do with an NPC, whatever the language (docs/features/lua-scripts.md). */
public final class NpcApi {
    /** What only the NPC of the script itself has. */
    public static final List<String> NPC_METHODS = List.of("say", "yell", "emote", "cast", "stop_casting", "victim",
            "random_enemy", "after", "every", "in_combat", "distance", "in_melee", "cast_around", "fight_from");
    /** What the NPC has like every other unit. */
    public static final List<String> UNIT_METHODS = List.of("name", "level", "health_pct", "alive", "is_player");

    /** Whether two handles name one unit; a script writes ==. */
    public static final String SAME = "same";

    /** broadcast_text.ChatTypeID. */
    private static final int CHAT_SAY = 0;
    private static final int CHAT_YELL = 1;
    /** The client cuts a longer line. */
    private static final int MAX_TEXT = 255;
    /** Farther than any spell reaches. */
    private static final int MAX_YARDS = 100;
    private static final Set<String> ENEMY_OPTIONS = Set.of("except_top", "players");

    private final World world;

    NpcApi(World world) {
        this.world = world;
    }

    /**
     * @param on the {@link ScriptedNpc} itself, or a {@link UnitRef}
     * @throws ScriptFault for wrong arguments
     */
    public Object call(Object on, String method, List<Object> args) {
        Args given = new Args(method, args);
        if (SAME.equals(method)) {
            return guid(on) == guid(given.at(0));
        }
        if (on instanceof UnitRef ref) {
            return ofUnit(ref.by().find(ref), method);
        }
        ScriptedNpc npc = (ScriptedNpc) on;
        Creature c = npc.creature;
        return switch (method) {
            case "say" -> speak(npc, given, CHAT_SAY);
            case "yell" -> speak(npc, given, CHAT_YELL);
            case "emote" -> {
                npc.casts().emote(c, given.whole(0, 0, Integer.MAX_VALUE));
                yield null;
            }
            case "cast" -> cast(npc, given);
            case "stop_casting" -> {
                npc.casts().stopCasting(c);
                yield null;
            }
            case "victim" -> npc.ref(world.unitByGuid(npc.casts().map(), c.victim));
            case "random_enemy" -> npc.ref(enemy(npc, given));
            case "after" -> {
                int ms = given.whole(0, ScriptTimers.MIN_MS, ScriptTimers.MAX_MS);
                yield timer(npc, ms, ms, false, given.function(1));
            }
            case "every" -> {
                int min = given.whole(0, ScriptTimers.MIN_MS, ScriptTimers.MAX_MS);
                yield timer(npc, min, given.whole(1, min, ScriptTimers.MAX_MS), true, given.function(2));
            }
            case "in_combat" -> c.inCombat;
            case "distance" -> {
                Unit other = given.unit(npc, 0);
                yield other == null ? null : (double) c.distance2d(other);
            }
            case "in_melee" -> {
                Unit other = given.unit(npc, 0);
                yield other != null && Combat.canReachWithMeleeAttack(c, other);
            }
            case "cast_around" -> {
                int spell = spell(method, given.whole(0, 1, Integer.MAX_VALUE));
                yield npc.casts().tryCastAround(c, given.whole(1, 1, MAX_YARDS), spell);
            }
            case "fight_from" -> {
                int yards = given.whole(0, 1, MAX_YARDS);
                List<Integer> spells = given.wholes(1);
                spells.forEach(spell -> spell(method, spell));
                npc.fightFrom(world.unitByGuid(npc.casts().map(), c.victim), yards, spells);
                yield null;
            }
            default -> ofUnit(c, method);
        };
    }

    private static long guid(Object handle) {
        return handle instanceof UnitRef ref ? ref.guid() : handle instanceof ScriptedNpc npc ? npc.creature.guid : 0;
    }

    private static Object ofUnit(Unit u, String method) {
        if (u == null) {
            return null;
        }
        return switch (method) {
            case "name" -> u.name;
            case "level" -> (long) u.level;
            case "health_pct" -> u.maxHealth() <= 0 ? 0.0 : 100.0 * u.health() / u.maxHealth();
            case "alive" -> u.alive();
            case "is_player" -> u instanceof Player;
            default -> throw new ScriptFault("unknown method " + method);
        };
    }

    private static Object speak(ScriptedNpc npc, Args given, int chatType) {
        String text = given.text(0);
        int sound = given.has(1) ? given.whole(1, 0, Integer.MAX_VALUE) : 0;
        npc.casts().say(npc.creature, null, new BroadcastText(0, text, "", chatType, 0, sound, 0));
        return null;
    }

    private Object cast(ScriptedNpc npc, Args given) {
        Unit target = given.unit(npc, 0);
        int spell = spell("cast", given.whole(1, 1, Integer.MAX_VALUE));
        return target != null && npc.creature.alive() && target.alive()
                && npc.cast(world.unitByGuid(npc.casts().map(), npc.creature.victim), target, spell);
    }

    private int spell(String method, int id) {
        if (world.spells.info(id) == null) {
            throw new ScriptFault(method + ": there is no spell " + id);
        }
        return id;
    }

    private Unit enemy(ScriptedNpc npc, Args given) {
        Map<?, ?> options = given.options(0, ENEMY_OPTIONS);
        boolean below = Boolean.TRUE.equals(options.get("except_top"));
        boolean players = Boolean.TRUE.equals(options.get("players"));
        int kind = below ? players ? EventAi.TARGET_HOSTILE_RANDOM_NOT_TOP_PLAYER : EventAi.TARGET_HOSTILE_RANDOM_NOT_TOP
                : players ? EventAi.TARGET_HOSTILE_RANDOM_PLAYER : EventAi.TARGET_HOSTILE_RANDOM;
        Creature c = npc.creature;
        return npc.casts().pick(c, world.unitByGuid(npc.casts().map(), c.victim), kind);
    }

    private static Object timer(ScriptedNpc npc, int min, int max, boolean repeats, Object function) {
        if (npc.creature.alive()) {
            npc.timers.add(min, max, repeats, function);
        }
        return null;
    }

    /** The arguments of one call, counted from 0. */
    private record Args(String method, List<Object> values) {
        Object at(int i) {
            return i < values.size() ? values.get(i) : null;
        }

        boolean has(int i) {
            return at(i) != null;
        }

        String text(int i) {
            if (at(i) instanceof String s && !s.isEmpty() && s.length() <= MAX_TEXT) {
                return s;
            }
            throw wrong(i, "a text of 1 to " + MAX_TEXT + " characters");
        }

        int whole(int i, int min, int max) {
            Object v = at(i);
            if (v instanceof Double d && d == Math.rint(d)) {
                v = d.longValue();
            }
            if (v instanceof Long n && n >= min && n <= max) {
                return n.intValue();
            }
            throw wrong(i, max == Integer.MAX_VALUE ? "a whole number from " + min
                    : "a whole number from " + min + " to " + max);
        }

        /** A list such as {7588, 7803}, in any order. */
        List<Integer> wholes(int i) {
            if (at(i) instanceof Map<?, ?> list && !list.isEmpty() && list.values().stream()
                    .allMatch(v -> v instanceof Long n && n > 0 && n <= Integer.MAX_VALUE)) {
                return list.values().stream().map(v -> ((Long) v).intValue()).toList();
            }
            throw wrong(i, "a list of spells in braces");
        }

        Object function(int i) {
            Object v = at(i);
            if (v == null || v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Map
                    || v instanceof UnitRef || v instanceof ScriptedNpc) {
                throw wrong(i, "a function");
            }
            return v;
        }

        /** @return null for nil, and for a unit that left the map */
        Unit unit(ScriptedNpc npc, int i) {
            Object v = at(i);
            if (v instanceof ScriptedNpc self) {
                return self.creature;
            }
            if (v instanceof UnitRef ref) {
                return npc.find(ref);
            }
            if (v == null) {
                return null;
            }
            throw wrong(i, "a unit");
        }

        Map<?, ?> options(int i, Set<String> known) {
            if (at(i) == null) {
                return Map.of();
            }
            if (!(at(i) instanceof Map<?, ?> options)) {
                throw wrong(i, "options in braces");
            }
            for (Object name : options.keySet()) {
                if (!known.contains(name)) {
                    throw new ScriptFault(method + ": unknown option " + name);
                }
            }
            return options;
        }

        private ScriptFault wrong(int i, String wanted) {
            return new ScriptFault(method + ": argument " + (i + 1) + " must be " + wanted);
        }
    }
}
