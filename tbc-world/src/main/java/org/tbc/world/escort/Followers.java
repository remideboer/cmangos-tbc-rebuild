package org.tbc.world.escort;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;

import java.util.List;

import static org.tbc.world.escort.EscortPlan.IMMUNE_TO_NPC;
import static org.tbc.world.escort.EscortPlan.follow;

/**
 * NPCs that follow the player who took their quest to somebody who waits for them (CMaNGOS FollowerAI).
 *
 * <p>Changes when: such a quest is added or corrected.
 * <p>Works with: {@link EscortBook} (collects them), {@link EscortPlan} (each is written as one), {@link Escort} (what
 * a step can do).
 */
final class Followers {
    /** Lies on the ground until somebody helps. */
    static final int RINGO = 9999;
    private static final int LEAVE_MS = 1_000;
    private static final int SLEEP_VISUAL = 25148;

    private Followers() {}

    static List<EscortPlan> all() {
        return List.of(mist(), kerlonian(), tooga(), ringo(), shay(), kernobee());
    }

    private static int between(Escort e, int from, int to) {
        return from + e.random(to - from + 1);
    }

    private static void leave(Escort e) {
        e.after(LEAVE_MS, x -> x.despawn(0));
    }

    private static EscortPlan mist() {
        int arynia = 3519;
        int darnassus = 79;
        return follow(938, arynia, 10, e -> {
            e.answer(arynia, 10, -1000323);
            e.say(-1000324);
            e.complete();
            leave(e);
        }).faction(darnassus, 0);
    }

    // The Sleeper Has Awakened

    private static EscortPlan kerlonian() {
        int liladris = 11219;
        int bearForm = 18309;
        int roar = 6701;
        int hornOfAwakening = 17536;
        return follow(5321, liladris, 25, e -> {
            e.say(-1000444);
            e.complete();
            leave(e);
        }).faction(EscortFactions.FRIEND_PASSIVE, IMMUNE_TO_NPC)
                .start(e -> {
                    e.dropAura(bearForm);
                    e.tell(-1000434);
                    e.after(between(e, 10_000, 45_000), Followers::fallAsleep);
                })
                .aggro(e -> e.sound(roar))
                .hitBy(hornOfAwakening, Followers::wakeUp);
    }


    private static void fallAsleep(Escort e) {
        if (e.arrived()) {
            return;
        }
        e.pause();
        e.sayOneOf(3, -1000435, -1000436, -1000437);
        e.sayOneOf(4, -1000438, -1000439, -1000440, -1000441);
        e.cast(e.npc, SLEEP_VISUAL);
        e.stand(Posture.UNIT_STAND_STATE_SLEEP);
    }

    private static void wakeUp(Escort e) {
        if (!e.waits() || e.arrived()) {
            return;
        }
        e.dropAura(SLEEP_VISUAL);
        e.stand(Posture.UNIT_STAND_STATE_STAND);
        e.say(-1000445);
        e.goOn();
        e.after(between(e, 25_000, 90_000), Followers::fallAsleep);
    }

    // Tooga's Quest

    private static final int TORTA = 6015;

    private static EscortPlan tooga() {
        return follow(1560, TORTA, 15, e -> {
            e.complete();
            e.after(6_000, x -> x.say(-1000393));
            e.after(11_000, x -> x.answer(TORTA, 30, -1000394));
            e.after(16_000, x -> x.say(-1000395));
            e.after(21_000, x -> x.answer(TORTA, 30, -1000396));
            e.after(26_000, x -> x.say(-1000397));
            e.after(31_000, x -> {
                x.answer(TORTA, 30, -1000398);
                x.leaveBy(-7032.66f, -4906.20f, -1.61f);
            });
        }).faction(EscortFactions.FRIEND_PASSIVE, 0).start(Followers::mutter);
    }

    private static void mutter(Escort e) {
        e.after(5_000, x -> {
            if (x.arrived()) {
                return;
            }
            switch (x.random(51)) {
                case 10 -> x.say(-1000391);
                case 25 -> x.say(-1000392);
                default -> { }
            }
            mutter(x);
        });
    }

    // A Little Help From My Friends

    private static EscortPlan ringo() {
        int spraggle = 9997;
        int reviveRingo = 15591;
        return follow(4491, spraggle, 5, e -> {
            e.complete();
            // He may have fainted right in front of Spraggle.
            e.stand(Posture.UNIT_STAND_STATE_STAND);
            e.after(1_000, x -> x.say(-1000426));
            e.after(4_000, x -> x.answer(spraggle, 15, -1000427));
            e.after(9_000, x -> x.say(-1000428));
            e.after(10_000, x -> {
                x.say(-1000429);
                x.stand(Posture.UNIT_STAND_STATE_SLEEP);
            });
            e.after(19_000, x -> {
                x.say(-1000430);
                x.stand(Posture.UNIT_STAND_STATE_STAND);
            });
            e.after(20_000, x -> x.say(-1000431));
            e.after(23_000, x -> x.answer(spraggle, 15, -1000432));
            e.after(33_000, x -> x.say(-1000433));
            e.after(38_000, x -> x.despawn(0));
        }).faction(EscortFactions.FRIEND_PASSIVE, 0)
                .start(e -> e.after(between(e, 30_000, 60_000), Followers::faint))
                .hitBy(reviveRingo, Followers::revive);
    }

    private static void faint(Escort e) {
        if (e.arrived()) {
            return;
        }
        e.pause();
        e.sayOneOf(4, -1000418, -1000419, -1000420, -1000421);
        e.stand(Posture.UNIT_STAND_STATE_SLEEP);
    }

    private static void revive(Escort e) {
        if (!e.waits() || e.arrived()) {
            return;
        }
        e.stand(Posture.UNIT_STAND_STATE_STAND);
        e.sayOneOf(4, -1000422, -1000423, -1000424, -1000425);
        e.goOn();
        e.after(between(e, 60_000, 120_000), Followers::faint);
    }

    // Wandering Shay

    private static EscortPlan shay() {
        int rockbiter = 7765;
        int bell = 11402;
        return follow(2845, rockbiter, 20, e -> {
            e.say(-1001115);
            e.answer(rockbiter, 20, -1001116);
            e.complete();
            Creature there = e.nearest(rockbiter, 20);
            double angle = Math.atan2(e.npc.y - there.y, e.npc.x - there.x);
            e.walk(e.npc, (float) (there.x + 4 * Math.cos(angle)), (float) (there.y + 4 * Math.sin(angle)), there.z);
            e.despawn(30_000);
        }).faction(0, IMMUNE_TO_NPC)
                .start(e -> {
                    e.say(-1001106);
                    e.after(30_000, Followers::wanderOff);
                })
                .hitBy(bell, Followers::ring);
    }

    private static void wanderOff(Escort e) {
        if (e.arrived()) {
            return;
        }
        e.pause();
        e.say(-1001114);
        e.sayOneOf(4, -1001107, -1001108, -1001109, -1001110);
        e.stray(25, 40, 20);
    }

    private static void ring(Escort e) {
        if (!e.waits() || e.arrived()) {
            return;
        }
        e.goOn();
        e.whenBeside(5, x -> {
            if (!x.arrived()) {
                x.sayOneOf(3, -1001111, -1001112, -1001113);
                x.after(60_000, Followers::wanderOff);
            }
        });
    }

    // A Fine Mess

    /** To the way out of Gnomeregan. */
    private static EscortPlan kernobee() {
        return follow(2904, e -> Math.sqrt(Math.pow(e.npc.x + 330.92, 2) + Math.pow(e.npc.y + 3.03, 2)
                + Math.pow(e.npc.z + 152.85, 2)) <= 10, e -> {
            e.complete();
            e.run(true);
            e.walk(e.npc, -297.32f, -7.32f, -152.85f);
            e.despawn(2_000);
        });
    }
}
