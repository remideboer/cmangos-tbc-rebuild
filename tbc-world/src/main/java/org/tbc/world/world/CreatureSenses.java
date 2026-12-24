package org.tbc.world.world;

import org.tbc.world.ai.EventAi;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/** What an EventAI row finds around its creature: friends in need, enemies at a distance, a victim that casts. */
final class CreatureSenses {
    /** Two combat reaches, generously. */
    static final double REACH_SEARCH = 20;
    private static final int CROWD_CONTROLLED = Unit.UNIT_FLAG_CONFUSED | Unit.UNIT_FLAG_FLEEING | Unit.UNIT_FLAG_STUNNED;

    private CreatureSenses() {
    }

    /** WorldObject::GetDistance with DIST_CALC_COMBAT_REACH, on the flat. */
    static double gap(Unit a, Unit b) {
        return Math.max(0, a.distance2d(b) - a.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)
                - b.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH));
    }

    static boolean assists(World world, Creature c, Creature friend) {
        return friend == c || (friend.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                & (Unit.UNIT_FLAG_UNINTERACTIBLE | Unit.UNIT_FLAG_IMMUNE_TO_NPC)) == 0
                && world.factions.isFriend(c, friend);
    }

    /** Unit::IsNonMeleeSpellCasted. */
    static boolean casting(World world, Unit u) {
        return u instanceof Player p ? world.spells.castingSpell(p) != 0 : u instanceof Creature c && c.busyCasting();
    }

    /** FriendlyEligibleDispelInRangeCheck without a dispel type, as EventAI calls it. */
    static Unit heldFriend(World world, GameMap map, Creature c, double radius) {
        return friend(world, map, c, radius, f -> f.inCombat && (f.rooted() || f.slowed()
                || (f.getInt(UpdateFields.UNIT_FIELD_FLAGS) & CROWD_CONTROLLED) != 0));
    }

    /** FriendlyMissingBuffInRange: the range is that of the spell, not the radius of the row. */
    static Unit friendWithout(World world, GameMap map, Creature c, int spell, boolean inCombat) {
        SpellEngine.SpellInfo sp = world.spells.info(spell);
        return friend(world, map, c, sp == null ? 0 : sp.maxRange(),
                f -> (f.inCombat || !inCombat) && !f.hasAura(spell));
    }

    /** The nearest one, so the creature itself comes first. */
    private static Unit friend(World world, GameMap map, Creature c, double radius, Predicate<Creature> wanted) {
        return map.nearbyCreatures(c, radius + REACH_SEARCH).stream()
                .filter(f -> f == c || gap(c, f) <= radius)
                .filter(f -> f.alive() && wanted.test(f) && assists(world, c, f))
                .min(Comparator.comparingDouble(c::distance2d)).orElse(null);
    }

    static Unit hatedWithin(World world, GameMap map, Creature c, int min, int max) {
        List<Unit> fit = hated(world, map, c).stream().filter(u -> gap(c, u) >= min && gap(c, u) <= max).toList();
        return fit.isEmpty() ? null : fit.get(ThreadLocalRandom.current().nextInt(fit.size()));
    }

    /** The living units it is angry at, the most hated one first. */
    static List<Unit> hated(World world, GameMap map, Creature c) {
        return c.threatManager.guids().stream().map(guid -> world.unitByGuid(map, guid))
                .filter(u -> u != null && u.alive())
                .sorted(Comparator.comparingDouble((Unit u) -> -c.threatManager.threatOf(u)))
                .toList();
    }

    static Unit related(World world, GameMap map, Creature c, Unit invoker, int targetType) {
        return switch (targetType) {
            case EventAi.TARGET_INVOKER_OWNER -> {
                Player owner = invoker instanceof Creature pet
                        ? map.players.get(pet.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY)) : null;
                yield owner != null ? owner : invoker;
            }
            case EventAi.TARGET_SPAWNER -> summoner(world, map, c);
            default -> map.players.get(c.taggedBy);
        };
    }

    static Unit summoner(World world, GameMap map, Creature c) {
        long guid = c.spawner != 0L ? c.spawner : c.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY);
        return world.unitByGuid(map, guid != 0L ? guid : c.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
    }
}
