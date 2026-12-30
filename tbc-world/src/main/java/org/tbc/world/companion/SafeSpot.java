package org.tbc.world.companion;

import org.tbc.world.ai.Waypoint;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.SurfaceResult;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Looks for a place near the tank where nothing hurts: no burning ground, no enemy that can strike or cleave, nobody
 * who sleeps.
 *
 * <p>Changes when: something else makes a place dangerous.
 * <p>Works with: {@link HealerUnderAttack} (runs to it), {@code GroundAreas} (burning ground), {@link SurfaceQuery}
 * (whether one can stand there), {@link CompanionApproach} (whether there is a way).
 */
final class SafeSpot {
    /** Out of a blow, a Cleave and a Whirlwind of 8 yards. */
    static final float OUT_OF_REACH = 10f;
    private static final float TOO_CLOSE = 8f;
    private static final float ASLEEP = 20f;
    private static final float[] FROM_TANK = {10f, 12f, 14f};
    private static final float NEAREST_TO_TANK = 8f;
    private static final float TANK_LEFT = 20f;
    private static final int TURN = 30;
    private static final int PATHS = 8;
    private static final float ARRIVES = 1.5f;
    private static final float LONGEST_RUN = 60f;

    private SafeSpot() {
    }

    /** null = nowhere. {@code hunters} come along, so they do not count. */
    static Waypoint near(World world, Player owner, Creature body, Unit tank, List<Creature> hunters) {
        List<Creature> others = others(world, body, tank, hunters);
        double here = body.distance2d(tank);
        if (here >= NEAREST_TO_TANK && here <= FROM_TANK[FROM_TANK.length - 1]
                && harmless(world, owner, body, others, body.x, body.y, OUT_OF_REACH) && sees(world, tank, body.x, body.y, body.z)) {
            return new Waypoint(body.x, body.y, body.z);
        }
        return spots(world, body, tank).stream()
                .filter(at -> harmless(world, owner, body, others, at.x(), at.y(), OUT_OF_REACH) && sees(world, tank, at.x(), at.y(), at.z()))
                .sorted(Comparator.comparingDouble(at -> Math.hypot(at.x() - body.x, at.y() - body.y))).limit(PATHS)
                .filter(at -> CompanionApproach.leadsTo(world, body, at.x(), at.y(), at.z(), ARRIVES, LONGEST_RUN))
                .findFirst().orElse(null);
    }

    /** A little less strict than the choice, or it would run up and down. */
    static boolean stillGood(World world, Player owner, Creature body, Waypoint at, Unit tank, List<Creature> hunters) {
        return Math.hypot(tank.x - at.x(), tank.y - at.y()) <= TANK_LEFT
                && harmless(world, owner, body, others(world, body, tank, hunters), at.x(), at.y(), TOO_CLOSE);
    }

    private static List<Creature> others(World world, Creature body, Unit tank, List<Creature> hunters) {
        return world.mapOf(body).nearbyCreatures(tank, TANK_LEFT + ASLEEP).stream()
                .filter(c -> c.alive() && c != body && !hunters.contains(c)).toList();
    }

    private static List<Waypoint> spots(World world, Creature body, Unit tank) {
        SurfaceQuery surfaces = world.surfaces();
        List<Waypoint> out = new ArrayList<>();
        for (float yards : FROM_TANK) {
            for (int turn = 0; turn < 360; turn += TURN) {
                float x = tank.x + (float) Math.cos(Math.toRadians(turn)) * yards;
                float y = tank.y + (float) Math.sin(Math.toRadians(turn)) * yards;
                SurfaceResult ground = surfaces.query(body.mapId, x, y, tank.z, body.inhabitType);
                if (!ground.blocksGroundMove()) {
                    out.add(new Waypoint(x, y, SurfaceQuery.resolveOrHint(ground, tank.z)));
                }
            }
        }
        return out;
    }

    private static boolean sees(World world, Unit tank, float x, float y, float z) {
        return world.surfaces().lineOfSight().clear(tank.mapId, x, y, z, tank.x, tank.y, tank.z);
    }

    private static boolean harmless(World world, Player owner, Creature body, List<Creature> others, float x, float y, float room) {
        return !world.spells.rules.ground.burns(world.spells, world.mapOf(body), body, x, y)
                && others.stream().noneMatch(c -> Math.hypot(c.x - x, c.y - y) < danger(world, owner, c, room));
    }

    /** How far {@code c} is to be kept away, 0 for who is no enemy. */
    private static float danger(World world, Player owner, Creature c, float room) {
        if (c.victim != 0 && CompanionTargets.defends(owner, c.victim)) {
            SpellInfo casting = world.spells.catalog.info(c.castingSpell());
            boolean aroundItself = casting != null && casting.maxRange() <= 0f && world.spells.rules.area.covers(casting.id());
            return aroundItself ? Math.max(room, world.spells.rules.area.radius(casting.id())) : room;
        }
        return !c.inCombat && world.factions.isHostile(c, owner) ? ASLEEP : 0f;
    }
}
