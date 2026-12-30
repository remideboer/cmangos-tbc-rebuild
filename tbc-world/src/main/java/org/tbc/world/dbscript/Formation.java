package org.tbc.world.dbscript;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.SpawnGroupRotation;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * A spawn group that walks together (FormationData): the leader walks its path, the others keep their place around
 * it while nobody of them fights. The first member alive leads, so a fallen leader is succeeded, and takes the lead
 * again when it is back. A script can name the leader itself. Rebuild: no random variation of the places.
 *
 * <p>Changes when: a group has to walk in another shape, or be led by another member.
 * <p>Works with: {@code MapSpawns} (makes one for a group), {@link SpawnGroups} (shape and members),
 * {@link MotionMaster} (moves them), {@link Followings} (a bodyguard, which is not a formation), {@link SurfaceQuery}
 * (the ground under a place).
 */
public final class Formation {
    private static final int LOOSE = 0;
    private static final int SINGLE_FILE = 1;
    private static final int SIDE_BY_SIDE = 2;
    private static final int LIKE_GEESE = 3;
    private static final int FANNED_OUT_BEHIND = 4;
    private static final int FANNED_OUT_IN_FRONT = 5;
    /** MovementType LINEAR_WP: to the end of the path and back again. */
    private static final int THERE_AND_BACK = 4;
    private static final int UPDATE_MS = 1_000;
    /** A walk lasts a little longer than the wait for the next one, so nobody halts in between. */
    private static final float WALK_SECONDS = 1.25f;
    /** A member this close to its place stands still. */
    private static final float CLOSE_ENOUGH = 0.5f;
    /** FormationMovementGenerator: how far behind it runs, and how far it is put back beside the leader. */
    private static final float RUN_AFTER = 3f;
    private static final float LOST = 200f;
    private static final float FASTER = 1.5f;
    /** Yards between the members of the loose shape; CMaNGOS takes three model widths. */
    private static final float LOOSE_GAP = 1.2f;
    /** Loose shape per member: rows of {@link #LOOSE_GAP} further back, and to the left (1) or right (-1). */
    private static final int[][] LOOSE_PLACES = {{1, 1}, {1, -1}, {2, 0}, {3, 0}, {2, 1}, {2, -1}, {3, 1}, {3, -1}};

    private final boolean scripted;
    private final SpawnGroups.Group group;
    private final SpawnGroups.Shape shape;
    private final List<WaypointNode> path;
    private Creature leader;
    private float heading;
    private int waitMs;

    /** {@code leader} null: the first member alive, which walks {@code path}. */
    Formation(Creature leader, SpawnGroups.Group group, SpawnGroups.Shape shape, List<WaypointNode> path) {
        this.scripted = leader != null;
        this.leader = leader;
        this.heading = leader == null ? 0f : leader.o;
        this.group = group;
        this.shape = shape;
        this.path = path;
    }

    /** The formations of spawn_group_formation, when the creatures of the map have been placed. */
    public static void assemble(ObjectMgr mgr, GameMap map) {
        for (SpawnGroups.Group g : mgr.spawnGroups.all()) {
            List<Creature> members = g.formation == null ? List.of() : SpawnGroupRotation.creatures(map, g);
            if (members.size() > 1) {
                members.stream().skip(1).forEach(c -> c.movementType = MotionMaster.IDLE);
                members.stream().skip(1).forEach(c -> c.motion.moveIdle());
                Formation f = new Formation(null, g, g.formation, route(mgr.waypoints.sharedPath(g.formation.pathId()),
                        g.formation.movementType()));
                map.formations.put(g.id, f);
                f.succession(members);
            }
        }
    }

    private static List<WaypointNode> route(List<WaypointNode> path, int movementType) {
        if (movementType != THERE_AND_BACK || path.size() < 3) {
            return path;
        }
        List<WaypointNode> both = new ArrayList<>(path);
        both.addAll(path.subList(1, path.size() - 1).reversed());
        return List.copyOf(both);
    }

    void tick(World world, GameMap map, int diff) {
        waitMs -= diff;
        if (waitMs > 0) {
            return;
        }
        waitMs = UPDATE_MS;
        List<Creature> members = SpawnGroupRotation.creatures(map, group);
        if (!scripted) {
            succession(members);
        }
        if (leader == null || !leader.alive() || leader.inCombat || leader.evading
                || map.nearbyPlayers(leader, GameMap.VISIBILITY).isEmpty()) {
            return;
        }
        float[] at = soon(leader, heading);
        heading = at[3];
        int place = 0;
        for (Creature c : members) {
            if (c == leader) {
                continue;
            }
            place++;
            if (!c.alive()) {
                c.post = null;
            } else if (!c.inCombat && !c.evading && !c.staysBehind && c.talk == null && c.motion.type() != MotionMaster.HOME) {
                keepUp(world, map, c, leader, spot(place, members.size() - 1), at);
                c.post = new Creature.Post(c.x, c.y, c.z, c.o);
            }
        }
    }

    /** Where {@code leader} is when the next walk ends; a standing one keeps its last {@code heading}. */
    static float[] soon(Creature leader, float heading) {
        return leader.motion.walkingSpeed() > 0f ? leader.motion.ahead(WALK_SECONDS)
                : new float[] {leader.x, leader.y, leader.z, heading};
    }

    /** The leader fell or is back: the first one alive goes on along the path. */
    private void succession(List<Creature> members) {
        Creature first = members.stream().filter(Creature::alive).findFirst().orElse(null);
        if (first == leader || first == null) {
            return;
        }
        Creature before = leader;
        leader = first;
        leader.post = null;
        heading = leader.o;
        if (before != null) {
            before.movementType = MotionMaster.IDLE;
            if (before.alive() && !before.inCombat && !before.evading) {
                before.motion.moveIdle();
            }
        }
        if (path.isEmpty()) {
            return;
        }
        boolean isBack = before != null && before.alive();
        leader.motion.continuePath(path, before == null || isBack ? 0 : before.motion.waypointIndex());
        leader.movementType = MotionMaster.WAYPOINT;
        leader.waypointPath = path;
        if (!leader.inCombat && !leader.evading) {
            leader.startOocMotion();
        }
    }

    /** FormationData::FixSlotsPositions: angle to the heading of the leader, and yards. */
    private double[] spot(int place, int followers) {
        double side = (place & 1) == 0 ? -1 : 1;
        double row = shape.spread() * ((place - 1) / 2 + 1);
        double share = Math.PI / followers * (place - 1);
        return switch (shape.type()) {
            case LOOSE -> {
                int[] at = place <= LOOSE_PLACES.length ? LOOSE_PLACES[place - 1] : new int[] {place / 2, 0};
                double back = shape.spread() + at[0] * LOOSE_GAP;
                double left = at[1] * LOOSE_GAP;
                yield new double[] {Math.PI - Math.atan2(left, back), Math.hypot(back, left)};
            }
            case SINGLE_FILE -> new double[] {Math.PI, shape.spread() * place};
            case SIDE_BY_SIDE -> new double[] {side * Math.PI / 2, row};
            case LIKE_GEESE -> new double[] {Math.PI - side * Math.PI / 4, row};
            case FANNED_OUT_BEHIND -> new double[] {Math.PI / 2 + share, shape.spread()};
            case FANNED_OUT_IN_FRONT -> new double[] {Math.PI * 3 / 2 + share, shape.spread()};
            default -> new double[] {2 * share, shape.spread()};
        };
    }

    /**
     * One second of walking to the place beside {@code leader}: {@code spot} is an angle to its heading and yards,
     * {@code at} where it is a moment from now and its heading.
     */
    static void keepUp(World world, GameMap map, Creature c, Creature leader, double[] spot, float[] at) {
        float x = at[0] + (float) (Math.cos(at[3] + spot[0]) * spot[1]);
        float y = at[1] + (float) (Math.sin(at[3] + spot[0]) * spot[1]);
        double left = Math.hypot(x - c.x, y - c.y);
        if (left <= CLOSE_ENOUGH) {
            return;
        }
        float z = SurfaceQuery.resolveOrHint(world.surfaces().query(c.mapId, x, y, at[2], c.inhabitType), at[2]);
        if (c.distance2d(leader) > LOST) {
            float oldX = c.x;
            float oldY = c.y;
            ScriptSpace.destroy(map, c);
            c.motion.moveIdle();
            c.relocate(x, y, z, at[3]);
            map.reindex(c, oldX, oldY);
            ScriptSpace.reveal(map, c, world.nowMs());
            return;
        }
        float pace = Math.max(UpdateBuilder.WALK, leader.motion.walkingSpeed());
        boolean behind = c.distance2d(leader) > spot[1] * RUN_AFTER;
        if (behind) {
            c.motion.movePoint(x, y, z, at[3], Math.max(UpdateBuilder.RUN, pace * FASTER));
        } else if (pace > UpdateBuilder.WALK) {
            c.motion.movePoint(x, y, z, at[3], (float) Math.clamp(left / WALK_SECONDS, UpdateBuilder.WALK, pace * FASTER));
        } else {
            c.motion.strollPoint(x, y, z, at[3], (float) Math.clamp(left / WALK_SECONDS, 1f, pace * FASTER));
        }
    }

    void disband(GameMap map) {
        for (Creature c : SpawnGroupRotation.creatures(map, group)) {
            c.post = null;
            if (c != leader && c.alive() && !c.inCombat) {
                c.startOocMotion();
            }
        }
    }
}
