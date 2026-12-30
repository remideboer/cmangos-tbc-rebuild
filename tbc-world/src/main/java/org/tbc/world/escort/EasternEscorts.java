package org.tbc.world.escort;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;

import java.util.List;

import static org.tbc.world.escort.EscortPlan.IMMUNE_TO_ALL;
import static org.tbc.world.escort.EscortPlan.IMMUNE_TO_NPC;
import static org.tbc.world.escort.EscortPlan.escort;

/**
 * The escorts of the Eastern Kingdoms and the Ghostlands, each written as an {@link EscortPlan} (CMaNGOS
 * scripts/eastern_kingdoms).
 *
 * <p>Changes when: an escort in this part of the world is added or corrected.
 * <p>Works with: {@link EscortBook} (collects them all), {@link EscortFactions} (who may attack the NPC),
 * {@link Escort} (what a step can do).
 */
final class EasternEscorts {
    private EasternEscorts() {}

    static List<EscortPlan> all() {
        return List.of(erland(), traitor(), keeshan(), miran(), lilatha(), kinelory(), phizzlethorpe(), galen(), oox09(),
                rinji(), dorius(), truuen(), daphne(), willix(), grark());
    }

    // Silverpine Forest, Westfall, Redridge, Loch Modan, Ghostlands

    private static EscortPlan erland() {
        int rane = 1950;
        int quinn = 1951;
        return escort(435)
                .start(e -> e.say(-1000306))
                .at(1, e -> e.tell(-1000307))
                .at(14, e -> {
                    e.tell(-1000312);
                    e.complete();
                })
                .at(15, e -> e.answer(rane, 45, -1000313))
                .at(16, e -> e.say(-1000314))
                .at(17, e -> e.say(-1000315))
                .at(25, e -> e.say(-1000316))
                .at(26, e -> e.answer(quinn, 45, -1000317))
                .at(27, e -> e.say(-1000318))
                .battleCry(-1000308, -1000309, -1000310);
    }

    private static EscortPlan traitor() {
        return escort(155).path(467).running().backAtOnce()
                .start(e -> e.tell(9))
                .at(65, e -> {
                    e.run(false);
                    e.tell(10);
                })
                .at(94, e -> {
                    e.tell(11);
                    e.complete();
                    e.after(3_000, x -> x.despawn(0));
                })
                .aggro(e -> e.sayOneOf(4, 487, 485, 489));
    }

    /** He makes for the running part, the last words and his leave in the scripts of the path. */
    private static EscortPlan keeshan() {
        return escort(219).path(349).backAtOnce().faction(EscortFactions.ALLIANCE_NEUTRAL_ACTIVE, 0)
                .start(e -> e.tell(25))
                .at(25, e -> {
                    e.stand(Posture.UNIT_STAND_STATE_SIT);
                    e.tell(26);
                })
                .towards(26, e -> e.stand(Posture.UNIT_STAND_STATE_STAND))
                .at(26, e -> e.tell(27))
                .at(69, e -> {
                    e.complete();
                    e.tell(30);
                });
    }

    private static EscortPlan miran() {
        int raider = 2149;
        return escort(309).path(1379)
                .at(16, e -> e.say(510))
                .at(17, e -> {
                    e.pause();
                    e.speak(e.ambush(raider, -5705.012f, -3736.6575f, 318.56738f, 0.57595f), null, 512);
                    e.speak(e.ambush(raider, -5696.1943f, -3736.78f, 318.58145f, 2.40855f), null, 512);
                    e.whenAmbushOver(x -> {
                        x.say(511);
                        x.goOn();
                    });
                })
                .at(21, e -> {
                    e.say(498);
                    e.complete();
                    e.pause();
                    e.despawn(15_000);
                });
    }

    private static EscortPlan lilatha() {
        int cage = 181152;
        int helios = 16220;
        return escort(9212).path(16295).faction(EscortFactions.NEUTRAL_ACTIVE, IMMUNE_TO_ALL)
                .start(e -> {
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                    e.tell(15894);
                })
                .at(1, e -> e.door(cage, 10, true))
                .at(2, e -> e.door(cage, 20, false))
                .at(6, e -> e.tell(12187))
                .at(12, e -> e.tell(12188))
                .at(19, e -> {
                    e.tell(12189);
                    e.ambush(16342, 7625.811f, -7531.754f, 152.361f, 1.117f);
                    e.ambushPlayer(16343, 7622.458f, -7529.169f, 152.987f, 0.908f);
                })
                .at(20, e -> e.run(true))
                .at(26, e -> e.run(false))
                .at(31, Escort::complete)
                .at(33, e -> e.tell(12191))
                .at(34, e -> {
                    e.tell(12190);
                    e.answer(helios, 30, 12193);
                    e.despawn(10_000);
                });
    }

    // Arathi Highlands

    private static EscortPlan kinelory() {
        int jorell = 2733;
        int quae = 2712;
        return escort(660).backAtOnce().castsOnSelf(4948, 6_000, 27_000).healsSelf(3627, 90, 20_000)
                .start(e -> {
                    e.immuneToNpcs(false);
                    e.say(-1000948);
                })
                .at(10, e -> e.say(-1000949))
                .at(17, e -> {
                    e.say(-1000952);
                    e.say(-1000953);
                })
                .at(18, e -> e.say(-1000954))
                .at(19, e -> {
                    e.say(-1000955);
                    e.facePlayer();
                    e.run(true);
                })
                .at(34, e -> {
                    e.say(-1000956);
                    e.immuneToNpcs(true);
                    Creature to = e.nearest(quae, 10);
                    e.face(to);
                    e.speak(e.npc, to, -1000957);
                })
                .at(35, Escort::complete)
                .aggro(e -> {
                    if (e.foeEntry() == jorell) {
                        e.answer(jorell, 60, -1000951);
                    } else {
                        e.sayOneOf(10, -1000950);
                    }
                });
    }

    private static EscortPlan phizzlethorpe() {
        int surge = 2776;
        int bootyBay = 120;
        return escort(665).backAtOnce().faction(bootyBay, 0)
                .start(e -> e.tell(-1000264))
                .at(5, e -> e.tell(-1000265))
                .at(6, e -> e.tell(-1000266))
                .at(9, e -> e.say(-1000267))
                .at(10, e -> {
                    e.ambush(surge, -2056.41f, -2144.01f, 20.59f, 5.70f);
                    e.ambush(surge, -2050.17f, -2140.02f, 19.54f, 5.17f);
                })
                .at(11, e -> e.tell(-1000269))
                .at(12, e -> {
                    e.tell(-1000270);
                    e.run(true);
                })
                .at(20, e -> e.tell(-1000271))
                .at(21, e -> {
                    e.say(-1000272);
                    e.tell(-1000273);
                    e.complete();
                })
                .battleCry(-1000268);
    }

    // Swamp of Sorrows

    private static EscortPlan galen() {
        int cage = 37118;
        return escort(1393).faction(EscortFactions.NEUTRAL_ACTIVE, IMMUNE_TO_NPC)
                .start(e -> e.say(-1000583))
                .towards(1, e -> e.door(cage, 5, true))
                .at(1, e -> e.door(cage, 20, false))
                .at(20, e -> e.run(true))
                .at(21, e -> {
                    e.tell(-1000586);
                    e.tell(-1000587);
                    e.complete();
                })
                .at(22, e -> e.say(-1000588))
                .at(23, e -> {
                    e.pause();
                    e.despawn(1_000);
                })
                .battleCry(-1000584, -1000585);
    }

    // The Hinterlands

    private static EscortPlan oox09() {
        int owl = 7808;
        int ambusher = 7809;
        return escort(836).faction(EscortFactions.FRIEND_ACTIVE, IMMUNE_TO_NPC)
                .start(e -> {
                    e.tell(-1000287);
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                })
                .at(27, e -> e.say(-1000290))
                .towards(28, e -> {
                    for (int i = 0; i < 3; i++) {
                        e.ambushAround(owl, 147.927f, -3851.513f, 130.893f, 7);
                    }
                })
                .at(44, e -> e.say(-1000290))
                .towards(45, e -> {
                    for (int i = 0; i < 3; i++) {
                        e.ambushAround(ambusher, -141.152f, -4291.214f, 120.130f, 7);
                    }
                })
                .at(65, KalimdorEscorts::robotHome)
                .aggro(e -> {
                    if (e.foeEntry() != owl && e.foeEntry() != ambusher) {
                        e.sayOneOf(2, -1000288, -1000289);
                    }
                });
    }

    private static EscortPlan rinji() {
        int cage = 142036;
        int outrunner = 2691;
        return escort(2742)
                .start(e -> {
                    e.door(cage, 5, true);
                    e.immuneToNpcs(false);
                })
                .at(2, e -> {
                    e.tell(-1000403);
                    e.door(cage, 40, false);
                })
                .at(8, e -> highvale(e, 191.296f, -2839.329f, 107.388f))
                .at(14, e -> highvale(e, 70.972f, -2848.675f, 109.459f))
                .at(18, e -> {
                    e.tell(-1000407);
                    e.complete();
                    e.run(true);
                    e.after(3_000, x -> x.tell(-1000408));
                    e.after(6_000, x -> x.tell(-1000409));
                })
                .aggro(e -> {
                    if (e.foeEntry() == outrunner && e.count == 0) {
                        e.count = 1;
                        e.answer(outrunner, 60, -1000404);
                    }
                    e.sayOneOf(8, -1000405, -1000406);
                });
    }

    private static void highvale(Escort e, float x, float y, float z) {
        e.ambush(2694, x, y, z, 0);
        e.ambush(2691, x + 1, y, z, 0);
        e.ambush(2691, x, y + 1, z, 0);
    }

    // Searing Gorge

    /** The scripts of the path bring the steelshifters and, at the end, the marksman who shoots him. */
    private static EscortPlan dorius() {
        int shotDown = 8284;
        return escort(3367).path(8284).backAtOnce().faction(EscortFactions.ALLIANCE_NEUTRAL_ACTIVE, IMMUNE_TO_NPC)
                .start(e -> e.stand(Posture.UNIT_STAND_STATE_STAND))
                .at(37, e -> e.tell(4354))
                .at(53, Escort::facePlayer)
                .at(83, e -> {
                    e.pause();
                    e.after(6_000, x -> {
                        x.complete();
                        x.relay(shotDown);
                        x.end();
                    });
                })
                .battleCry(4351, 4352, 4353);
    }

    // Western Plaguelands

    private static EscortPlan truuen() {
        int uther = 17233;
        int theldanis = 1854;
        int zombie = 4475;
        return escort(9446)
                .start(e -> e.say(-1000910))
                .at(5, e -> e.say(-1000911))
                .at(6, e -> e.say(-1000912))
                .at(11, e -> {
                    e.say(-1000913);
                    e.ambush(4472, 1045.26f, -1576.50f, 62.42f, 2.82f);
                    e.ambush(1802, 1021.74f, -1547.49f, 63.44f, 5.24f);
                })
                .at(12, e -> e.say(-1000914))
                .at(22, e -> {
                    e.say(-1000915);
                    e.ambush(zombie, 1123.08f, -1738.70f, 61.65f, 3.63f);
                    e.ambush(zombie, 1117.07f, -1763.47f, 62.72f, 1.83f);
                    e.ambush(zombie, 1096.79f, -1719.14f, 62.69f, 4.88f);
                    e.ambush(zombie, 1068.92f, -1739.68f, 62.23f, 6.21f);
                })
                .at(23, e -> e.say(-1000916))
                .at(36, e -> e.answer(theldanis, 60, -1000917))
                .at(39, e -> {
                    e.stand(Posture.UNIT_STAND_STATE_KNEEL);
                    e.summon(uther, 972.96f, -1824.82f, 82.54f, 0.27f, 45_000);
                    e.complete();
                })
                .at(40, e -> e.answer(uther, 40, -1000918))
                .at(41, e -> e.answer(uther, 40, -1000919))
                .at(42, e -> e.stand(Posture.UNIT_STAND_STATE_STAND));
    }

    // Westfall: she holds her farm against three waves

    private static EscortPlan daphne() {
        int shoot = 6660;
        return escort(1651).running().backAtOnce().casts(shoot, 0, 2_000)
                .start(e -> e.say(-1000293))
                .at(4, e -> {
                    e.afterAll(1_000, x -> raiders(x, 3));
                    e.afterAll(51_000, x -> raiders(x, 4));
                    e.afterAll(101_000, x -> raiders(x, 5));
                })
                .at(7, e -> {
                    e.run(false);
                    e.say(-1000413);
                    e.pause();
                })
                .at(8, e -> e.say(-1000296))
                .at(9, e -> e.say(-1000297))
                .at(16, Escort::complete);
    }

    private static void raiders(Escort e, int many) {
        float[][] field = {{-11428.520f, 1612.757f, 72.241f}, {-11422.998f, 1616.106f, 74.153f},
                {-11430.354f, 1618.334f, 72.632f}, {-11423.307f, 1621.033f, 74.224f},
                {-11427.141f, 1623.220f, 73.168f}};
        for (int i = 0; i < many; i++) {
            Creature c = e.ambush(6180, field[i][0], field[i][1], field[i][2], 0);
            if (i == 0 && many == 3) {
                e.speak(c, null, -1000412);
            }
        }
        e.whenAmbushOver(x -> {
            if (many == 5) {
                x.goOn();
            } else {
                x.sayOneOf(3, -1000294, -1000295, -1000414);
            }
        });
    }

    // Razorfen Kraul

    private static EscortPlan willix() {
        int agamar = 4514;
        return escort(1144).faction(EscortFactions.NEUTRAL_PASSIVE, 0)
                .start(e -> e.tell(-1047000))
                .at(3, e -> e.say(-1047001))
                .at(7, e -> e.say(-1047002))
                .at(10, e -> e.say(-1047003))
                .at(15, e -> {
                    e.say(-1047004);
                    e.ambush(agamar, 2151.420f, 1733.18f, 52.10f, 0);
                    e.ambush(agamar, 2144.463f, 1726.89f, 51.93f, 0);
                })
                .at(26, e -> e.say(-1047005))
                .at(34, e -> e.say(-1047006))
                .at(45, e -> {
                    e.say(-1047007);
                    e.ambush(agamar, 1956.433f, 1597.97f, 81.75f, 0);
                    e.ambush(agamar, 1958.971f, 1599.01f, 81.44f, 0);
                })
                .at(46, e -> {
                    e.say(-1047008);
                    e.complete();
                    e.offerQuests();
                    e.end();
                })
                .aggro(e -> e.sayOneOf(7, -1047009, -1047010, -1047011, -1047012));
    }

    // Burning Steppes: Precarious Predicament

    private static EscortPlan grark() {
        int ambusher = 9522;
        int raider = 9605;
        int dragonspawn = 7042;
        int drake = 7046;
        return escort(4121)
                .at(1, e -> e.say(-1000873))
                .at(7, e -> e.say(-1000874))
                .at(12, e -> {
                    e.pause();
                    e.say(-1000875);
                    e.ambushPlayer(ambusher, -7844.3f, -1521.6f, 139.2f, 0);
                    e.ambushPlayer(ambusher, -7860.4f, -1507.8f, 141.0f, 6.0f);
                    e.ambushPlayer(raider, -7845.6f, -1508.1f, 138.8f, 6.1f);
                    e.ambushPlayer(raider, -7859.8f, -1521.8f, 139.2f, 6.2f);
                    goOnAfterwards(e, -1000876);
                })
                .at(24, e -> {
                    e.pause();
                    e.say(-1000877);
                    e.ambushPlayer(ambusher, -8035.3f, -1222.2f, 135.5f, 5.1f);
                    e.ambushPlayer(dragonspawn, -8037.5f, -1216.9f, 135.8f, 5.1f);
                    e.ambushPlayer(ambusher, -8009.5f, -1222.1f, 139.2f, 3.9f);
                    e.ambushPlayer(dragonspawn, -8007.1f, -1219.4f, 140.1f, 3.9f);
                    goOnAfterwards(e, -1000878);
                })
                .at(28, e -> {
                    e.summon(drake, -7897.8f, -1123.1f, 233.4f, 3.0f, 120_000);
                    e.summon(drake, -7898.8f, -1125.1f, 193.9f, 3.0f, 120_000);
                    e.summon(drake, -7895.6f, -1119.5f, 194.5f, 3.1f, 120_000);
                })
                .at(30, e -> {
                    e.pause();
                    e.say(-1000879);
                    e.loose(drake);
                    goOnAfterwards(e, -1000880);
                })
                .at(36, e -> e.say(-1000881))
                .at(45, EasternEscorts::endOfGrark);
    }

    private static void goOnAfterwards(Escort e, int text) {
        e.whenAmbushOver(x -> {
            x.tell(text);
            x.goOn();
        });
    }

    private static void endOfGrark(Escort e) {
        int nuzrak = 9538;
        int lexlort = 9539;
        int swingAxe = 38;
        e.pause();
        e.say(-1000882);
        Creature executioner = e.summon(nuzrak, -7532.3f, -1029.4f, 258.0f, 2.7f, 40_000);
        Creature judge = e.summon(lexlort, -7532.8f, -1032.9f, 258.2f, 2.5f, 40_000);
        e.after(5_000, x -> {
            x.speak(judge, null, -1000883);
            x.stand(Posture.UNIT_STAND_STATE_KNEEL);
        });
        e.after(8_000, x -> x.speak(judge, null, -1000884));
        e.after(13_000, x -> x.speak(executioner, null, -1000885));
        e.after(17_000, x -> x.speak(judge, null, -1000886));
        e.after(20_000, x -> {
            x.speak(judge, null, -1000887);
            x.emoteBy(executioner, swingAxe);
        });
        e.after(23_000, x -> x.stand(Posture.UNIT_STAND_STATE_DEAD));
        e.after(28_000, x -> {
            x.speak(judge, x.player(), -1000888);
            x.complete();
            x.despawn(30_000);
        });
    }
}
