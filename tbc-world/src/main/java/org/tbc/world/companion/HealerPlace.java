package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.companion.role.CompanionActionSelector;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.SurfaceResult;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps a healer at a distance in a fight: near enough to heal, out of reach of the enemy, and in sight of who needs
 * it (D-92). docs/features/companion-healer-stands-back.md
 *
 * <p>Changes when: a healer has to stand somewhere else.
 * <p>Works with: {@link CompanionBehavior} (asks before it walks to an enemy), {@link CompanionActionSelector} (how
 * far its heals reach), {@link CompanionApproach} (a way around a wall), {@link SurfaceQuery} (whether it can stand
 * there), {@link MotionMaster} (goes there).
 */
final class HealerPlace {
    /** An engaged enemy closer than this makes it step back. */
    static final float TOO_CLOSE = 10f;
    static final float AWAY = 18f;
    /** An enemy that is not fighting yet is left alone. */
    static final float ASLEEP = 20f;
    private static final float LONGEST_STEP = 40f;
    private static final float ARRIVES = 1.5f;
    /** Parts of the reach of its heals: where it starts to walk, and where it stops. */
    private static final float TOO_FAR = 0.9f;
    private static final float NEAR_ENOUGH = 0.75f;
    private static final float USUAL_REACH = 40f;
    private static final float WALK_UP_TO = 2f;
    /** Nearest to its own side first. */
    private static final int[] TURNS = {0, 30, -30, 60, -60, 90, -90, 120, -120};

    private HealerPlace() {
    }

    private static boolean healer(Player owner, long target) {
        return owner.companion.role() == CompanionRole.HEALER && owner.companion.orderedFoe != target;
    }

    /** It keeps out of the blows, instead of going for {@code target}. */
    static boolean staysBack(World world, Player owner, long target) {
        return healer(owner, target) && !CompanionActionSelector.attacks(world, owner);
    }

    /** The friend it has to walk to before it can heal, or null. */
    static Unit wounded(World world, Player owner, Creature body, long target) {
        Companion companion = owner.companion;
        if (!healer(owner, target) || companion.requestedSpellId() != 0 || companion.isCasting() || !follows(owner)) {
            return null;
        }
        Unit friend = CompanionActionSelector
                .friendOutOfReach(world, owner, body, CompanionApproach.MAX_DETOUR_YARDS).orElse(null);
        if (friend != null && CompanionApproach.walksUpTo(world, companion, body, friend)) {
            return friend;
        }
        if (!staysBack(world, owner, target)) {
            halt(world, owner, body);
        }
        return null;
    }

    private static boolean follows(Player owner) {
        return owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW;
    }

    /** In the fight for everyone who looks, but without a swing. */
    static void enter(World world, Player owner, Companion companion, Creature body, Creature prey) {
        if (companion.standsBack && body.inCombat && body.victim == prey.guid) {
            return;
        }
        if (!companion.standsBack && body.inCombat && body.victim != 0) {
            CompanionBehavior.sendToViewers(world, owner, body, Opcodes.SMSG_ATTACKSTOP,
                    CombatPackets.encodeAttackStop(body.guid, body.victim, false));
        }
        companion.standsBack = true;
        CompanionBehavior.holdCombatFlags(body, prey);
        var seen = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, UpdateFields.UNIT_FIELD_TARGET,
                UpdateFields.UNIT_FIELD_TARGET + 1, UpdateFields.UNIT_FIELD_FLAGS));
        CompanionBehavior.sendToViewers(world, owner, body, seen.opcode(), seen.payload());
    }

    static void walkTo(World world, Player owner, Companion companion, Creature body, Unit friend, int diff) {
        if (body.motion.type() != MotionMaster.CHASE || body.motion.target() != friend) {
            halt(world, owner, body);
            body.motion.moveChase(friend, WALK_UP_TO);
        }
        CompanionBehavior.advanceChase(world, owner, body, diff);
    }

    /** Near enough to heal whoever takes the blows, and not where they fall. */
    static void keep(World world, Player owner, Companion companion, Creature body, Creature prey, int diff) {
        if (!follows(owner)) {
            halt(world, owner, body);
            return;
        }
        if (body.motion.type() == MotionMaster.POINT) {
            CompanionBehavior.advanceChase(world, owner, body, diff);
            return;
        }
        Unit friend = underAttack(world, owner, body, prey);
        float reach = reach(world, owner);
        boolean walking = body.motion.type() == MotionMaster.CHASE && body.motion.target() == friend;
        if (!within(world, body.x, body.y, body.z, friend, reach * (walking ? NEAR_ENOUGH : TOO_FAR))) {
            if (CompanionApproach.walksUpTo(world, companion, body, friend)) {
                walkTo(world, owner, companion, body, friend, diff);
                return;
            }
        }
        halt(world, owner, body);
        GameMap map = world.mapOf(body);
        if (pressed(map, owner, body, prey) && world.nowMs() >= companion.noPlaceUntilMs) {
            if (stepsBack(world, map, owner, body, prey, friend, reach)) {
                CompanionBehavior.advanceChase(world, owner, body, diff);
            } else {
                companion.noPlaceUntilMs = world.nowMs() + CompanionApproach.RETRY_MS;
            }
        }
    }

    private static float reach(World world, Player owner) {
        float reach = CompanionActionSelector.healReach(world, owner);
        return reach <= 0f ? USUAL_REACH : Math.min(USUAL_REACH, reach);
    }

    /** The friend that most enemies hit, of equals the one that {@code prey} hits; or else the player. */
    private static Unit underAttack(World world, Player owner, Creature body, Creature prey) {
        Map<Long, Integer> blows = new HashMap<>();
        count(blows, owner, body, prey, 1);
        world.mapOf(body).nearbyCreatures(prey, USUAL_REACH).stream().filter(Creature::alive)
                .forEach(c -> count(blows, owner, body, c, 2));
        return blows.entrySet().stream().max(Map.Entry.comparingByValue())
                .map(most -> CompanionBehavior.resolveCastUnit(world, owner, body, most.getKey()))
                .filter(Unit::alive).orElse(owner);
    }

    private static void count(Map<Long, Integer> blows, Player owner, Creature body, Creature foe, int weight) {
        if (foe.victim != 0 && foe.victim != body.guid && CompanionBehavior.defends(owner, foe.victim)) {
            blows.merge(foe.victim, weight, Integer::sum);
        }
    }

    private static boolean within(World world, float x, float y, float z, Unit friend, float yards) {
        return Math.hypot(friend.x - x, friend.y - y) <= yards
                && world.surfaces().lineOfSight().clear(friend.mapId, x, y, z, friend.x, friend.y, friend.z);
    }

    /** An enemy is close, and none is after the healer itself: that one would only come along. */
    private static boolean pressed(GameMap map, Player owner, Creature body, Creature prey) {
        List<Creature> around = map.nearbyCreatures(body, AWAY);
        return around.stream().noneMatch(c -> c.alive() && c.victim == body.guid)
                && around.stream().anyMatch(c -> body.distance2d(c) < TOO_CLOSE && engaged(owner, c, prey));
    }

    private static boolean engaged(Player owner, Creature c, Creature prey) {
        return c.alive() && (c == prey || c.victim != 0 && CompanionBehavior.defends(owner, c.victim));
    }

    private static boolean stepsBack(World world, GameMap map, Player owner, Creature body, Creature prey, Unit friend,
            float reach) {
        SurfaceQuery surfaces = world.surfaces();
        double away = Math.atan2(body.y - prey.y, body.x - prey.x);
        List<Creature> around = map.nearbyCreatures(prey, AWAY + ASLEEP);
        for (int turn : TURNS) {
            double angle = away + Math.toRadians(turn);
            float x = prey.x + (float) Math.cos(angle) * AWAY;
            float y = prey.y + (float) Math.sin(angle) * AWAY;
            SurfaceResult ground = surfaces.query(body.mapId, x, y, body.z, body.inhabitType);
            float z = SurfaceQuery.resolveOrHint(ground, body.z);
            if (!ground.blocksGroundMove() && within(world, x, y, z, friend, reach * TOO_FAR)
                    && around.stream().noneMatch(c -> inTheWay(world, owner, c, prey, Math.hypot(c.x - x, c.y - y)))
                    && CompanionApproach.leadsTo(world, body, x, y, z, ARRIVES, LONGEST_STEP)) {
                body.motion.movePoint(x, y, z, Float.NaN, UpdateBuilder.RUN);
                return true;
            }
        }
        return false;
    }

    private static boolean inTheWay(World world, Player owner, Creature c, Creature prey, double yards) {
        if (engaged(owner, c, prey)) {
            return yards < TOO_CLOSE;
        }
        return c.alive() && !c.inCombat && yards < ASLEEP && world.factions.isHostile(c, owner);
    }

    /** Ends a walk to a friend or to a better place; the client sees it stop. */
    static void halt(World world, Player owner, Creature body) {
        boolean toFriend = body != null && body.motion.type() == MotionMaster.CHASE
                && body.motion.target() != null && CompanionOrders.friend(owner, body.motion.target());
        if (toFriend || body != null && body.motion.type() == MotionMaster.POINT) {
            float x = body.x;
            float y = body.y;
            byte[] stop = body.motion.stop(body, world.surfaces());
            world.mapOf(body).reindex(body, x, y);
            CompanionBehavior.broadcastMove(world, owner, body, stop);
        }
    }
}
