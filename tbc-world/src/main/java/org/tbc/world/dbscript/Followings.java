package org.tbc.world.dbscript;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.HelpCall;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

/**
 * CreatureLinkingHolder::SetFollowing: a bodyguard walks with its master and keeps the place that it has beside it at
 * their spawns, while neither of them fights. Without a living master it stays where it is.
 */
public final class Followings {
    private static final int WALK_EVERY_MS = 1_000;

    private Followings() {
    }

    public static void tick(World world, GameMap map, Creature c) {
        HelpCall own = c.helpCall;
        long now = world.nowMs();
        if (now < own.nextWalkMs || c.evading || c.staysBehind || c.talk != null || c.motion.type() == MotionMaster.HOME) {
            return;
        }
        own.nextWalkMs = now + WALK_EVERY_MS;
        Creature leader = map.creatures.get(own.leader.guid);
        if (leader == null || !leader.alive() || leader.inCombat || leader.evading) {
            return;
        }
        if (c.movementType != MotionMaster.IDLE) {
            c.movementType = MotionMaster.IDLE;
            c.motion.moveIdle();
        }
        float[] at = Formation.soon(leader, Float.isNaN(own.leaderHeading) ? leader.o : own.leaderHeading);
        own.leaderHeading = at[3];
        double east = c.spawnX - leader.spawnX;
        double north = c.spawnY - leader.spawnY;
        double[] spot = {Math.atan2(north, east) - leader.spawnO, Math.hypot(east, north)};
        Formation.keepUp(world, map, c, leader, spot, at);
        c.post = new Creature.Post(c.x, c.y, c.z, c.o);
    }
}
