package org.tbc.world.routine;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.routine.GuardPostSpec.Place;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

/**
 * Two guards at one post. Exactly one is on duty; the relief takes over on arrival, not before. Every check compares
 * where each guard is with where he is due, so a fight, a death or a respawn needs no separate handling.
 *
 * <p>Changes when: the relief of the guard goes in another way.
 * <p>Works with: {@link GuardPostSpec} (the authored post), {@code MotionMaster} (walks the guards),
 * {@link GuardPostService} (has all posts).
 */
final class GuardPost {
    /** The relief stops here and both salute. */
    private static final float SALUTE_YARDS = 2f;
    /** Emotes.dbc, CMaNGOS EMOTE_ONESHOT_SALUTE. */
    private static final int EMOTE_ONESHOT_SALUTE = 66;
    private static final int SALUTE_MS = 3_000;
    private static final double AT_PLACE_YARDS = 0.5;

    final GuardPostSpec spec;
    private final Place salute;
    /** Where each guard was last sent. */
    private final Place[] sentTo = new Place[2];
    private int onDuty;
    private boolean reliefUnderWay;
    private long servedMs;
    private int saluteLeftMs;

    GuardPost(GuardPostSpec spec) {
        this.spec = spec;
        Place post = spec.post();
        double dx = spec.rest().x() - post.x();
        double dy = spec.rest().y() - post.y();
        double share = Math.min(1, SALUTE_YARDS / Math.max(0.01, Math.hypot(dx, dy)));
        this.salute = new Place((float) (post.x() + dx * share), (float) (post.y() + dy * share), post.z(),
                (float) Math.atan2(-dy, -dx));
    }

    void relieveNow() {
        servedMs = spec.shiftMs();
    }

    long nextReliefMs() {
        return Math.max(0, spec.shiftMs() - servedMs);
    }

    boolean reliefUnderWay() {
        return reliefUnderWay;
    }

    int guardOnDuty() {
        return spec.guards().get(onDuty);
    }

    void check(World world, GameMap map, Creature[] guards, int passedMs) {
        Creature duty = guards[onDuty];
        Creature other = guards[1 - onDuty];
        boolean seen = seen(map, guards);
        CreatureCasts show = new CreatureCasts(world, map);
        servedMs += passedMs;
        saluteLeftMs = Math.max(0, saluteLeftMs - passedMs);

        reliefUnderWay = free(other) && (reliefUnderWay || servedMs >= spec.shiftMs());
        if (free(other) && !duty.alive()) {
            takeOver();
        } else if (reliefUnderWay && !seen) {
            takeOver();
        } else if (reliefUnderWay && at(other, salute)) {
            if (free(duty)) {
                show.emote(other, EMOTE_ONESHOT_SALUTE);
                show.emote(duty, EMOTE_ONESHOT_SALUTE);
                saluteLeftMs = SALUTE_MS;
            }
            takeOver();
        }

        for (int i = 0; i < guards.length; i++) {
            Creature guard = guards[i];
            if (!free(guard)) {
                sentTo[i] = null;
                stand(guard, show, Posture.UNIT_STAND_STATE_STAND);
            } else if (saluteLeftMs == 0) {
                Place due = i == onDuty ? spec.post() : reliefUnderWay ? salute : spec.rest();
                send(map, show, i, guard, due, seen);
            }
        }
    }

    private void takeOver() {
        onDuty = 1 - onDuty;
        servedMs = 0;
        reliefUnderWay = false;
    }

    private void send(GameMap map, CreatureCasts show, int i, Creature guard, Place due, boolean seen) {
        if (at(guard, due) && guard.motion.type() == MotionMaster.IDLE) {
            sentTo[i] = due;
            stand(guard, show, due == spec.rest() ? Posture.UNIT_STAND_STATE_SIT : Posture.UNIT_STAND_STATE_STAND);
            return;
        }
        if (guard.talk != null) {
            return;
        }
        stand(guard, show, Posture.UNIT_STAND_STATE_STAND);
        if (!seen) {
            float x = guard.x;
            float y = guard.y;
            guard.motion.moveIdle();
            guard.relocate(due.x(), due.y(), due.z(), due.o());
            map.reindex(guard, x, y);
        } else if (sentTo[i] != due || guard.motion.type() == MotionMaster.IDLE) {
            guard.motion.movePoint(due.x(), due.y(), due.z(), due.o(), UpdateBuilder.WALK);
        }
        sentTo[i] = due;
    }

    private static void stand(Creature guard, CreatureCasts show, int state) {
        if (guard.posture.standState() != state) {
            guard.posture.applyStandState(state);
            show.show(guard, UpdateFields.UNIT_FIELD_BYTES_1);
        }
    }

    /** Alive, and no fight or return from one: those always come first. */
    private static boolean free(Creature c) {
        return c.alive() && !c.inCombat && !c.evading && c.motion.type() != MotionMaster.HOME
                && c.motion.type() != MotionMaster.CHASE;
    }

    private static boolean at(Creature c, Place p) {
        return Math.hypot(c.x - p.x(), c.y - p.y()) <= AT_PLACE_YARDS;
    }

    /** A player who could see a guard now, or one of the places he may appear at. */
    private boolean seen(GameMap map, Creature[] guards) {
        return map.players().stream().anyMatch(p -> p.distance2d(guards[0]) <= GameMap.VISIBILITY
                || p.distance2d(guards[1]) <= GameMap.VISIBILITY
                || Math.hypot(p.x - spec.post().x(), p.y - spec.post().y()) <= GameMap.VISIBILITY
                || Math.hypot(p.x - spec.rest().x(), p.y - spec.rest().y()) <= GameMap.VISIBILITY);
    }
}
