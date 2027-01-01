package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * The enemies of this fight that one companion found no way to, so that it helps against another one meanwhile (D-118).
 *
 * <p>Changes when: a companion gives up an enemy sooner or later, or looks again after another time.
 * <p>Works with: {@link CompanionRegroup} (how long it has been held up), {@link CompanionTargets} (passes these enemies over), {@link CompanionBehavior} (finds out that there is
 * no way), {@link CompanionApproach} (looks whether there is one now).
 */
final class OutOfReach {
    /** So long an enemy counts as out of reach before the companion looks again. */
    static final int LOOKS_AGAIN_MS = 3_000;
    /** After a longer pause it begins anew. */
    private static final int TRIES_ON_MS = 1_000;

    /** By guid, until when. */
    private final Map<Long, Long> enemies = new HashMap<>();
    /** The one it is trying to get to, since when, and when it last tried. */
    private long triedGuid;
    private long triedSinceMs;
    private long triedAtMs;

    /** After the chase of {@code body} took a step: did it find a way? */
    static void look(World world, Player owner, Creature body) {
        if (body.motion.type() != MotionMaster.CHASE || !(body.motion.target() instanceof Creature foe)) {
            return;
        }
        if (body.chaseUnreachable && !MeleeReach.canReachWithMeleeAttack(body, foe)) {
            owner.companion.outOfReach.tried(foe.guid, world.nowMs());
        } else {
            owner.companion.outOfReach.enemies.remove(foe.guid);
        }
    }

    /** The companion wants to go to {@code guid} at this moment, and there is no way. */
    void tried(long guid, long nowMs) {
        if (guid != triedGuid || nowMs - triedAtMs > TRIES_ON_MS) {
            triedGuid = guid;
            triedSinceMs = nowMs;
        }
        triedAtMs = nowMs;
        add(guid, nowMs);
    }

    /** How long it has been trying to get to {@code guid}, without doing anything else. */
    long triedForMs(long guid, long nowMs) {
        return guid == triedGuid && enemies.containsKey(guid) && nowMs - triedAtMs <= TRIES_ON_MS ? nowMs - triedSinceMs : 0;
    }

    private void add(long guid, long nowMs) {
        enemies.put(guid, nowMs + LOOKS_AGAIN_MS);
    }

    void clear() {
        enemies.clear();
    }

    /** Given up, and no way found since; perhaps there is one by now. */
    boolean gaveUp(long guid) {
        return enemies.containsKey(guid);
    }

    /** No way to {@code foe}. Looks from time to time, without a step. */
    boolean holds(World world, Creature body, Creature foe) {
        Long until = enemies.get(foe.guid);
        if (until == null) {
            return false;
        }
        long now = world.nowMs();
        if (now < until) {
            return true;
        }
        LineOfSight los = world.surfaces() == null ? null : world.surfaces().lineOfSight();
        if (CompanionTargets.mayChase(los, body, foe) && CompanionApproach.leadsTo(world, body, foe.x, foe.y, foe.z,
                MeleeReach.meleeRange(body, foe), CompanionApproach.MAX_DETOUR_YARDS)) {
            enemies.remove(foe.guid);
            return false;
        }
        add(foe.guid, now);
        return true;
    }
}
