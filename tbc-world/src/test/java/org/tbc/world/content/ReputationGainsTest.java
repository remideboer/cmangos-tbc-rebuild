package org.tbc.world.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.entity.ReputationRules;
import org.tbc.world.net.wow8606.Opcodes;

/** Reputation from kills, quests and spells, as the reputation pane of the client shows it. */
class ReputationGainsTest {
    private static final int HUMAN = 1;
    private static final int ORC = 2;
    private static final int DRAENEI = 11;
    private static final int ALLIANCE = 1101;
    private static final int HORDE = 690;
    private static final int HATED = -42_000;
    private static final int EVERY_RANK = 7;

    private static final int BOOTY_BAY = 21;
    private static final int BLOODSAIL = 87;
    private static final int GADGETZAN = 369;
    private static final int HONOR_HOLD = 946;
    private static final int THRALLMAR = 947;
    private static final int ALDOR = 932;
    private static final int SCRYERS = 934;
    private static final int SHATAR = 935;
    private static final int SHATTRATH = 936;
    private static final int OUTLAND = 980;
    private static final int HUMANOID = 737;

    private final ReputationRules rules = new ReputationRules();
    private final Player p = new Player();
    private final List<Map<Integer, Integer>> standings = new ArrayList<>();
    private final List<Integer> appeared = new ArrayList<>();

    @BeforeEach
    void tables() {
        everyone(BOOTY_BAY, 1, 500, 0, 169, 1, 0.5f);
        everyone(GADGETZAN, 7, 500, 0, 169, 1, 0.5f);
        everyone(BLOODSAIL, 0, -6500, ReputationMgr.FLAG_AT_WAR, 0, 0, 0);
        everyone(SHATAR, 39, 0, ReputationMgr.FLAG_PEACE_FORCED, SHATTRATH, 0.5f, 0);
        everyone(SHATTRATH, 59, 0, 0x1C, 0, 0, 0);
        everyone(OUTLAND, 43, 0, ReputationMgr.FLAG_INVISIBLE_FORCED, 0, 0, 0);
        teams(HONOR_HOLD, 38, ALLIANCE, HORDE);
        teams(THRALLMAR, 37, HORDE, ALLIANCE);
        rival(ALDOR, 58, 3500);
        rival(SCRYERS, 62, -3500);
        become(HUMAN, 60, ReputationMgr.TEAM_ALLIANCE);
    }

    private void everyone(int id, int list, int base, int flags, int parent, float takes, float gives) {
        rules.put(new ReputationRules.Faction(id, list, new int[] {1791, 0, 0, 0}, new int[4],
                new int[] {base, 0, 0, 0}, new int[] {flags, 0, 0, 0}, parent, takes, gives, EVERY_RANK));
    }

    private void teams(int id, int list, int friends, int enemies) {
        rules.put(new ReputationRules.Faction(id, list, new int[] {friends, enemies, 0, 0}, new int[4],
                new int[] {0, HATED, 0, 0}, new int[] {16, 6, 0, 0}, OUTLAND, 0, 0, EVERY_RANK));
    }

    private void rival(int id, int list, int draenei) {
        rules.put(new ReputationRules.Faction(id, list, new int[] {255, 1024, 512, 0}, new int[4],
                new int[] {0, draenei, -draenei, 0}, new int[] {80, 80, 80, 0}, SHATTRATH, -1.1f, 1, EVERY_RANK));
    }

    private void become(int race, int level, int team) {
        p.race = race;
        p.clazz = 1;
        p.level = level;
        p.team = team;
        p.reputations.copyFrom(new ReputationMgr());
        p.reputations.begin(rules, race, 1, true);
    }

    private void send(int opcode, byte[] payload) {
        WowBuffer in = new WowBuffer(payload);
        if (opcode == Opcodes.SMSG_SET_FACTION_VISIBLE) {
            appeared.add(in.getU32());
            return;
        }
        assertEquals(Opcodes.SMSG_SET_FACTION_STANDING, opcode);
        in.getFloat();
        Map<Integer, Integer> lists = new LinkedHashMap<>();
        for (int n = in.getU32(); n > 0; n--) {
            lists.put(in.getU32(), in.getU32());
        }
        standings.add(lists);
    }

    private void bounty(int faction, int value, int maxRank, boolean parent) {
        rules.kills.put(HUMANOID, new ReputationRules.Kill(new ReputationRules.Bounty(faction, value, maxRank, parent),
                new ReputationRules.Bounty(0, 0, 0, false), false));
    }

    private void kill(int level, float share) {
        ReputationGains.kill(p, HUMANOID, level, share, this::send);
    }

    private void quest(int id, ReputationRules.Reward... rewards) {
        rules.rewards.put(id, List.of(rewards));
        ReputationGains.quest(p, id, null, this::send);
    }

    /** TP-SL34-691 */
    @Test
    void everyFactionBeginsWhereTheRaceBegins() {
        assertEquals(500, p.reputationStanding(BOOTY_BAY));
        assertEquals(HATED, p.reputationStanding(THRALLMAR));
        assertEquals(0, p.reputations.rank(THRALLMAR));
        assertEquals(0, p.reputations.standing(37), "the client adds where the race begins by itself");
        assertTrue(p.reputations.atWar(BLOODSAIL));
        assertFalse(p.reputations.atWar(THRALLMAR), "the teams are neutral on this server");
        become(DRAENEI, 60, ReputationMgr.TEAM_ALLIANCE);
        assertEquals(3500, p.reputationStanding(ALDOR));
        assertEquals(4, p.reputations.rank(ALDOR), "friendly");
        assertEquals(-3500, p.reputationStanding(SCRYERS));
        p.reputations.copyFrom(new ReputationMgr());
        p.reputations.begin(rules, HUMAN, 1, false);
        assertTrue(p.reputations.atWar(THRALLMAR));
    }

    /** TP-SL34-692 */
    @Test
    void aKillEarnsReputationAndPutsTheFactionInThePane() {
        bounty(HONOR_HOLD, 10, 3, true);
        kill(60, 1);
        assertEquals(10, p.reputationStanding(HONOR_HOLD));
        assertEquals(List.of(38), appeared, "Outland itself never shows");
        assertEquals(List.of(Map.of(38, 10), Map.of(43, 5)), standings);
        kill(60, 0.5f);
        assertEquals(15, p.reputationStanding(HONOR_HOLD), "two players were near");
        assertEquals(1, appeared.size());
        kill(45, 1);
        assertEquals(19, p.reputationStanding(HONOR_HOLD), "three levels under green: 40 percent of 10");
        kill(1, 1);
        assertEquals(21, p.reputationStanding(HONOR_HOLD), "never less than a fifth");
        p.reputations.add(HONOR_HOLD, 3000);
        kill(60, 1);
        assertEquals(3021, p.reputationStanding(HONOR_HOLD), "worth nothing once friendly");
        ReputationGains.kill(p, 1, 60, 1, this::send);
        assertEquals(3021, p.reputationStanding(HONOR_HOLD), "nobody pays for this one");
    }

    /** TP-SL34-693 */
    @Test
    void aBountyByTeamGoesToTheOwnSide() {
        rules.kills.put(HUMANOID, new ReputationRules.Kill(new ReputationRules.Bounty(HONOR_HOLD, 5, 7, false),
                new ReputationRules.Bounty(THRALLMAR, 5, 7, false), true));
        kill(60, 1);
        assertEquals(5, p.reputationStanding(HONOR_HOLD));
        assertEquals(HATED, p.reputationStanding(THRALLMAR));
        become(ORC, 60, 67);
        kill(60, 1);
        assertEquals(HATED, p.reputationStanding(HONOR_HOLD));
        assertEquals(5, p.reputationStanding(THRALLMAR));
    }

    /** TP-SL34-694 */
    @Test
    void relatedFactionsShareInAGain() {
        quest(1, new ReputationRules.Reward(1, ALDOR, 250, 42_999, false));
        assertEquals(250, p.reputationStanding(ALDOR));
        assertEquals(-275, p.reputationStanding(SCRYERS), "what the Aldor like, the Scryers do not");
        assertEquals(125, p.reputationStanding(SHATAR));
        assertEquals(1, standings.size(), "one message");
        assertEquals(58, standings.getFirst().keySet().iterator().next(), "the quest's own faction first");
        quest(2, new ReputationRules.Reward(1, ALDOR, 250, 42_999, true));
        assertEquals(500, p.reputationStanding(ALDOR));
        assertEquals(-275, p.reputationStanding(SCRYERS), "for the Aldor alone");
        rules.spills.put(BOOTY_BAY, List.of(new ReputationRules.Spill(GADGETZAN, 0.5f, 3)));
        quest(3, new ReputationRules.Reward(1, BOOTY_BAY, 5000, 42_999, false));
        assertEquals(3000, p.reputationStanding(GADGETZAN));
        quest(3, new ReputationRules.Reward(1, BOOTY_BAY, 5000, 42_999, false));
        assertEquals(3000, p.reputationStanding(GADGETZAN), "shares up to neutral");
    }

    /** TP-SL34-695 */
    @Test
    void aQuestGivesAllItsRewardsUpToItsMost() {
        rules.rates.put(HONOR_HOLD, new ReputationRules.Rates(2, 1, 1));
        quest(1, new ReputationRules.Reward(1, HONOR_HOLD, 100, 250, false),
                new ReputationRules.Reward(2, BLOODSAIL, -50, 42_999, false));
        assertEquals(200, p.reputationStanding(HONOR_HOLD));
        assertEquals(-6550, p.reputationStanding(BLOODSAIL));
        quest(1, new ReputationRules.Reward(1, HONOR_HOLD, 100, 250, false));
        assertEquals(250, p.reputationStanding(HONOR_HOLD));
        int sent = standings.size();
        quest(1, new ReputationRules.Reward(1, HONOR_HOLD, 100, 250, false));
        assertEquals(sent, standings.size());
        ReputationGains.quest(p, 9, null, this::send);
        ReputationGains.quest(p, 9, QuestExtras.reputation(HONOR_HOLD, 75, 0, 0), this::send);
        assertEquals(400, p.reputationStanding(HONOR_HOLD), "a quest the tables do not know");
    }

    /** TP-SL34-696 */
    @Test
    void aTabardLikeAuraAddsToAGainAndSoftensALoss() {
        p.reputationGains.applyReputationGainMod(10, true);
        ReputationGains.spell(p, HONOR_HOLD, 100, this::send);
        assertEquals(110, p.reputationStanding(HONOR_HOLD));
        ReputationGains.spell(p, HONOR_HOLD, -100, this::send);
        assertEquals(20, p.reputationStanding(HONOR_HOLD));
        p.reputationGains.applyFactionReputationGainMod(HONOR_HOLD, 40, true);
        bounty(HONOR_HOLD, 10, 7, false);
        kill(60, 1);
        assertEquals(35, p.reputationStanding(HONOR_HOLD), "this one only for kills");
    }

    /** TP-SL34-697 */
    @Test
    void theWarFlagFollowsTheStanding() {
        assertTrue(p.reputations.atWar(BLOODSAIL));
        p.reputations.add(BLOODSAIL, 6500);
        assertFalse(p.reputations.atWar(BLOODSAIL), "neutral");
        p.reputations.add(BLOODSAIL, -3001);
        assertTrue(p.reputations.atWar(BLOODSAIL), "hostile");
        p.reputations.add(BLOODSAIL, -100_000);
        assertEquals(HATED, p.reputationStanding(BLOODSAIL));
        p.reputations.add(BLOODSAIL, 100_000);
        assertEquals(42_999, p.reputationStanding(BLOODSAIL));
        assertEquals(EVERY_RANK, p.reputations.rank(BLOODSAIL));
    }

    /** TP-SL34-698 */
    @Test
    void whomThePlayerMeetsAppearsInThePaneOnce() {
        ReputationGains.meet(p, SHATAR, this::send);
        ReputationGains.meet(p, SHATAR, this::send);
        ReputationGains.meet(p, SHATTRATH, this::send);
        ReputationGains.meet(p, 9999, this::send);
        assertEquals(List.of(39), appeared);
        assertEquals(List.of(), standings);
    }

    /** TP-SL34-699 */
    @Test
    void aQuestMayAskForAStandingAndRefuseTooMuchOfIt() {
        rules.demands.put(1036, new ReputationRules.Demand(BLOODSAIL, 3000, BOOTY_BAY, 501));
        assertTrue(ReputationGains.mayTake(p, 1036));
        p.reputations.add(BOOTY_BAY, 1);
        assertFalse(ReputationGains.mayTake(p, 1036));
        assertTrue(ReputationGains.mayTake(p, 1));
        assertFalse(ReputationGains.reached(p, 1036));
        ReputationGains.taken(p, 1036, this::send);
        assertEquals(List.of(0), appeared);
        p.reputations.add(BLOODSAIL, 9500);
        assertTrue(ReputationGains.reached(p, 1036));
        assertTrue(ReputationGains.reached(p, 1));
    }
}
