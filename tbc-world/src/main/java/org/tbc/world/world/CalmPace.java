package org.tbc.world.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.world.Deviation;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

/**
 * Custom: on foot and at peace a character runs at a speed between walking and running, so that there is time to look
 * around. docs/features/calm-pace.md
 */
public final class CalmPace {
    public static final String SPEED = "CalmPace.Speed";
    /** Halfway between walking (2.5) and running (7). */
    public static final float DEFAULT_SPEED = 4.75f;
    /** Running backwards is 4.5: any slower and going back would be the faster way. */
    private static final float SLOWEST = 4.5f;
    private static final Logger log = LoggerFactory.getLogger(CalmPace.class);

    private static volatile float speed = DEFAULT_SPEED;

    private CalmPace() {
    }

    public static void configure(Conf conf) {
        float asked;
        try {
            asked = Float.parseFloat(conf.get(SPEED, String.valueOf(DEFAULT_SPEED)).trim());
        } catch (NumberFormatException e) {
            asked = DEFAULT_SPEED;
        }
        speed(asked);
        // The client tests read this line: the time that a walk takes depends on it.
        log.info("Setting: {} is {}", SPEED, speed);
    }

    public static void speed(float yardsPerSecond) {
        speed = Float.isNaN(yardsPerSecond) ? DEFAULT_SPEED
                : Math.max(SLOWEST, Math.min(Unit.BASE_RUN_SPEED, yardsPerSecond));
    }

    /** Every step of the world: a fight, an escort that runs or a release of the spirit changes it at once. */
    static void step(GameMap map, Player p) {
        boolean calm = Deviation.CALM_PACE.on() && !p.inCombat && p.alive() && p.bgTypeId == 0 && !map.escorts.hurry(p);
        p.footPace(calm ? speed / Unit.BASE_RUN_SPEED : 1f);
    }
}
