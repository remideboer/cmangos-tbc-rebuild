package org.tbc.world.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.world.Deviation;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Speeds;
import org.tbc.world.map.GameMap;

/**
 * Custom: on foot and at peace a character runs at a speed between walking and running, so that there is time to look
 * around. docs/features/calm-pace.md
 */
public final class CalmPace {
    public static final String SPEED = "CalmPace.Speed";
    public static final String WALK_SPEED = "CalmPace.WalkSpeed";
    /** Halfway between walking (2.5) and running (7). */
    public static final float DEFAULT_SPEED = 4.75f;
    /** Running backwards is 4.5: any slower and going back would be the faster way. A walk is never faster than a run. */
    private static final float SLOWEST_RUN = 4.5f;
    private static final float SLOWEST_WALK = 1f;
    private static final Logger log = LoggerFactory.getLogger(CalmPace.class);

    private static volatile float speed = DEFAULT_SPEED;
    private static volatile float walk = Speeds.BASE_WALK_SPEED;

    private CalmPace() {
    }

    public static void configure(Conf conf) {
        speed(asked(conf, SPEED, DEFAULT_SPEED));
        walk(asked(conf, WALK_SPEED, Speeds.BASE_WALK_SPEED));
        // The client tests read these lines: the time that a walk takes depends on it.
        log.info("Setting: {} is {}", SPEED, speed);
        log.info("Setting: {} is {}", WALK_SPEED, walk);
    }

    private static float asked(Conf conf, String key, float otherwise) {
        try {
            float asked = Float.parseFloat(conf.get(key, String.valueOf(otherwise)).trim());
            return Float.isNaN(asked) ? otherwise : asked;
        } catch (NumberFormatException e) {
            return otherwise;
        }
    }

    public static void speed(float yardsPerSecond) {
        speed = Math.clamp(yardsPerSecond, SLOWEST_RUN, Speeds.BASE_RUN_SPEED);
    }

    public static void walk(float yardsPerSecond) {
        walk = Math.clamp(yardsPerSecond, SLOWEST_WALK, SLOWEST_RUN);
    }

    /** Every step of the world: a fight, an escort that runs or a release of the spirit changes it at once. */
    static void step(GameMap map, Player p) {
        boolean calm = Deviation.CALM_PACE.on() && !p.inCombat && p.alive() && p.bgTypeId == 0 && !map.escorts.hurry(p);
        p.speeds.footPace(calm ? speed / Speeds.BASE_RUN_SPEED : 1f);
        // Nobody gets away from a slow by walking.
        p.speeds.walkSpeed(Math.min(walk, Math.max(Speeds.BASE_WALK_SPEED, p.runSpeed())));
    }
}
