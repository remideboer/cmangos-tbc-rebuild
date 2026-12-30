package org.tbc.world.escort;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.tbc.world.escort.EscortPlan.stand;

/**
 * The Balance of Light and Shadow, for the priest's staff: five waves of peasants flee past Scourge archers to Eris
 * Havenfire. Fifty of them have to reach her, and fifteen dead is the end of it (CMaNGOS npc_eris_havenfire).
 *
 * <p>Changes when: this event has to go in another way.
 * <p>Works with: {@link Rivals} (starts it with the quest), {@link Escort} (who counts, and who comes),
 * {@link MotionMaster} (the way of the peasants).
 */
final class SafePassage {
    private static final int INJURED = 14484;
    private static final int PLAGUED = 14485;
    private static final int FOOTSOLDIER = 14486;
    private static final int ARCHER = 14489;
    private static final int ENTER_THE_LIGHT = 23107;
    private static final int BLESSING_OF_NORDRASSIL = 23108;
    private static final int FIRST_WAVE = 11;
    private static final int WAVES = 5;
    private static final int TO_SAVE = 50;
    private static final int TOO_MANY_DEAD = 15;
    private static final int INJURED_PCT = 70;
    private static final int LOOK_MS = 500;
    private static final int AIM_MS = 2_000;
    private static final double BOW_RANGE = 30;
    private static final double THERE = 1.5;
    private static final int STEPS_LEFT_MS = 10_000;
    /** The archers stand that far from her. */
    private static final double BATTLEFIELD = 150;
    private static final float[] FROM = {3360.12f, -3047.79f, 165.26f};
    private static final float[] TO = {3335.0f, -2994.04f, 161.14f};
    private static final float[][] ARCHERS = {
        {3327.42f, -3021.11f, 170.57f, 6.01f}, {3335.4f, -3054.3f, 173.63f, 0.49f},
        {3351.3f, -3079.08f, 178.67f, 1.15f}, {3358.93f, -3076.1f, 174.87f, 1.57f},
        {3371.58f, -3069.24f, 175.20f, 1.99f}, {3369.46f, -3023.11f, 171.83f, 3.69f},
        {3383.25f, -3057.01f, 181.53f, 2.21f}, {3380.03f, -3062.73f, 181.90f, 2.31f}};

    private record Peasant(Creature who, float[] to) {
        void walk(Escort eris) {
            eris.walk(who, to[0], to[1], to[2]);
        }

        boolean safe() {
            return Math.hypot(who.x - to[0], who.y - to[1]) <= THERE;
        }
    }

    private final Escort eris;
    private final List<Creature> archers = new ArrayList<>();
    private final List<Peasant> fleeing = new ArrayList<>();
    private int waves;
    private int saved;
    private int dead;
    private boolean over;

    private SafePassage(Escort eris) {
        this.eris = eris;
    }

    static EscortPlan plan() {
        return stand(7622).leash(BATTLEFIELD).start(e -> {
            SafePassage s = new SafePassage(e);
            e.afterAll(5_000, x -> s.bowmen());
            e.afterAll(10_000, x -> {
                s.wave();
                x.afterAll(60_000 + x.random(20_001), y -> s.footsoldiers());
            });
            e.afterAll(LOOK_MS, x -> s.look());
        });
    }

    private void bowmen() {
        for (float[] at : ARCHERS) {
            Creature c = eris.summon(ARCHER, at[0], at[1], at[2], at[3], 0);
            if (c != null) {
                archers.add(c);
            }
        }
        aim();
    }

    private void aim() {
        for (Creature archer : archers) {
            if (archer.alive() && !archer.inCombat) {
                fleeing.stream().map(Peasant::who).filter(c -> archer.distance2d(c) <= BOW_RANGE)
                        .min(Comparator.comparingDouble(archer::distance2d))
                        .ifPresent(c -> eris.world.engage(archer, c));
            }
        }
        eris.afterAll(AIM_MS, x -> aim());
    }

    private void wave() {
        int size = FIRST_WAVE + waves++;
        for (int i = 0; i < size; i++) {
            Creature c = eris.summonAround(eris.random(100) < INJURED_PCT ? INJURED : PLAGUED, FROM, 10);
            if (c != null) {
                c.react = Creature.REACT_PASSIVE;
                Peasant p = new Peasant(c, eris.spotAround(TO, 10));
                fleeing.add(p);
                p.walk(eris);
                if (i == 0) {
                    eris.speak(c, null, -1000819 - eris.random(3));
                }
            }
        }
    }

    private void footsoldiers() {
        int coming = 2 + eris.random(2);
        for (int i = 0; i < coming && !over; i++) {
            eris.chasePlayer(eris.summonAround(FOOTSOLDIER, FROM, 15));
        }
        eris.afterAll(5_000 + eris.random(25_001), x -> footsoldiers());
    }

    private void look() {
        for (Peasant p : List.copyOf(fleeing)) {
            if (!p.who.alive()) {
                fleeing.remove(p);
                dead++;
            } else if (p.safe()) {
                fleeing.remove(p);
                saved++;
                p.who.auras.stream().map(a -> a.spellId()).toList().forEach(a -> eris.freeOf(p.who, a));
                eris.castBy(p.who, p.who, ENTER_THE_LIGHT);
                eris.despawn(p.who, STEPS_LEFT_MS);
            } else {
                if (p.who.motion.type() != MotionMaster.POINT) {
                    // The fight that somebody picked with it is over.
                    p.walk(eris);
                }
                continue;
            }
            if (settled()) {
                return;
            }
        }
        eris.afterAll(LOOK_MS, x -> look());
    }

    /** @return true when there is nothing left to wait for */
    private boolean settled() {
        if (saved == TO_SAVE) {
            over = true;
            eris.complete();
            eris.say(-1000816);
            leave(true);
            eris.afterAll(STEPS_LEFT_MS, Escort::settle);
        } else if (dead == TOO_MANY_DEAD) {
            over = true;
            eris.fail();
            eris.say(-1000817);
            eris.afterAll(4_000, x -> {
                x.say(-1000818);
                leave(false);
                x.despawn(5_000);
            });
        } else if (fleeing.isEmpty()) {
            eris.castByPlayer(BLESSING_OF_NORDRASSIL);
            eris.say(-1000815);
            if (waves < WAVES) {
                wave();
            }
        }
        return over;
    }

    /** The Scourge withdraws; those who made it may walk the last steps. */
    private void leave(boolean peasantsStay) {
        for (Creature c : eris.company()) {
            if (!peasantsStay || c.entry != INJURED && c.entry != PLAGUED) {
                eris.despawn(c, 0);
            }
        }
    }
}
