package org.tbc.world.escort;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;

import java.util.List;

import static org.tbc.world.escort.EscortPlan.IMMUNE_TO_NPC;
import static org.tbc.world.escort.EscortPlan.escort;

/**
 * The escorts of Kalimdor and the Azuremyst isles, each written as an {@link EscortPlan} (CMaNGOS scripts/kalimdor).
 *
 * <p>Changes when: an escort in this part of the world is added or corrected.
 * <p>Works with: {@link EscortBook} (collects them all), {@link EscortFactions} (who may attack the NPC),
 * {@link Escort} (what a step can do).
 */
final class KalimdorEscorts {
    private static final int EMOTE_BOW = 2;
    private static final int EMOTE_CHEER = 4;
    private static final int EMOTE_STATE_USE = 69;

    private KalimdorEscorts() {}

    static List<EscortPlan> all() {
        return List.of(shredder(), gilthares(), therylune(), volcorByForce(), volcorByStealth(), volcorByForceOld(),
                volcorByStealthOld(), remtravel(), remtravelOld(), kaya(), feero(), ruul(), torek(), muglash(),
                dalinda(), melizza(), stinky(1222), stinky(1270), ogron(), morokk(), oox17(), oox22(), ame(), arei(),
                arkonarin(), ranshalla(), lakota(), paoka(), magwin(), legoso(), kanati(),
                belnistrasz());
    }

    // The Barrens

    private static EscortPlan shredder() {
        int mercenary = 3282;
        int pilotWizz = 3451;
        int ratchet = 637;
        return escort(863).running().faction(ratchet, 0)
                .start(e -> e.say(-1000298))
                .at(1, e -> e.tell(-1000299))
                .towards(10, e -> e.tell(-1000300))
                .at(10, e -> e.run(false))
                .at(18, e -> {
                    e.speak(e.ambush(mercenary, 1128.489f, -3037.611f, 92.701f, 1.472f), null, -1000301);
                    e.ambush(mercenary, 1160.172f, -2980.168f, 97.313f, 3.690f);
                })
                .towards(19, e -> {
                    e.tell(-1000302);
                    e.run(true);
                })
                .at(25, e -> {
                    e.after(1_000, x -> x.say(-1000303));
                    e.after(6_000, x -> x.tell(-1000304));
                    e.after(11_000, x -> x.say(-1000305));
                    e.after(16_000, x -> {
                        x.complete();
                        x.stand(Posture.UNIT_STAND_STATE_DEAD);
                        x.join(pilotWizz, 180_000);
                        x.pause();
                        x.despawn(180_000);
                    });
                });
    }

    private static EscortPlan gilthares() {
        return escort(898).faction(EscortFactions.HORDE_NEUTRAL_ACTIVE, IMMUNE_TO_NPC)
                .start(e -> {
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                    e.tell(-1000370);
                })
                .at(17, e -> e.tell(-1000371))
                .at(18, e -> e.tell(-1000372))
                .at(19, e -> e.tell(-1000373))
                .at(38, e -> e.tell(-1000378))
                .at(48, e -> e.tell(-1000379))
                .at(54, e -> {
                    e.tell(-1000380);
                    e.complete();
                })
                .aggro(e -> {
                    if (e.foeEntry() != 0) {
                        e.sayOneOf(16, -1000374, -1000375, -1000376, -1000377);
                    }
                });
    }

    // Darkshore

    private static EscortPlan therylune() {
        return escort(945).faction(EscortFactions.ALLIANCE_NEUTRAL_ACTIVE, IMMUNE_TO_NPC)
                .start(e -> e.tell(-1000905))
                .at(18, Escort::complete)
                .at(20, e -> {
                    e.tell(-1000906);
                    e.run(true);
                });
    }

    private static EscortPlan volcorByStealth() {
        return escort(995).path(3692).running().at(3, e -> {
            e.complete();
            e.despawn(1_000);
        });
    }

    private static EscortPlan volcorByForce() {
        return volcorCries(escort(994)).path(3693).at(15, e -> {
            e.complete();
            e.pause();
            e.despawn(10_000);
        });
    }

    /** Older databases hold both ways in script_waypoint: point 1 to 15 for a fight, 16 to 24 for stealth. */
    private static EscortPlan volcorByForceOld() {
        int blackwoodShaman = 2171;
        int blackwoodUrsa = 2170;
        return volcorCries(escort(994)).part(1, 15)
                .at(2, e -> e.tell(-1000789))
                .at(5, e -> {
                    e.ambush(blackwoodShaman, 4630.96f, 22.60f, 70.02f, 2.4f);
                    e.ambush(blackwoodUrsa, 4627.83f, 26.18f, 69.82f, 2.4f);
                })
                .at(6, e -> e.say(-1000791))
                .at(11, e -> {
                    e.ambushNear(blackwoodShaman, 20, 0.8);
                    e.ambushNear(blackwoodUrsa, 20, 1.2);
                })
                .at(13, e -> {
                    e.ambushNear(blackwoodUrsa, 20, 0.4);
                    e.ambushNear(blackwoodUrsa, 20, 1.0);
                })
                .at(15, e -> {
                    e.tell(-1000790);
                    e.complete();
                });
    }

    private static EscortPlan volcorByStealthOld() {
        int moonstalkerForm = 10849;
        return escort(995).part(16, 24)
                .at(1, e -> e.emote(EMOTE_BOW))
                .at(2, e -> e.tell(-1000195))
                .at(3, e -> e.cast(e.npc, moonstalkerForm))
                .at(9, Escort::complete);
    }

    private static EscortPlan volcorCries(EscortPlan plan) {
        return plan.aggro(e -> e.sayOneOf(6, 1250, 1251, 1252, 1253));
    }

    private static EscortPlan remtravel() {
        return remtravelCries(escort(731)).path(2917).at(38, Escort::complete).at(39, e -> {
            e.pause();
            e.despawn(10_000);
        });
    }

    /** The way of script_waypoint, with its lines and ambushes. */
    private static EscortPlan remtravelOld() {
        int scout = 2158;
        int bonesnapper = 2159;
        int geomancer = 2160;
        return remtravelCries(escort(731))
                .at(1, e -> e.tell(-1000327))
                .at(6, e -> e.tell(-1000328))
                .at(7, e -> {
                    e.ambushNear(scout, 11, 2.7);
                    e.ambushNear(bonesnapper, 11, 3.6);
                })
                .at(10, e -> e.tell(-1000329))
                .at(15, e -> e.tell(-1000330))
                .at(16, e -> e.tell(-1000331))
                .at(17, e -> {
                    e.ambushNear(scout, 11, 2.7);
                    e.ambushNear(bonesnapper, 11, 3.6);
                })
                .at(18, e -> e.tell(-1000332))
                .at(27, e -> e.tell(-1000333))
                .at(28, e -> e.say(-1000334))
                .at(29, e -> e.tell(-1000335))
                .at(30, e -> {
                    e.ambushNear(scout, 11, 2.7);
                    e.ambushNear(bonesnapper, 11, 3.6);
                    e.ambushNear(geomancer, 11, 3.1);
                })
                .at(32, e -> e.tell(-1000336))
                .at(42, e -> {
                    e.tell(-1000337);
                    e.complete();
                })
                .at(43, e -> e.say(-1000338));
    }

    private static EscortPlan remtravelCries(EscortPlan plan) {
        return plan.faction(EscortFactions.ALLIANCE_PASSIVE, 0).battleCry(938, 939, 940, 941, 942, 943);
    }

    // Stonetalon Mountains

    private static EscortPlan kaya() {
        return escort(6523).faction(EscortFactions.HORDE_PASSIVE, IMMUNE_TO_NPC)
                .start(e -> e.say(-1000357))
                .at(17, e -> {
                    e.say(-1000358);
                    e.ambush(11910, -50.75f, -500.77f, -46.13f, 0.4f);
                    e.ambush(11912, -40.05f, -510.89f, -46.05f, 1.7f);
                    e.ambush(11913, -32.21f, -499.20f, -45.35f, 2.8f);
                })
                .at(19, e -> {
                    e.say(-1000359);
                    e.complete();
                });
    }

    // Ashenvale

    private static EscortPlan feero() {
        int assassin = 3879;
        int scout = 3893;
        int balizar = 3899;
        return escort(976).running().backAtOnce().faction(EscortFactions.ALLIANCE_NEUTRAL_PASSIVE, IMMUNE_TO_NPC)
                .start(e -> e.tell(-1000771))
                .at(15, e -> {
                    e.say(-1000772);
                    for (int i = 0; i < 4; i++) {
                        e.ambushNear(assassin, 30, 1.25 - Math.PI / 4 * i);
                    }
                    e.whenAmbushOver(x -> x.say(-1000773));
                })
                .at(21, e -> {
                    e.say(-1000774);
                    for (int i = 0; i < 3; i++) {
                        Creature c = e.ambushNear(scout, 30, 0.95 - Math.PI / 3 * i);
                        if (i == 1) {
                            e.speak(c, e.npc, -1000775);
                        }
                    }
                    e.whenAmbushOver(x -> x.say(-1000776));
                })
                .at(30, e -> {
                    e.say(-1000777);
                    e.speak(e.ambush(balizar, 4243.12f, 108.22f, 38.12f, 3.62f), null, -1000778);
                    e.ambush(3898, 4240.95f, 114.04f, 38.35f, 3.56f);
                    e.ambush(3900, 4235.78f, 118.09f, 38.08f, 4.12f);
                    e.whenAmbushOver(x -> x.say(-1000780));
                })
                .at(31, Escort::complete)
                .aggro(e -> {
                    if (e.foeEntry() == balizar) {
                        e.say(-1000779);
                    }
                });
    }

    private static EscortPlan ruul() {
        int bearForm = 20514;
        return escort(6482).faction(EscortFactions.HORDE_NEUTRAL_PASSIVE, Unit.UNIT_FLAG_IMMUNE_TO_PLAYER)
                .start(e -> e.stand(Posture.UNIT_STAND_STATE_STAND))
                .at(14, e -> thistlefur(e, 3425.33f, -595.93f, 178.31f))
                .at(31, e -> thistlefur(e, 3245.34f, -506.66f, 150.05f))
                .at(32, e -> {
                    e.immuneToNpcs(true);
                    e.dropAura(bearForm);
                    e.facePlayer();
                    e.complete();
                })
                .at(33, e -> {
                    e.tell(-1010022);
                    e.facePlayer();
                    e.emote(EMOTE_BOW);
                    e.run(true);
                })
                .at(34, e -> e.cast(e.npc, bearForm));
    }

    private static void thistlefur(Escort e, float x, float y, float z) {
        e.ambushAround(3925, x, y, z, 7);
        e.ambushAround(3924, x, y, z, 7);
        e.ambushAround(3926, x, y, z, 7);
    }

    private static EscortPlan torek() {
        int rend = 11977;
        int thunderclap = 8078;
        return escort(6544).running().casts(rend, 5_000, 20_000).castsOnSelf(thunderclap, 8_000, 30_000)
                .start(e -> e.tell(-1000106))
                .at(2, e -> e.tell(-1000107))
                .at(9, e -> e.tell(-1000108))
                .at(20, e -> {
                    e.ambush(12860, 1776.73f, -2049.06f, 109.83f, 1.54f);
                    e.ambush(12896, 1774.64f, -2049.41f, 109.83f, 1.40f);
                    e.ambush(12897, 1778.73f, -2049.50f, 109.83f, 1.67f);
                })
                .at(21, e -> {
                    e.tell(-1000109);
                    e.complete();
                })
                .at(22, e -> e.tell(-1000110));
    }

    private static EscortPlan muglash() {
        int brazier = 178247;
        return escort(6641).faction(EscortFactions.HORDE_NEUTRAL_PASSIVE, 0)
                .start(e -> e.tell(-1000501))
                .at(1, e -> e.tell(-1000502))
                .at(25, e -> {
                    e.pause();
                    e.tell(-1000503);
                    e.unlock(brazier, 10, true);
                    e.count = 1;
                })
                .used(brazier, e -> {
                    if (e.count != 1) {
                        return;
                    }
                    e.count = 2;
                    e.unlock(brazier, 10, false);
                    e.tell(-1000504);
                    e.after(10_000, KalimdorEscorts::firstNaga);
                })
                .at(27, e -> e.say(-1000509))
                .at(28, e -> e.say(-1000510));
    }

    private static void firstNaga(Escort e) {
        e.tell(-1000505);
        e.ambush(3712, 3629.92f, 1169.99f, -3.44f, 0);
        e.ambush(3713, 3617.85f, 1097.72f, -4.08f, 0);
        e.ambush(3717, 3583.15f, 1165.57f, -5.36f, 0);
        e.whenAmbushOver(x -> {
            x.say(-1000506);
            x.after(9_000, KalimdorEscorts::secondNaga);
        });
    }

    private static void secondNaga(Escort e) {
        int vorsha = 12940;
        e.ambush(3711, 3575.01f, 1119.87f, -4.25f, 0);
        e.ambush(3715, 3606.94f, 1176.38f, -2.96f, 0);
        e.ambush(3944, 3651.54f, 1155.55f, -3.96f, 0);
        e.whenAmbushOver(x -> x.after(5_000, y -> {
            y.ambush(vorsha, 3630.21f, 1190.35f, -16.62f, 0);
            y.whenAmbushOver(z -> {
                z.emote(EMOTE_CHEER);
                z.tell(-1000507);
                z.complete();
                z.after(3_000, w -> w.tell(-1000508));
                z.after(8_000, Escort::goOn);
            });
        }));
    }

    // Desolace

    private static EscortPlan dalinda() {
        return escort(1440).faction(EscortFactions.ALLIANCE_NEUTRAL_PASSIVE, IMMUNE_TO_NPC)
                .start(e -> e.stand(Posture.UNIT_STAND_STATE_STAND))
                .at(18, Escort::complete);
    }

    private static EscortPlan melizza() {
        int cage = 177706;
        int hornizz = 6019;
        int marauder = 4659;
        return escort(6132)
                .start(e -> e.door(cage, 5, true))
                .at(1, e -> {
                    e.tell(-1000784);
                    e.faction(EscortFactions.NEUTRAL_PASSIVE);
                    e.door(cage, 20, false);
                })
                .at(4, e -> {
                    for (int i = 0; i < 2; i++) {
                        e.ambushAround(marauder, -1291.492f, 2644.650f, 111.556f, 7);
                        e.ambushAround(marauder, -1306.730f, 2675.163f, 111.561f, 7);
                    }
                })
                .at(9, e -> {
                    for (int i = 0; i < 3; i++) {
                        e.ambushAround(4660, -1393.194f, 2429.465f, 88.689f, 10);
                        e.ambushAround(4655, -1393.194f, 2429.465f, 88.689f, 10);
                    }
                })
                .at(12, e -> {
                    e.pause();
                    e.after(1_000, x -> {
                        x.tell(-1000785);
                        x.complete();
                        x.npc.restoreOriginalFaction();
                        x.run(true);
                        x.goOn();
                    });
                })
                .at(19, e -> {
                    e.pause();
                    e.face(4.71f);
                    e.after(2_000, x -> x.say(-1000786));
                    e.after(6_000, x -> x.say(-1000787));
                    e.after(11_000, x -> x.say(-1000788));
                    e.after(15_000, Escort::goOn);
                    e.after(21_000, x -> x.answer(hornizz, 60, -1010030));
                    e.after(31_000, x -> x.answer(hornizz, 60, -1010031));
                });
    }

    // Dustwallow Marsh

    private static EscortPlan stinky(int quest) {
        int bogbean = 20939;
        return escort(quest).faction(EscortFactions.NEUTRAL_PASSIVE, 0)
                .start(e -> {
                    e.say(-1000958);
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                })
                .at(6, e -> e.say(-1000959))
                .at(11, e -> e.say(-1001141))
                .at(25, e -> e.say(-1001142))
                .at(26, e -> {
                    e.say(-1001143);
                    e.faceObject(bogbean, 100);
                })
                .at(27, e -> e.tell(-1001144))
                .at(30, e -> e.emote(EMOTE_STATE_USE))
                .towards(31, e -> e.emote(0))
                .at(31, e -> e.say(-1001145))
                .at(40, e -> {
                    e.complete();
                    e.tell(-1000962);
                })
                .at(41, e -> e.say(-1010032))
                .battleCry(-1000960, -1000961, -1001146, -1001147);
    }

    /** Ogron questions Reethe, and Reethe's friends walk in. */
    private static EscortPlan ogron() {
        int reethe = 4980;
        int fakeShot = 7105;
        return escort(1273).backAtOnce().faction(EscortFactions.FRIEND_PASSIVE, IMMUNE_TO_NPC)
                .start(e -> e.tell(-1000452))
                .at(10, e -> e.say(-1000453))
                .at(11, e -> e.answer(reethe, 40, -1000454))
                .at(12, e -> {
                    e.pause();
                    e.after(5_000, x -> x.answer(reethe, 40, -1000455));
                    e.after(10_000, x -> x.say(-1000456));
                    e.after(15_000, x -> x.answer(reethe, 40, -1000457));
                    e.after(20_000, x -> {
                        x.say(-1000458);
                        x.answer(reethe, 40, -1000459);
                    });
                    e.after(25_000, x -> x.answer(reethe, 40, -1000460));
                    e.after(30_000, x -> {
                        x.answer(reethe, 40, -1000461);
                        guests(x);
                    });
                    e.after(35_000, x -> x.answer(CALDWELL, 40, -1000462));
                    e.after(40_000, x -> x.answer(CALDWELL, 40, -1000463));
                    e.after(45_000, x -> {
                        x.answer(HALLAN, 40, -1000464);
                        x.castBy(x.nearest(HALLAN, 40), x.nearest(reethe, 40), fakeShot);
                    });
                    e.after(50_000, x -> {
                        x.answer(reethe, 40, -1000465);
                        x.answer(reethe, 40, -1000466);
                    });
                    e.after(55_000, x -> {
                        x.answer(CALDWELL, 40, -1000467);
                        x.say(-1000468);
                    });
                    e.after(60_000, x -> {
                        x.turnHostile(THERAMORE_HOSTILE, CALDWELL, HALLAN, SKIRMISHER);
                        x.whenAmbushOver(y -> {
                            y.after(5_000, z -> {
                                z.complete();
                                z.say(-1000469);
                            });
                            y.after(10_000, z -> z.answer(reethe, 40, -1000470));
                            y.after(15_000, z -> {
                                z.say(-1000471);
                                z.run(true);
                                z.goOn();
                            });
                        });
                    });
                });
    }

    private static final int CALDWELL = 5046;
    private static final int HALLAN = 5045;
    private static final int SKIRMISHER = 5044;
    private static final int THERAMORE_HOSTILE = 151;

    private static void guests(Escort e) {
        int[] who = {CALDWELL, HALLAN, SKIRMISHER, SKIRMISHER};
        for (int i = 0; i < who.length; i++) {
            Creature c = e.summon(who[i], -3383.50f, -3203.38f, 36.15f, 0, 300_000);
            if (c != null) {
                c.setFaction(Escort.GENERIC_FRIENDLY);
                e.walk(c, -3371.41f - 2 * i, -3212.18f + 2 * i, 34.21f);
            }
        }
    }

    /** He fights the player himself and runs when he is losing. */
    private static EscortPlan morokk() {
        int hostile = 168;
        return escort(1173).running()
                .at(1, e -> {
                    e.pause();
                    e.tell(-1000499);
                    e.flag(Unit.UNIT_FLAG_IMMUNE_TO_PLAYER, false);
                    e.faction(hostile);
                    e.attackPlayer();
                })
                .yields(30, e -> {
                    e.complete();
                    e.flag(Unit.UNIT_FLAG_IMMUNE_TO_PLAYER, true);
                    e.say(-1000500);
                    e.goOn();
                });
    }

    // Tanaris, Feralas, Un'Goro

    private static EscortPlan robot(int quest) {
        return escort(quest).faction(EscortFactions.FRIEND_ACTIVE, IMMUNE_TO_NPC)
                .start(e -> {
                    e.tell(-1000287);
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                })
                .aggro(e -> e.sayOneOf(10, -1000288, -1000289));
    }

    private static EscortPlan oox17() {
        int scorpion = 7803;
        int scofflaw = 7805;
        return robot(648)
                .at(23, e -> {
                    e.say(-1000290);
                    e.ambush(scorpion, -8340.70f, -4448.17f, 9.17f, 3.10f);
                    e.ambush(scorpion, -8343.18f, -4444.35f, 9.44f, 2.35f);
                    e.ambush(scorpion, -8348.70f, -4457.80f, 9.58f, 2.02f);
                })
                .at(29, e -> {
                    e.say(-1000290);
                    e.ambush(scofflaw, -7488.02f, -4786.56f, 10.67f, 3.74f);
                    e.ambush(5617, -7486.41f, -4791.55f, 10.54f, 3.26f);
                    e.speak(e.ambush(scofflaw, -7488.47f, -4800.77f, 9.77f, 2.50f), null, -1000291);
                })
                .at(35, KalimdorEscorts::robotHome);
    }

    private static EscortPlan oox22() {
        int yeti = 7848;
        int gorilla = 5260;
        return robot(2767)
                .at(12, e -> {
                    e.say(-1000290);
                    e.ambush(yeti, -4841.01f, 1593.91f, 73.42f, 3.98f);
                    e.ambush(yeti, -4837.61f, 1568.58f, 78.21f, 3.13f);
                    e.ambush(yeti, -4841.89f, 1569.95f, 76.53f, 0.68f);
                })
                .at(22, e -> {
                    e.say(-1000290);
                    e.ambush(gorilla, -4595.81f, 2005.99f, 53.08f, 3.74f);
                    e.ambush(gorilla, -4597.53f, 2008.31f, 52.70f, 3.78f);
                    e.ambush(gorilla, -4599.37f, 2010.59f, 52.77f, 3.84f);
                })
                .at(31, e -> {
                    e.say(-1000290);
                    e.ambush(5255, -4425.14f, 2075.87f, 47.77f, 3.77f);
                    e.ambush(5253, -4426.68f, 2077.98f, 47.57f, 3.77f);
                    e.ambush(5254, -4428.33f, 2080.24f, 47.43f, 3.87f);
                    e.ambush(5258, -4430.04f, 2075.54f, 46.83f, 3.81f);
                })
                .at(38, KalimdorEscorts::robotHome);
    }

    static void robotHome(Escort e) {
        e.say(-1000292);
        e.complete();
    }

    private static EscortPlan ame() {
        return escort(4245)
                .start(e -> {
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                    e.faction(e.alliance() ? EscortFactions.ALLIANCE_PASSIVE : EscortFactions.HORDE_PASSIVE);
                    e.immuneToNpcs(false);
                })
                .at(1, e -> e.say(-1000446))
                .at(20, e -> e.say(-1000447))
                .at(38, e -> {
                    e.say(-1000448);
                    e.complete();
                })
                .battleCry(-1000449, -1000450, -1000451);
    }

    // Felwood

    private static EscortPlan arei() {
        int toxicHorror = 7132;
        int wanderer = 7138;
        int stomper = 7139;
        int witherStrike = 5337;
        int transform = 14888;
        return escort(4261).running().faction(EscortFactions.NEUTRAL_PASSIVE, 0).casts(witherStrike, 2_000, 5_000)
                .start(e -> e.tell(-1001159))
                .aggro(e -> {
                    boolean tree = e.foeEntry() == wanderer || e.foeEntry() == stomper;
                    if (tree && (e.count & 1) == 0) {
                        e.count |= 1;
                        e.say(-1001160);
                    } else if (e.foeEntry() == toxicHorror && (e.count & 2) == 0) {
                        e.count |= 2;
                        e.tell(-1001161);
                    }
                })
                .at(37, e -> {
                    e.pause();
                    e.speak(e.npc, e.ambush(stomper, 6573.321f, -1195.213f, 442.489f, 0), -1001162);
                    e.ambush(wanderer, 6573.240f, -1213.475f, 443.643f, 0);
                    e.ambush(wanderer, 6583.354f, -1209.811f, 444.769f, 0);
                    e.whenAmbushOver(x -> {
                        x.say(-1001163);
                        x.after(4_000, y -> y.tell(-1001164));
                        x.after(9_000, y -> y.say(-1001165));
                        x.after(12_000, y -> {
                            y.cast(y.npc, transform);
                            y.tell(-1001166);
                        });
                        x.after(19_000, y -> {
                            y.tell(-1001167);
                            y.complete();
                            y.despawn(10_000);
                        });
                    });
                });
    }

    /** The scripts of the path itself bring the armour, the legionnaires and Trey. */
    private static EscortPlan arkonarin() {
        int cage = 176306;
        int trey = 11141;
        return escort(5203).path(11016).faction(EscortFactions.NEUTRAL_ACTIVE, IMMUNE_TO_NPC)
                .casts(16856, 6_000, 8_500).casts(15496, 2_500, 4_500)
                .start(e -> {
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                    e.door(cage, 5, true);
                })
                .at(1, e -> e.tell(6433))
                .at(83, e -> {
                    e.pause();
                    e.whenGone(trey, Escort::goOn);
                })
                .at(85, e -> {
                    e.facePlayer();
                    e.complete();
                    e.immuneToNpcs(true);
                })
                .aggro(e -> {
                    if (e.random(100) < 80) {
                        e.sayOneOf(3, 6801, 6802, 6803);
                    }
                });
    }

    // Thousand Needles

    private static EscortPlan lakota() {
        return escort(4904).faction(EscortFactions.HORDE_NEUTRAL_ACTIVE, 0)
                .start(e -> e.tell(-1000365))
                .at(9, e -> bandits(e, -1000366, -4905.479f, -2062.733f, 84.352f, -4915.201f, -2073.528f, 84.733f))
                .at(15, e -> bandits(e, -1000367, -4878.883f, -1986.948f, 91.966f, -4877.504f, -1966.113f, 91.859f))
                .at(22, e -> bandits(e, -1000368, -4767.985f, -1873.169f, 90.192f, -4788.861f, -1888.008f, 89.888f))
                .at(46, e -> {
                    e.say(-1000369);
                    e.complete();
                });
    }

    private static void bandits(Escort e, int text, float x1, float y1, float z1, float x2, float y2, float z2) {
        int grimBandit = 10758;
        e.say(text);
        e.ambush(grimBandit, x1, y1, z1, 0);
        e.ambush(grimBandit, x2, y2, z2, 0);
    }

    private static EscortPlan paoka() {
        int wyvern = 4107;
        return escort(4770).faction(EscortFactions.HORDE_NEUTRAL_ACTIVE, 0)
                .start(e -> e.tell(-1000362))
                .at(16, e -> {
                    e.say(-1000363);
                    e.ambush(wyvern, -4990.606f, -906.057f, -5.343f, 0);
                    e.ambush(wyvern, -4970.241f, -927.378f, -4.951f, 0);
                    e.ambush(wyvern, -4985.364f, -952.528f, -5.199f, 0);
                })
                .at(27, e -> e.say(-1000364))
                .at(28, Escort::complete);
    }

    // Azuremyst and Bloodmyst Isle

    private static EscortPlan magwin() {
        int cowlen = 17311;
        return escort(9528).faction(EscortFactions.ALLIANCE_NEUTRAL_ACTIVE, IMMUNE_TO_NPC)
                .at(1, e -> {
                    e.stand(Posture.UNIT_STAND_STATE_STAND);
                    e.say(-1000111);
                    e.facePlayer();
                })
                .at(21, e -> e.say(-1000113))
                .at(34, e -> {
                    e.run(true);
                    e.say(-1000114);
                    e.complete();
                })
                .at(35, e -> e.answer(cowlen, 30, -1000184))
                .at(36, e -> e.say(-1000116))
                .at(37, e -> e.tell(-1000115))
                .at(38, e -> {
                    e.pause();
                    e.despawn(10_000);
                })
                .aggro(e -> e.sayOneOf(2, -1000112));
    }

    /** Two charges and then Sironas, who was safe until the second one. */
    private static EscortPlan legoso() {
        int sironas = 17678;
        return escort(9759).running().faction(EscortFactions.ALLIANCE_NEUTRAL_ACTIVE, 0)
                .start(e -> e.tell(-1000185))
                .at(23, e -> e.say(-1000186))
                .towards(24, e -> e.say(-1001198))
                .at(24, e -> {
                    e.pause();
                    e.face(1.334f);
                    e.stand(Posture.UNIT_STAND_STATE_KNEEL);
                    e.after(10_000, x -> x.tell(-1001199));
                    e.after(28_000, x -> {
                        x.say(-1001200);
                        x.stand(Posture.UNIT_STAND_STATE_STAND);
                        x.goOn();
                    });
                })
                .at(26, e -> {
                    e.pause();
                    e.face(1.099f);
                    countDown(e);
                    e.after(7_000, x -> {
                        x.emote(EMOTE_CHEER);
                        x.say(-1001204);
                    });
                    e.after(13_000, Escort::goOn);
                })
                .at(34, e -> {
                    e.face(0.942f);
                    e.say(-1001205);
                    e.after(3_000, x -> x.tell(-1001206));
                })
                .at(36, e -> {
                    e.face(0.862f);
                    e.say(-1001207);
                    e.after(5_000, x -> x.say(-1001208));
                })
                .at(38, e -> {
                    e.pause();
                    e.face(5.961f);
                    e.stand(Posture.UNIT_STAND_STATE_KNEEL);
                    e.after(10_000, x -> x.say(-1001209));
                    e.after(27_000, x -> x.tell(-1001210));
                    e.after(31_000, x -> {
                        x.stand(Posture.UNIT_STAND_STATE_STAND);
                        x.goOn();
                    });
                })
                .at(39, e -> {
                    e.face(5.654f);
                    countDown(e);
                })
                .at(40, e -> {
                    e.pause();
                    e.say(-1001211);
                    e.after(1_000, x -> x.provoke(sironas, 40));
                    e.whenAmbushOver(x -> {
                        x.after(5_000, y -> y.say(-1001212));
                        x.after(7_000, y -> {
                            y.emote(EMOTE_CHEER);
                            y.complete();
                        });
                        x.after(14_000, y -> y.say(-1001213));
                        x.after(19_000, Escort::goOn);
                    });
                });
    }

    private static void countDown(Escort e) {
        e.after(1_000, x -> x.say(-1001201));
        e.after(2_000, x -> x.say(-1001202));
        e.after(3_000, x -> x.say(-1001203));
    }

    // Winterspring: Guardians of the Altar

    private static final int FIRE_OF_ELUNE = 177417;
    private static final int ALTAR_OF_ELUNE = 177404;
    private static final int PRIESTESS_OF_ELUNE = 12116;
    private static final int RANSHALLA_WAITING = 18953;
    private static final int PLAY_MS = 600_000;

    private static EscortPlan ranshalla() {
        EscortPlan plan = escort(4901).faction(EscortFactions.ALLIANCE_NEUTRAL_PASSIVE, 0)
                .start(e -> e.say(-1000739))
                .at(3, e -> e.tell(-1000707))
                .at(39, e -> {
                    e.pause();
                    e.tell(-1000713);
                    e.after(2_000, x -> x.say(-1000714));
                    e.after(5_000, x -> channel(x, ALTAR_OF_ELUNE));
                })
                .at(41, e -> {
                    e.appear(177415, 20, 115);
                    e.faceObject(ALTAR_OF_ELUNE, 20);
                })
                .at(42, e -> {
                    e.pause();
                    e.say(-1000716);
                    priestessesOfElune(e);
                })
                .at(44, e -> {
                    e.pause();
                    e.faceObject(ALTAR_OF_ELUNE, 20);
                })
                .used(FIRE_OF_ELUNE, e -> lit(e, FIRE_OF_ELUNE))
                .used(ALTAR_OF_ELUNE, e -> lit(e, ALTAR_OF_ELUNE));
        for (int cavern : new int[] {10, 15, 20, 25, 36}) {
            plan.at(cavern, e -> channel(e, FIRE_OF_ELUNE));
        }
        return plan;
    }

    /** She waits until somebody uses the object. */
    private static void channel(Escort e, int object) {
        e.pause();
        e.count = object;
        e.unlock(object, 10, true);
        e.faceObject(object, 10);
        e.sayOneOf(3, -1000708, -1000709, -1000710);
        e.say(-1000738);
        e.cast(e.npc, RANSHALLA_WAITING);
    }

    private static void lit(Escort e, int object) {
        if (e.count != object) {
            return;
        }
        e.count = 0;
        e.unlock(object, 10, false);
        if (object == ALTAR_OF_ELUNE) {
            e.say(-1000715);
        } else {
            e.sayOneOf(2, -1000711, -1000712);
        }
        e.after(2_000, x -> {
            x.stopCasting();
            x.dropAura(RANSHALLA_WAITING);
            x.goOn();
        });
    }

    private static void priestessesOfElune(Escort e) {
        Creature first = e.summon(PRIESTESS_OF_ELUNE, 5515.98f, -4903.43f, 846.30f, 4.58f, PLAY_MS);
        Creature second = e.summon(PRIESTESS_OF_ELUNE, 5501.94f, -4920.20f, 848.69f, 6.15f, PLAY_MS);
        if (first == null || second == null) {
            return;
        }
        e.walk(first, 5518.38f, -4913.47f, 845.57f);
        e.walk(second, 5510.36f, -4921.17f, 846.33f);
        // The second one needs four seconds to get there.
        e.after(4_000, x -> x.speak(second, null, -1000717));
        e.after(5_000, x -> x.speak(first, null, -1000718));
        e.after(9_000, x -> x.say(-1000719));
        e.after(13_000, x -> {
            x.say(-1000720);
            x.goOn();
        });
        e.after(17_000, x -> x.speak(second, null, -1000721));
        e.after(21_000, x -> {
            x.speak(second, null, -1000722);
            x.appear(177414, 15, 90);
            x.appear(177416, 15, 90);
        });
        e.after(31_000, x -> {
            x.speak(first, null, -1000723);
            x.walk(first, 5518.51f, -4917.56f, 845.23f);
        });
        e.after(38_000, x -> x.speak(first, null, -1000724));
        e.after(43_000, x -> x.speak(first, null, -1000725));
        e.after(47_000, x -> x.speak(first, null, -1000726));
        e.after(52_000, x -> {
            x.speak(first, null, -1000727);
            wildkinOfElune(x, first, second);
        });
    }

    private static void wildkinOfElune(Escort e, Creature first, Creature second) {
        int guardianOfElune = 12140;
        int voiceOfElune = 12152;
        int bindWildkin = 18994;
        Creature guardian = e.summon(guardianOfElune, 5497.35f, -4906.49f, 850.83f, 2.76f, PLAY_MS);
        if (guardian != null) {
            e.walk(guardian, 5511.31f, -4913.82f, 847.17f);
        }
        Creature voice = e.summon(voiceOfElune, 5514.4f, -4918f, 845.5f, 0, 30_000);
        e.after(20_000, x -> {
            x.speak(voice, null, -1000729);
            x.speak(second, null, -1000728);
            x.walk(second, 5514.40f, -4921.16f, 845.49f);
            x.castBy(guardian, guardian, bindWildkin);
        });
        e.after(28_000, x -> x.speak(second, null, -1000730));
        e.after(32_000, x -> x.speak(second, null, -1000731));
        e.after(38_000, x -> x.speak(first, null, -1000732));
        e.after(43_000, x -> {
            x.speak(first, null, -1000733);
            x.goAway(guardian, 5497.35f, -4906.49f, 850.83f);
        });
        e.after(48_000, x -> {
            x.speak(first, null, -1000734);
            x.goAway(first, 5515.98f, -4903.43f, 846.30f);
        });
        e.after(52_000, x -> {
            x.speak(second, null, -1000735);
            x.goAway(second, 5501.94f, -4920.20f, 848.69f);
        });
        e.after(68_000, x -> {
            x.facePlayer();
            x.tell(-1000736);
        });
        e.after(70_000, x -> {
            x.say(-1000737);
            x.faceObject(ALTAR_OF_ELUNE, 20);
            x.stand(Posture.UNIT_STAND_STATE_KNEEL);
            x.complete();
            x.despawn(60_000);
        });
    }

    // Thousand Needles

    private static EscortPlan kanati() {
        int galakAssassin = 10720;
        return escort(4966).path(10638).backAtOnce().faction(EscortFactions.HORDE_NEUTRAL_ACTIVE, 0)
                .at(1, e -> {
                    e.immuneToNpcs(false);
                    e.say(6149);
                    for (int i = 0; i < 3; i++) {
                        e.ambush(galakAssassin, -4867.388f, -1357.354f, -48.226f, 0);
                    }
                })
                .at(2, e -> {
                    e.immuneToNpcs(true);
                    e.complete();
                });
    }

    // Razorfen Downs

    /** How long after the last step of the ritual the next one comes; what they are is in {@link #ritual}. */
    private static final int[] RITUAL_MS = {1_000, 1_000, 39_000, 20_000, 20_000, 40_000, 40_000, 20_000, 40_000,
        20_000, 3_000};
    private static final float[][] IDOL_ROOM = {{2582.79f, 954.392f, 52.4821f}, {2569.42f, 956.380f, 52.2732f},
        {2570.62f, 942.393f, 53.7433f}};
    private static final int IDOL_SHUTDOWN = 12774;

    private static EscortPlan belnistrasz() {
        int fireball = 9053;
        int frostNova = 11831;
        return escort(3525).running().faction(EscortFactions.NEUTRAL_ACTIVE, 0)
                .start(e -> e.tell(-1129005))
                .at(24, e -> {
                    e.say(-1129006);
                    e.pause();
                    e.busy(true);
                    e.afterAll(RITUAL_MS[0], KalimdorEscorts::ritual);
                })
                .casts(fireball, 1_000, 2_500)
                .casts(frostNova, 6_000, 12_500);
    }

    private static void ritual(Escort e) {
        switch (e.count) {
            case 0 -> e.cast(e.npc, IDOL_SHUTDOWN);
            case 1, 2, 4, 6 -> idolRoom(e, false);
            case 3 -> e.say(-1129009);
            case 5 -> {
                idolRoom(e, false);
                e.say(-1129010);
            }
            case 7 -> e.say(-1129011);
            case 8 -> idolRoom(e, true);
            case 9 -> e.say(-1129012);
            default -> {
                ritualDone(e);
                return;
            }
        }
        e.count++;
        e.afterAll(RITUAL_MS[e.count], KalimdorEscorts::ritual);
    }

    private static void idolRoom(Escort e, boolean last) {
        int plaguemaw = 7356;
        int[] quilboars = {7333, 7333, 7329, 7335};
        float[] at = IDOL_ROOM[e.random(IDOL_ROOM.length)];
        if (last) {
            e.ambushNearest(plaguemaw, at[0], at[1], at[2], 0);
            return;
        }
        for (int boar : quilboars) {
            float[] beside = e.spotAround(at, 2);
            e.ambushNearest(boar, beside[0], beside[1], beside[2], 0);
        }
    }

    private static void ritualDone(Escort e) {
        int brazier = 152097;
        int roomShake = 12816;
        int hour = 3_600;
        e.complete();
        e.appear(brazier, 10, hour);
        e.stopCasting();
        e.dropAura(IDOL_SHUTDOWN);
        e.busy(false);
        e.cast(e.npc, roomShake);
        for (int fire : new int[] {151951, 151952, 151973}) {
            e.vanish(fire, 40);
        }
        e.goOn();
    }
}
