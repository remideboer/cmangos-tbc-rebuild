package org.tbc.world.escort;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;

import java.util.List;

import static org.tbc.world.escort.EscortPlan.IMMUNE_TO_ALL;
import static org.tbc.world.escort.EscortPlan.IMMUNE_TO_NPC;
import static org.tbc.world.escort.EscortPlan.escort;

/**
 * The escorts of Outland, each written as an {@link EscortPlan} (CMaNGOS scripts/outland).
 *
 * <p>Changes when: an escort in this part of the world is added or corrected.
 * <p>Works with: {@link EscortBook} (collects them all), {@link EscortFactions} (who may attack the NPC),
 * {@link Escort} (what a step can do).
 */
final class OutlandEscorts {
    private static final int EMOTE_WAVE = 3;
    private static final int CHAIN_LIGHTNING = 16006;
    private static final int EARTHBIND_TOTEM = 15786;
    private static final int FROST_SHOCK = 12548;
    private static final int HEALING_WAVE = 12491;

    private OutlandEscorts() {}

    static List<EscortPlan> all() {
        return List.of(pilgrim(), fhwoor(), kayra(), kurenai(), maghar(), isla(10051), isla(10052), maxx(), drijya(),
                bessy(), vanguard(), wilda(), akuno(), skywing(), letoll(), skyguard(1, 19), skyguard(20, 33),
                skyguard(34, 46), shaheen());
    }

    // Hellfire Peninsula

    private static EscortPlan pilgrim() {
        int talonguard = 16967;
        int talerisReplies = 10028;
        return escort(9375).faction(EscortFactions.HORDE_NEUTRAL_PASSIVE, IMMUNE_TO_NPC)
                .at(1, e -> e.tell(-1000117))
                .at(14, e -> {
                    e.face(3.7f);
                    e.tell(-1000118);
                    e.ambush(talonguard, -983.206f, 4163.884f, 38.010f, 0.72f);
                    e.ambush(talonguard, -985.732f, 4157.546f, 43.509f, 0.80f);
                })
                .at(20, e -> {
                    e.tell(-1000119);
                    e.stand(Posture.UNIT_STAND_STATE_KNEEL);
                })
                .towards(21, e -> e.stand(Posture.UNIT_STAND_STATE_STAND))
                .at(22, e -> {
                    e.tell(-1000120);
                    e.ambush(16966, -864.001f, 4253.191f, 43.894f, 5.27f);
                })
                .at(39, e -> e.tell(-1000121))
                .at(40, e -> e.stand(Posture.UNIT_STAND_STATE_DEAD))
                .at(41, e -> {
                    e.complete();
                    e.relay(talerisReplies);
                });
    }

    // Zangarmarsh

    private static EscortPlan fhwoor() {
        int enchantress = 18088;
        int slavedriver = 18089;
        return escort(9729).running().backAtOnce().faction(EscortFactions.NEUTRAL_ACTIVE, 0)
                .castsOnSelf(31277, 5_000, 12_000).castsOnSelf(31964, 9_000, 17_500)
                .start(e -> e.tell(-1000995))
                .at(25, e -> e.say(-1000996))
                .at(26, e -> {
                    e.say(-1000997);
                    e.run(false);
                })
                .at(47, e -> {
                    e.ambush(enchantress, 526.12f, 8136.96f, 21.64f, 0.57f);
                    e.ambush(slavedriver, 524.09f, 8138.67f, 21.49f, 0.58f);
                    e.ambush(slavedriver, 526.93f, 8133.88f, 21.56f, 0.58f);
                })
                .at(71, e -> {
                    e.pause();
                    e.say(-1000998);
                    e.ambush(18154, 162.91f, 8192.08f, 22.55f, 5.98f);
                    e.ambush(enchantress, 162.34f, 8193.99f, 22.85f, 5.98f);
                    e.ambush(slavedriver, 163.07f, 8187.04f, 22.71f, 0.10f);
                    e.whenAmbushOver(Escort::goOn);
                })
                .at(72, e -> {
                    e.say(-1000999);
                    e.run(true);
                })
                .at(93, e -> e.run(false))
                .at(94, e -> {
                    e.say(-1001000);
                    e.complete();
                });
    }

    private static EscortPlan kayra() {
        int slavebinder = 18042;
        return escort(9752).faction(EscortFactions.FRIEND_ACTIVE, 0)
                .start(e -> e.tell(-1001243))
                .at(1, e -> e.stand(Posture.UNIT_STAND_STATE_STAND))
                .at(5, e -> {
                    e.tell(-1001244);
                    e.ambush(slavebinder, -916.486f, 5355.635f, 18.252f, 5.0f);
                    e.ambush(slavebinder, -918.929f, 5358.430f, 18.059f, 5.0f);
                })
                .at(6, e -> {
                    e.tell(-1001245);
                    e.run(true);
                })
                .at(17, e -> e.tell(-1001246))
                .at(18, e -> {
                    e.speak(e.ambush(slavebinder, -668.290f, 5382.913f, 22.325f, 5.0f), e.player(), -1001249);
                    e.ambush(slavebinder, -669.280f, 5386.802f, 23.012f, 5.0f);
                })
                .at(19, e -> e.tell(-1001247))
                .at(27, e -> {
                    e.tell(-1001248);
                    e.complete();
                    e.despawn(10_000);
                });
    }

    // Nagrand

    private static final int MURK_RAIDER = 18203;
    private static final int MURK_BRUTE = 18211;
    private static final int MURK_SCAVENGER = 18207;
    private static final int MURK_PUTRIFIER = 18202;

    private static EscortPlan captive(int quest, int faction) {
        return shaman(escort(quest).faction(faction, IMMUNE_TO_ALL), 1_000, 10_000, 6_000, 11_000);
    }

    private static EscortPlan shaman(EscortPlan plan, int lightningMs, int lightningAgainMs, int shockMs,
                                     int shockAgainMs) {
        return plan.casts(CHAIN_LIGHTNING, lightningMs, lightningAgainMs).casts(FROST_SHOCK, shockMs, shockAgainMs)
                .healsSelf(HEALING_WAVE, 30, 5_000);
    }

    private static EscortPlan maghar() {
        return captive(9868, EscortFactions.HORDE_NEUTRAL_PASSIVE).healsSelf(EARTHBIND_TOTEM, 85, 12_000)
                .start(e -> {
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                    e.speak(e.ambush(MURK_BRUTE, -1574.611f, 8547.862f, 2.084f, 2.32f), null, -1000483);
                    e.ambush(MURK_RAIDER, -1576.695f, 8546.507f, 2.084f, 1.90f);
                    e.say(-1000482);
                })
                .at(5, e -> e.say(-1000484))
                .at(6, e -> {
                    e.speak(e.ambush(MURK_BRUTE, -1496.662f, 8508.388f, 1.015f, 2.56f), null, -1000485);
                    e.ambush(MURK_PUTRIFIER, -1494.623f, 8505.492f, 1.173f, 2.63f);
                    e.ambush(MURK_SCAVENGER, -1497.349f, 8505.020f, 1.108f, 2.56f);
                })
                .at(11, e -> {
                    e.say(-1000488);
                    e.complete();
                    e.run(true);
                });
    }

    private static EscortPlan kurenai() {
        return captive(9879, EscortFactions.ALLIANCE_NEUTRAL_PASSIVE).healsSelf(EARTHBIND_TOTEM, 85, 12_000)
                .start(e -> {
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                    e.speak(e.ambush(MURK_BRUTE, -1530.8f, 8455.717f, -4.019f, 0.084f), null, -1000483);
                    e.ambush(MURK_RAIDER, -1514.549f, 8477.511f, -4.016f, 4.43f);
                    e.say(-1001002);
                })
                .at(2, e -> e.say(-1001001))
                .at(8, e -> e.say(-1001003))
                .at(9, e -> {
                    e.speak(e.ambush(MURK_BRUTE, -1417.57f, 8516.55f, 8.594f, 3.76f), null, -1000485);
                    e.ambush(MURK_PUTRIFIER, -1411.089f, 8507.651f, 8.977f, 3.21f);
                    e.ambush(MURK_SCAVENGER, -1440.539f, 8490.212f, 6.207f, 1.03f);
                })
                .at(10, e -> {
                    e.face(0.61f);
                    e.say(-1001004);
                })
                .at(13, e -> {
                    e.say(-1001005);
                    e.complete();
                    e.run(true);
                });
    }

    // Terokkar Forest

    private static EscortPlan isla(int quest) {
        int cage = 182794;
        int travelForm = 32447;
        return escort(quest).casts(33844, 100, 12_000).casts(15798, 1_600, 9_000).casts(9739, 2_000, 2_000)
                .start(e -> {
                    e.faction(e.alliance() ? EscortFactions.ALLIANCE_NEUTRAL_ACTIVE
                            : EscortFactions.HORDE_NEUTRAL_ACTIVE);
                    e.immuneToNpcs(false);
                    e.say(-1000632);
                    e.door(cage, 10, true);
                })
                .at(6, e -> e.say(-1000633))
                .towards(7, e -> e.say(-1000634))
                .at(61, Escort::complete)
                .at(67, e -> {
                    e.facePlayer();
                    e.emote(EMOTE_WAVE);
                })
                .towards(68, e -> e.cast(e.npc, travelForm));
    }

    private static EscortPlan akuno() {
        int skirmisher = 21661;
        return escort(10887).faction(EscortFactions.NEUTRAL_ACTIVE, 0).casts(39945, 1_000, 10_000)
                .start(e -> {
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                    e.say(-1000477);
                })
                .at(6, e -> {
                    e.say(-1000478);
                    e.ambushNear(skirmisher, 5, e.npc.o);
                })
                .at(15, e -> {
                    e.say(-1000479);
                    e.speak(e.ambush(skirmisher, -2895.526f, 5336.432f, -11.8f, 0), null, -1000480);
                    e.ambush(skirmisher, -2890.605f, 5331.939f, -11.282f, 0);
                })
                .at(16, e -> e.run(true))
                .at(19, e -> {
                    e.say(-1000481);
                    e.complete();
                });
    }

    private static EscortPlan skywing() {
        int cycloneBurst = 39166;
        int rilakTheRedeemed = 39179;
        return escort(10898).faction(EscortFactions.NEUTRAL_PASSIVE, 0)
                .start(e -> e.say(-1000797))
                .at(6, e -> e.say(-1000798))
                .at(36, e -> e.say(-1000799))
                .at(60, e -> e.say(-1000800))
                .at(82, e -> {
                    e.say(-1000801);
                    e.ambush(18533, -3507.203f, 4084.619f, 92.947f, 0);
                })
                .at(83, e -> {
                    e.cast(e.npc, cycloneBurst);
                    e.after(3_000, x -> x.cast(x.npc, rilakTheRedeemed));
                })
                .at(84, e -> {
                    e.say(-1000802);
                    e.complete();
                });
    }

    /** The dig: he and his researchers talk, and a bone sifter comes up. */
    private static EscortPlan letoll() {
        int researcher = 22464;
        int boneSifter = 22466;
        return escort(10922).backAtOnce().faction(EscortFactions.NEUTRAL_PASSIVE, 0)
                .start(e -> {
                    e.say(-1000511);
                    e.bring(researcher, 25);
                })
                .at(1, e -> e.tell(-1000512))
                .at(2, e -> e.say(-1000513))
                .at(11, e -> e.say(-1000514))
                .at(13, e -> {
                    e.say(-1000515);
                    e.pause();
                    e.after(5_000, x -> x.say(-1000516));
                    e.after(12_000, x -> x.say(-1000517));
                    e.after(19_000, x -> x.answer(researcher, 20, -1000518));
                    e.after(26_000, x -> x.say(-1000519));
                    e.after(33_000, x -> x.answer(researcher, 20, -1000520));
                    e.after(40_000, x -> x.say(-1000521));
                    e.after(47_000, x -> x.answer(researcher, 20, -1000522));
                    e.after(54_000, x -> x.answer(researcher, 20, -1000523));
                    e.after(61_000, x -> x.answer(researcher, 20, -1000524));
                    e.after(68_000, x -> x.answer(researcher, 20, -1000525));
                    e.after(75_000, x -> x.say(-1000526));
                    e.after(82_000, x -> x.answer(researcher, 20, -1000527));
                    e.after(89_000, x -> {
                        x.say(-1000528);
                        x.ambushPlayer(boneSifter, x.npc.x + 3, x.npc.y, x.npc.z, x.npc.o);
                        x.whenAmbushOver(y -> y.after(5_000, z -> {
                            z.say(-1000530);
                            z.tell(-1000531);
                            z.complete();
                            z.goOn();
                        }));
                    });
                })
                .at(14, e -> e.run(true))
                .aggro(e -> {
                    if (e.foeEntry() == boneSifter) {
                        e.say(-1000529);
                    }
                });
    }

    /** He sits in one of three cages, each at the start of its own part of the way. */
    private static EscortPlan skyguard(int from, int to) {
        int cage = 185952;
        int done = switch (from) {
            case 1 -> 18;
            case 20 -> 32;
            default -> 45;
        };
        int ambush = switch (from) {
            case 1 -> 13;
            case 20 -> 27;
            default -> 38;
        };
        return escort(11085).part(from, to).nearStart().faction(EscortFactions.NEUTRAL_ACTIVE, IMMUNE_TO_NPC)
                .start(e -> e.door(cage, 10, true))
                .at(1, e -> e.say(-1001006))
                .at(ambush - from + 1, e -> {
                    switch (from) {
                        case 1 -> {
                            wingGuard(e, -4179.043f, 3081.007f, 328.28f, 4.51f);
                            wingGuard(e, -4181.610f, 3081.289f, 328.32f, 4.52f);
                        }
                        case 20 -> {
                            wingGuard(e, -3653.75f, 3750.8f, 302.101f, 2.11f);
                            wingGuard(e, -3649.91f, 3754.08f, 303.007f, 2.39f);
                        }
                        default -> {
                            wingGuard(e, -3680.32f, 3318.81f, 311.501f, 1.55f);
                            wingGuard(e, -3677.91f, 3317.93f, 311.573f, 1.48f);
                        }
                    }
                })
                .at(ambush - from + 2, e -> e.say(-1001007))
                .at(done - from + 1, e -> {
                    e.say(-1001008);
                    e.run(true);
                    e.complete();
                });
    }

    private static void wingGuard(Escort e, float x, float y, float z, float o) {
        e.speak(e.ambush(21644, x, y, z, o), null, -1001009 - e.random(4));
    }

    // Netherstorm

    private static EscortPlan maxx() {
        return escort(10191).faction(EscortFactions.NEUTRAL_PASSIVE, IMMUNE_TO_ALL)
                .start(e -> e.emote(0))
                .last(e -> {
                    e.complete();
                    e.pause();
                    e.despawn(10_000);
                });
    }

    /** Three times he works on the warp gate, and three times the Legion comes to see what he does. */
    private static EscortPlan drijya() {
        int imp = 20399;
        int trooper = 20402;
        int destroyer = 20403;
        return escort(10310).backAtOnce().faction(EscortFactions.NEUTRAL_PASSIVE, IMMUNE_TO_ALL)
                .at(1, e -> {
                    e.say(-1000968);
                    e.run(true);
                })
                .at(2, e -> e.say(-1000969))
                .at(6, e -> e.say(-1000970))
                .at(8, e -> works(e, imp, 6, 3_500))
                .at(9, e -> worked(e, -1000972))
                .at(13, e -> works(e, trooper, 3, 6_000))
                .at(14, e -> worked(e, -1000973))
                .at(18, e -> works(e, destroyer, 1, 0))
                .at(19, e -> worked(e, -1000974))
                .at(21, e -> e.say(-1000975))
                .at(24, e -> e.run(false))
                .at(28, e -> {
                    e.tell(-1000976);
                    e.complete();
                })
                .aggro(e -> {
                    if (e.count == 0) {
                        e.count = 1;
                        e.say(-1000971);
                    }
                });
    }

    private static void works(Escort e, int foe, int many, int everyMs) {
        int trigger = 20296;
        int emoteWork = 173;
        e.pause();
        e.count = 0;
        e.emote(emoteWork);
        for (int i = 0; i < many; i++) {
            e.afterAll(15_000 + i * everyMs, x -> {
                Creature gate = x.nearest(trigger, 40);
                if (gate != null) {
                    x.ambush(foe, gate.x, gate.y, gate.z, gate.o);
                } else {
                    x.ambushNear(foe, 15, x.npc.o);
                }
            });
        }
        e.afterAll(60_000, Escort::goOn);
    }

    private static void worked(Escort e, int text) {
        e.facePlayer();
        e.say(text);
        e.emote(0);
    }

    private static EscortPlan bessy() {
        int spirit = 19881;
        return escort(10337).faction(EscortFactions.NEUTRAL_ACTIVE, 0)
                .start(e -> e.say(-1015100))
                .at(4, e -> {
                    e.say(-1015101);
                    e.ambush(spirit, 2438.142f, 2200.449f, 101.595f, 4.637f);
                })
                .at(8, e -> e.ambush(spirit, 2279.846f, 2188.402f, 91.612f, 6.227f))
                .at(13, e -> {
                    e.answer(20464, 20, -1015102);
                    e.complete();
                });
    }

    private static EscortPlan vanguard() {
        int ameer = 20448;
        int teleport = 34427;
        return escort(10425).casts(36500, 6_000, 7_000).casts(31553, 10_500, 13_000)
                .start(e -> e.tell(-1000902))
                .at(16, Escort::complete)
                .at(17, e -> {
                    e.say(-1000903);
                    e.run(true);
                })
                .at(18, e -> e.speak(e.npc, e.nearest(ameer, 5), -1000904))
                .at(19, e -> {
                    e.cast(e.npc, teleport);
                    e.despawn(1_000);
                });
    }

    // Shadowmoon Valley

    private static EscortPlan wilda() {
        int spirit = 21029;
        int breakPrison = 35933;
        EscortPlan plan = shaman(escort(10451).faction(EscortFactions.FRIEND_ACTIVE, 0), 2_000, 4_000, 1_000, 10_000)
                .start(e -> e.tell(-1000381))
                .at(14, e -> {
                    e.tell(-1000384);
                    e.cast(e.npc, breakPrison);
                })
                .at(15, e -> {
                    e.tell(-1000386);
                    e.bring(spirit, 50);
                })
                .at(16, e -> coilskar(e, 2))
                .at(41, e -> e.tell(-1000389))
                .at(53, e -> {
                    e.facePlayer();
                    e.tell(-1000390);
                    e.complete();
                })
                .aggro(e -> {
                    if (e.random(100) < 30) {
                        e.cast(e.npc, EARTHBIND_TOTEM);
                    }
                });
        for (int point : new int[] {9, 27, 31, 33, 40, 44, 52}) {
            plan.at(point, e -> coilskar(e, 1));
        }
        return plan;
    }

    private static void coilskar(Escort e, int many) {
        for (int i = 0; i < many; i++) {
            float x = e.npc.x + e.random(20) - 10;
            float y = e.npc.y + e.random(20) - 10;
            e.ambushPlayer(21044, x, y, e.npc.z, 0);
        }
        if (e.random(100) >= 20) {
            e.sayOneOf(7, -1000385, -1000387, -1000388, -1001168, -1001169, -1000382, -1000383);
        }
    }

    // Mana-Tombs

    private static final int XIRAXIS = 19666;

    private static EscortPlan shaheen() {
        int raider = 18311;
        int spellbinder = 18312;
        int sorcerer = 18313;
        int theurgist = 18315;
        int nexusTerror = 19307;
        int work = 173;
        return escort(10218)
                .start(e -> {
                    e.say(17246);
                    e.after(5_000, x -> x.say(17248));
                })
                .at(8, e -> {
                    e.pause();
                    e.say(17249);
                    e.ambush(theurgist, -375.86f, -129.16f, -0.95f, 4.82f);
                    e.ambush(theurgist, -370.67f, -199.79f, -0.95f, 1.52f);
                    e.ambush(spellbinder, -371.12f, -129.07f, -0.95f, 4.82f);
                    e.ambush(spellbinder, -375.18f, -199.58f, -0.95f, 1.52f);
                    e.whenAmbushOver(Escort::goOn);
                })
                .at(9, e -> e.say(17251))
                .at(14, e -> {
                    e.say(17252);
                    e.after(6_000, x -> x.say(17254));
                })
                .at(18, e -> {
                    e.pause();
                    e.say(17255);
                    e.ambush(sorcerer, -278.17f, -195.50f, 0.68f, 1.22f);
                    e.ambush(sorcerer, -234.51f, -197.03f, -0.95f, 1.92f);
                    e.ambush(raider, -282.28f, -194.44f, 0.44f, 1.22f);
                    e.ambush(raider, -231.15f, -194.53f, -0.95f, 1.52f);
                    e.whenAmbushOver(Escort::goOn);
                })
                .at(25, e -> {
                    e.summon(nexusTerror, -37.30f, -222.44f, -0.33f, 3.01f, 240_000);
                    e.summon(nexusTerror, -15.76f, -225.36f, 0.79f, 2.93f, 240_000);
                })
                .at(27, e -> {
                    e.say(17256);
                    if (!e.company().isEmpty()) {
                        e.pause();
                        e.whenAlone(Escort::goOn);
                    }
                })
                .at(30, e -> {
                    e.pose(work);
                    e.after(12_000, x -> {
                        x.say(17258);
                        x.pose(0);
                    });
                    e.after(32_000, x -> x.say(17260));
                })
                .at(31, e -> e.say(17261))
                .at(41, e -> {
                    e.pause();
                    Creature lord = e.summon(XIRAXIS, -47.10f, -0.49f, -0.95f, 3.45f, 120_000);
                    e.speak(lord, null, 17241);
                    if (lord != null) {
                        lord.motion.running(true);
                        lord.motion.movePoint(-67.49f, -74.55f, -0.86f, Float.NaN, lord.motion.scriptSpeed());
                        lord.nextUpdateMs = 0;
                    }
                    e.after(11_000, x -> x.speak(lord, null, 17243));
                    e.after(17_000, x -> x.say(17263));
                    e.after(21_000, x -> x.speak(lord, null, 17244));
                    e.after(24_000, x -> {
                        x.provoke(XIRAXIS, 74);
                        x.whenAmbushOver(OutlandEscorts::xiraxisDead);
                    });
                })
                .at(42, Escort::complete);
    }

    private static void xiraxisDead(Escort e) {
        int roar = 15;
        e.emote(roar);
        e.after(3_000, x -> x.say(17264));
        e.after(10_000, x -> {
            x.say(17265);
            x.run(true);
            x.goOn();
        });
    }
}
