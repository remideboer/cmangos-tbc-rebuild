package org.tbc.world.dbscript;

import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * CMaNGOS ConditionEntry::Meets for the condition types the server has state for. An id that is not loaded, a
 * type without support and a target of the wrong kind are all "not met", as in CMaNGOS.
 *
 * <p>Changes when: the server learns to check another kind of condition.
 * <p>Works with: {@link Condition} (one row), {@link DbScriptData} (the rows), {@code LootTables},
 * {@code GossipMenuFilter} and {@link AreaSpells} (ask it, as scripts do).
 */
public final class Conditions {
    /** The auras of the Argent Dawn trinkets, which let undead drop Scourgestones. */
    private static final int[] ARGENT_DAWN = {17670, 23930, 24198, 29112, 29113};

    private Conditions() {}

    /** Overload for callers without a map (gossip menus): conditions that search the map are not met. */
    public static boolean met(DbScriptData data, int id, Entity target, Entity source) {
        return met(data, id, target, null, source, event -> false);
    }

    /** @param activeEvent game events that run now */
    public static boolean met(DbScriptData data, int id, Entity target, GameMap map, Entity source,
                              IntPredicate activeEvent) {
        if (id == 0) {
            return true;
        }
        Condition c = data.condition(id);
        if (c == null) {
            return false;
        }
        Entity on = c.swapsTargets() ? source : target;
        Entity from = c.swapsTargets() ? target : source;
        Boolean result = combined(data, c, on, map, from, activeEvent);
        if (result == null) {
            result = single(c, on, map, from, activeEvent);
        }
        return result != null && result != c.reversed();
    }

    private static Boolean combined(DbScriptData data, Condition c, Entity target, GameMap map, Entity source,
                                    IntPredicate events) {
        IntPredicate part = id -> met(data, id, target, map, source, events);
        return switch (c.type()) {
            case Condition.NONE -> true;
            case Condition.NOT -> !part.test(c.value1());
            case Condition.AND -> part.test(c.value1()) && part.test(c.value2())
                    && part.test(c.value3()) && part.test(c.value4());
            case Condition.OR -> part.test(c.value1()) || part.test(c.value2())
                    || c.value3() != 0 && part.test(c.value3()) || c.value4() != 0 && part.test(c.value4());
            default -> null;
        };
    }

    /** null = target or source of the wrong kind, or an unsupported type. */
    private static Boolean single(Condition c, Entity target, GameMap map, Entity source, IntPredicate events) {
        switch (c.type()) {
            case Condition.ACTIVE_GAME_EVENT:
                return events.test(c.value1());
            case Condition.DEAD_OR_AWAY:
                return deadOrAway(c, target, map, source);
            case Condition.LAST_WAYPOINT:
                return source instanceof Creature walker ? compareWaypoint(c, walker.motion.lastReachedWaypoint()) : null;
            case Condition.WORLDSTATE:
                return map == null ? null : compareState(c, map.worldVariables.getOrDefault(c.value1(), 0));
            case Condition.SPAWN_COUNT:
                return map == null ? null : map.creatures.values().stream()
                        .filter(cr -> cr.entry == c.value1() && !cr.corpseRemoved).count() >= c.value2();
            case Condition.CREATURE_IN_RANGE:
                return map == null || target == null ? null : map.creatures.values().stream()
                        .anyMatch(cr -> cr.entry == c.value1() && cr != target && cr.alive()
                                && ScriptSpace.distance(cr, target) <= c.value2());
            case Condition.AREA:
                Entity at = source == null || source.zoneId == 0 ? target : source;
                return at == null ? null : (at.zoneId == c.value1() || at.areaId == c.value1()) == (c.value2() == 0);
            default:
                if (target instanceof Player p) {
                    Boolean player = ofPlayer(c, p);
                    if (player != null) {
                        return player;
                    }
                }
                return target instanceof Unit u ? ofUnit(c, u) : null;
        }
    }

    private static Boolean ofUnit(Condition c, Unit u) {
        return switch (c.type()) {
            case Condition.AURA -> u.hasAura(c.value1());
            case Condition.LEVEL -> switch (c.value2()) {
                case 0 -> u.level == c.value1();
                case 1 -> u.level >= c.value1();
                default -> u.level <= c.value1();
            };
            case Condition.GENDER -> ScriptSpace.gender(u) == c.value1();
            case Condition.IS_IN_COMBAT -> u.inCombat != (c.value1() != 0);
            default -> null;
        };
    }

    private static Boolean ofPlayer(Condition c, Player p) {
        return switch (c.type()) {
            case Condition.ITEM -> carried(p, c.value1(), false) >= Math.max(1, c.value2());
            case Condition.ITEM_WITH_BANK -> carried(p, c.value1(), true) >= Math.max(1, c.value2());
            case Condition.ITEM_EQUIPPED -> p.items.values().stream()
                    .anyMatch(it -> it.entry == c.value1() && it.bag == 0 && it.slot < Player.INVENTORY_SLOT_BAG_START);
            case Condition.REPUTATION_AT_LEAST -> p.reputations.rank(c.value1()) >= c.value2();
            case Condition.REPUTATION_AT_MOST -> p.reputations.rank(c.value1()) <= c.value2();
            case Condition.TEAM -> p.team == c.value1();
            case Condition.SKILL -> p.skills.hasSkill(c.value1()) && p.skills.skillValue(c.value1()) >= c.value2();
            case Condition.SKILL_BELOW -> c.value2() == 1 ? !p.skills.hasSkill(c.value1())
                    : p.skills.hasSkill(c.value1()) && p.skills.skillValue(c.value1()) < c.value2();
            case Condition.ARGENT_DAWN_COMMISSION -> Arrays.stream(ARGENT_DAWN).anyMatch(p::hasAura);
            case Condition.QUEST_REWARDED -> p.rewardedQuests.contains(c.value1());
            case Condition.QUEST_TAKEN -> questTaken(p, c.value1(), c.value2());
            case Condition.QUEST_NONE -> !questTaken(p, c.value1(), 0) && !p.rewardedQuests.contains(c.value1());
            case Condition.RACE_CLASS -> (c.value1() == 0 || (c.value1() & 1 << (p.race - 1)) != 0)
                    && (c.value2() == 0 || (c.value2() & 1 << (p.clazz - 1)) != 0);
            case Condition.SPELL -> p.spells.contains(c.value1()) == (c.value2() == 0);
            default -> null;
        };
    }

    /** Player::IsCurrentQuest: 1 = still open, 2 = complete and not turned in, else either. */
    private static boolean questTaken(Player p, int questId, int which) {
        for (int i = 0; i < p.questLogId.length; i++) {
            if (p.questLogId[i] == questId) {
                int state = p.questLogState[i];
                return switch (which) {
                    case 1 -> state == 0;
                    case 2 -> state == Content.QUEST_STATE_COMPLETE;
                    default -> state != Content.QUEST_STATE_FAIL;
                };
            }
        }
        return false;
    }

    private static int carried(Player p, int entry, boolean bank) {
        int n = 0;
        for (Item it : p.items.values()) {
            int place = it.bag == 0 ? it.slot : it.bag;
            boolean inBank = place >= Player.BANK_SLOT_ITEM_START && place < Player.BANK_SLOT_BAG_END;
            if (it.entry == entry && (bank || !inBank)) {
                n += it.count;
            }
        }
        return n;
    }

    private static boolean compareWaypoint(Condition c, int last) {
        return switch (c.value2()) {
            case 0 -> c.value1() == last;
            case 1 -> c.value1() <= last;
            default -> c.value1() > last;
        };
    }

    /** WorldStateConditionSign: ==, !=, <, <=, >, >=. */
    private static Boolean compareState(Condition c, int state) {
        return switch (c.value2()) {
            case 1 -> state == c.value3();
            case 2 -> state != c.value3();
            case 3 -> state < c.value3();
            case 4 -> state <= c.value3();
            case 5 -> state > c.value3();
            case 6 -> state >= c.value3();
            default -> null;
        };
    }

    private static Boolean deadOrAway(Condition c, Entity target, GameMap map, Entity source) {
        Player p = target instanceof Player pl ? pl : null;
        return switch (c.value1()) {
            case 0 -> p == null || !present(p, c.value2(), source);
            case 1 -> p == null || (p.group == null ? List.of(p) : p.group.members).stream()
                    .noneMatch(m -> present(m, c.value2(), source));
            case 2 -> ScriptSpace.instanced(map)
                    && map.players.values().stream().noneMatch(m -> present(m, c.value2(), source));
            case 3 -> !(source instanceof Creature cr) || !cr.alive();
            default -> null;
        };
    }

    private static boolean present(Player p, int range, Entity source) {
        return p.alive() && !p.gmMode && (range == 0 || source == null
                || p.mapId == source.mapId && ScriptSpace.distance(p, source) <= range);
    }
}
