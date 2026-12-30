package org.tbc.world.escort;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;

import java.util.List;

import static org.tbc.world.escort.EscortPlan.escort;
import static org.tbc.world.escort.EscortPlan.stand;

/**
 * Quests that are a fight with, or beside, the NPC that the player talked to.
 *
 * <p>Changes when: such a quest is added or corrected.
 * <p>Works with: {@link EscortBook} (collects them), {@link EscortPlan} (each is written as one), {@link SafePassage}
 * and {@link Counterattack} (the two that need a class of their own).
 */
final class Rivals {
    private static final int HOSTILE = 168;
    private static final int EMOTE_BEG = 20;

    private Rivals() {}

    static List<EscortPlan> all() {
        return List.of(calvin(), dashel(), slim(), hendel(), faerleia(), secondTrial(), bartleby(),
                SafePassage.plan(), Counterattack.plan());
    }

    /** A Rogue's Deal, in Tirisfal Glades. */
    private static EscortPlan calvin() {
        int food = 2639;
        return stand(590).faction(HOSTILE, Unit.UNIT_FLAG_IMMUNE_TO_PLAYER)
                .start(Escort::attackPlayer)
                .yields(15, e -> {
                    e.after(5_000, x -> x.say(-1000356));
                    e.after(12_500, x -> {
                        x.complete();
                        x.cast(x.npc, food);
                    });
                    e.after(20_000, Escort::settle);
                });
    }

    /** Beat Bartleby, in Stormwind. */
    private static EscortPlan bartleby() {
        return stand(1640).faction(HOSTILE, 0).start(Escort::attackPlayer).yields(15, e -> {
            e.complete();
            e.settle();
        });
    }

    /** The Missing Diplomat, in Old Town: with two thugs who run up from the corner. */
    private static EscortPlan dashel() {
        int thug = 4969;
        return stand(1447).faction(189, 0)
                .start(e -> {
                    e.tell(1961);
                    e.walk(e.summon(thug, -8687.311f, 446.7531f, 100.056f, 5.12632f, 120_000), -8684.558f, 442.7352f,
                            99.48f);
                    e.walk(e.summon(thug, -8669.205f, 448.4405f, 99.749f, 3.75387f, 120_000), -8675.7f, 443.8787f,
                            99.642f);
                    e.after(2_000, Escort::attackPlayer);
                    e.afterAll(3_000, x -> x.loose(thug));
                })
                .yields(20, e -> {
                    e.say(1712);
                    e.emote(EMOTE_BEG);
                    e.after(4_000, x -> x.say(1713));
                    List<Creature> left = e.company();
                    int[] answers = {1716, 1715};
                    for (int i = 0; i < left.size(); i++) {
                        Creature c = left.get(i);
                        int text = answers[i];
                        e.after(7_000 + 1_500 * i, x -> x.speak(c, null, text));
                        e.after(9_500 + 1_500 * i, x -> x.goAway(c, c.spawnX, c.spawnY, c.spawnZ));
                    }
                    e.after(left.isEmpty() ? 7_000 : 12_000, x -> {
                        x.complete();
                        x.settle();
                    });
                });
    }

    /** The Missing Diplomat, in Menethil: Mikhail gives the quest, and Slim makes for the door. */
    private static EscortPlan slim() {
        int stealth = 1785;
        int friend = 4971;
        return escort(1249).performedBy(4962).backAtOnce()
                .start(e -> e.cast(e.npc, stealth))
                .at(3, e -> {
                    e.run(true);
                    e.dropAura(stealth);
                    e.faction(HOSTILE);
                    e.flag(Unit.UNIT_FLAG_IMMUNE_TO_PLAYER, false);
                })
                .aggro(e -> {
                    if (e.count++ == 0) {
                        e.say(-1000977);
                        e.ambushPlayer(friend, e.npc.x + 2, e.npc.y, e.npc.z, e.npc.o);
                    }
                })
                .yields(20, e -> e.company().forEach(c -> {
                    e.speak(c, null, -1000979);
                    e.goAway(c, c.spawnX, c.spawnY, c.spawnZ);
                }), e -> {
                    e.pause();
                    e.after(2_000, x -> {
                        x.facePlayer();
                        x.say(-1000978);
                    });
                    e.after(6_000, x -> x.say(-1000980));
                    e.after(13_000, x -> {
                        x.complete();
                        x.after(1_000, y -> y.despawn(0));
                    });
                })
                .last(Escort::fail);
    }

    /**
     * The Missing Diplomat, outside Theramore: Tervosh, Jaina and Pained come to take Hendel away. What Tervosh says
     * and does is a script of the world database.
     */
    private static EscortPlan hendel() {
        int sentry = 5184;
        int tervosh = 4967;
        int teleport = 7079;
        return stand(1324).faction(HOSTILE, 0)
                .start(e -> {
                    e.attackPlayer();
                    e.rally(sentry, 40, HOSTILE);
                })
                .yields(20, e -> {
                    e.say(-1000415);
                    e.scatter(-2917.56f, -3329.90f, 30.37f);
                    e.arrive(4968, -2858.12f, -3358.47f, 36.0863f, -2879.698f, -3347.789f, 34.7729f);
                    e.arrive(4965, -2857.38f, -3351.37f, 34.178f, -2879.96f, -3344.47f, 34.6705f);
                    Creature mage = e.arrive(tervosh, -2857.6045f, -3354.785f, 35.3696f, -2881.5466f, -3346.4775f,
                            34.1437f);
                    e.ownWay(mage);
                })
                .hitBy(teleport, Escort::complete);
    }

    /** Pyrewood Ambush, in Silverpine: the council comes back in four groups. */
    private static EscortPlan faerleia() {
        return stand(452).faction(EscortFactions.HORDE_NEUTRAL_ACTIVE, 0)
                .start(e -> {
                    e.tell(-1000553);
                    e.after(10_000, Rivals::council);
                });
    }

    private static final int[][] COUNCIL = {{2060}, {2061, 2062}, {2063, 2064, 2066}, {2065, 2067, 2068}};
    private static final float[][] DOOR = {{-398.35f, 1510.75f}, {-396.41f, 1511.06f}, {-397.45f, 1509.56f}};

    private static void council(Escort e) {
        int drinkPotion = 3359;
        int[] group = COUNCIL[e.count++];
        for (int i = 0; i < group.length; i++) {
            e.ambush(group[i], DOOR[i][0], DOOR[i][1], 18.87f, 4.74f);
        }
        e.whenAmbushOver(x -> {
            x.cast(x.npc, drinkPotion);
            if (x.count < COUNCIL.length) {
                x.after(x.count == COUNCIL.length - 1 ? 8_000 : 10_000, Rivals::council);
            } else {
                x.say(-1000554);
                x.complete();
                x.settle();
            }
        });
    }

    /** The Second Trial, in Silvermoon: four champions, one after the other, once the player is ready. */
    private static EscortPlan secondTrial() {
        int harbinger = 182052;
        return stand(9686).ordeal().used(harbinger, 30, e -> {
            if (e.company().isEmpty()) {
                e.wait(17809, 10110.667f, -6628.059f, 4.1f, 2.708f);
                e.wait(17810, 10093.919f, -6634.34f, 4.098f, 1.106f);
                e.wait(17811, 10087.565f, -6617.282f, 4.098f, 5.887f);
                e.wait(17812, 10104.807f, -6611.145f, 4.101f, 4.265f);
                e.after(15_000, Rivals::champion);
            }
        });
    }

    private static void champion(Escort e) {
        e.tell(-1000319 - e.count);
        e.challenge(17809 + e.count);
        e.count++;
        e.whenAmbushOver(x -> {
            if (x.count < 4) {
                x.after(15_000, Rivals::champion);
            } else {
                x.complete();
                x.settle();
            }
        });
    }
}
