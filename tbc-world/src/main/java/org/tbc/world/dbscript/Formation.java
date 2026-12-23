package org.tbc.world.dbscript;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.content.SpawnGroupRotation;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;

import java.util.List;

/**
 * A spawn group that a script puts behind a leader (SpawnGroupFormationType). Members walk to their place beside
 * or behind the leader while nobody fights. Rebuild: the shapes 3 to 6 all use the wedge of shape 3.
 */
public final class Formation {
    private static final int SINGLE_FILE = 1;
    private static final int SIDE_BY_SIDE = 2;
    private static final int UPDATE_MS = 1_000;
    /** A member this close to its place stands still. */
    private static final float CLOSE_ENOUGH = 1.5f;
    private static final float MAX_SPEED = 2f * UpdateBuilder.RUN;

    private final Creature leader;
    private final SpawnGroups.Group group;
    private final int shape;
    private final float spread;
    private int waitMs;

    Formation(Creature leader, SpawnGroups.Group group, int shape, float spread) {
        this.leader = leader;
        this.group = group;
        this.shape = shape;
        this.spread = spread;
    }

    private List<Creature> members(GameMap map) {
        return SpawnGroupRotation.creatures(map, group).stream().filter(c -> c != leader).toList();
    }

    void tick(GameMap map, int diff) {
        waitMs -= diff;
        if (waitMs > 0) {
            return;
        }
        waitMs = UPDATE_MS;
        if (!leader.alive() || leader.inCombat || leader.evading) {
            return;
        }
        int place = 0;
        for (Creature c : members(map)) {
            place++;
            if (c.alive() && !c.inCombat && !c.evading && c.motion.type() != MotionMaster.HOME) {
                follow(c, place);
            }
        }
    }

    private void follow(Creature c, int place) {
        double side = (place & 1) == 0 ? -1 : 1;
        double angle = switch (shape) {
            case SINGLE_FILE -> Math.PI;
            case SIDE_BY_SIDE -> side * Math.PI / 2;
            default -> Math.PI - side * Math.PI / 4;
        };
        double away = spread * (shape == SINGLE_FILE ? place : (place - 1) / 2 + 1);
        float x = leader.x + (float) (Math.cos(leader.o + angle) * away);
        float y = leader.y + (float) (Math.sin(leader.o + angle) * away);
        double left = Math.hypot(x - c.x, y - c.y);
        if (left > CLOSE_ENOUGH) {
            float speed = (float) Math.min(MAX_SPEED, Math.max(UpdateBuilder.WALK, left * 1000 / UPDATE_MS));
            c.motion.movePoint(x, y, leader.z, Float.NaN, speed);
        }
    }

    void disband(GameMap map) {
        members(map).stream().filter(c -> c.alive() && !c.inCombat).forEach(Creature::startOocMotion);
    }
}
