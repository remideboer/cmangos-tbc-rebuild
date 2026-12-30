package org.tbc.world.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;

/** Who finds which quest with a giver, and with which mark. */
class QuestTermsTest {
    private static final int NPC = 9_001;
    private static final int A = 80_001;
    private static final int B = 80_002;
    private static final int C = 80_003;
    private static final int WARRIOR = 1;
    private static final int MAGE = 8;
    private static final int COOKING = 185;

    private final ObjectMgr mgr = new ObjectMgr();
    private final Content content = new Content(mgr);
    private final GameMap map = new GameMap(0, 0);
    private final Player p = new Player();
    private final List<Integer> sent = new ArrayList<>();
    private Creature giver;

    @BeforeEach
    void giver() {
        p.setHealth(100);
        p.guid = 1;
        p.race = 1;
        p.clazz = WARRIOR;
        p.level = 1;
        mgr.creatures.put(NPC, new CreatureTemplate(NPC, "Giver", 1, 35, 100, 1, Content.UNIT_NPC_FLAG_QUESTGIVER, "", "", 0));
        giver = mgr.spawnCreature(NPC, 0, 0, 0, 0, 0, null);
        map.add(giver);
    }

    private void quest(int id, int previous, QuestPage.Terms terms, int flags) {
        mgr.quests.put(id, new QuestTemplate(id, "Quest " + id, 1, 0, 0, "", "", 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, previous, 0));
        mgr.questExtras.put(id, new QuestExtras(0, flags & 0xF, flags & ~0xF, 0, 0, 0f, 0f, 0, 0, 0, 0));
        mgr.questBook.put(id, new QuestPage(QuestPage.Rewards.NONE, QuestPage.Words.NONE, terms));
        mgr.questGivers.computeIfAbsent(NPC, k -> new ArrayList<>()).add(id);
        mgr.questInvolved.computeIfAbsent(NPC, k -> new ArrayList<>()).add(id);
    }

    private static QuestPage.Terms forWhom(int classes, int skill, int value, int condition, List<Integer> events) {
        return new QuestPage.Terms(2, classes, skill, value, condition, 0, 0, 0, 0, 0, List.of(), events);
    }

    private static QuestPage.Terms order(int group, int next, int nextInChain, int leadsTo) {
        return new QuestPage.Terms(2, 0, 0, 0, 0, group, next, nextInChain, leadsTo, 0, List.of(), List.of());
    }

    private WowBuffer ask(int quest) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(giver.guid);
        b.putU32(quest);
        return b;
    }

    private void accept(int quest) {
        content.acceptQuest(p, map, ask(quest), () -> 0L, (op, bytes) -> sent.add(op));
    }

    private void finish(int quest) {
        accept(quest);
        assertTrue(taken(quest), "quest " + quest);
        content.completeQuest(p, map, ask(quest), () -> 0L, (op, bytes) -> sent.add(op));
        assertTrue(p.rewardedQuests.contains(quest));
    }

    private boolean taken(int quest) {
        return Content.slotOf(p, quest) >= 0;
    }

    private boolean offered(int quest) {
        return content.canTake(p, mgr.quest(quest));
    }

    /** TP-SL34-828: the mark, the menu and the answer to a click all follow the same rule. */
    /** TP-SL34-1017: a level counts only with the setting off; the giver then shows it seven levels ahead in grey. */
    @Test
    void aQuestAsksForALevelOnlyWithTheSettingOff() {
        quest(A, 0, QuestPage.Terms.NONE, 0);
        QuestTemplate q = mgr.quest(A);
        mgr.quests.put(A, new QuestTemplate(A, q.title(), 10, 0));
        assertEquals(Content.DIALOG_STATUS_AVAILABLE, new QuestGiver(mgr).marks.dialogStatus(p, giver));
        Deviation.QUESTS_WITHOUT_LEVEL.set(false);
        try {
            p.level = 2;
            assertEquals(Content.DIALOG_STATUS_NONE, new QuestGiver(mgr).marks.dialogStatus(p, giver));
            p.level = 3;
            assertEquals(QuestTerms.DIALOG_STATUS_UNAVAILABLE, new QuestGiver(mgr).marks.dialogStatus(p, giver));
            accept(A);
            assertEquals(-1, Content.slotOf(p, A));
            p.level = 10;
            assertEquals(Content.DIALOG_STATUS_AVAILABLE, new QuestGiver(mgr).marks.dialogStatus(p, giver));
        } finally {
            Deviation.reset();
        }
        p.level = 1;
        accept(A);
        assertTrue(Content.slotOf(p, A) >= 0);
    }

    @Test
    void aQuestOfAnotherClassIsNotThere() {
        quest(A, 0, forWhom(1 << MAGE - 1, 0, 0, 0, List.of()), 0);
        assertEquals(Content.DIALOG_STATUS_NONE, new QuestGiver(mgr).marks.dialogStatus(p, giver));
        accept(A);
        assertFalse(taken(A));
        p.clazz = MAGE;
        assertEquals(Content.DIALOG_STATUS_AVAILABLE, new QuestGiver(mgr).marks.dialogStatus(p, giver));
        accept(A);
        assertTrue(taken(A));
    }

    @Test
    void aSkillAConditionAndAGameEventCount() {
        quest(A, 0, forWhom(0, COOKING, 50, 0, List.of()), 0);
        assertFalse(offered(A));
        p.skills.setSkill(0, COOKING, 60, 75);
        assertTrue(offered(A));

        quest(B, 0, forWhom(0, 0, 0, 7, List.of()), 0);
        mgr.questBook.conditions = (who, condition) -> condition != 7;
        assertFalse(offered(B));
        mgr.questBook.conditions = (who, condition) -> condition == 7;
        assertTrue(offered(B));

        quest(C, 0, forWhom(0, 0, 0, 0, List.of(3, 4)), 0);
        mgr.questBook.activeEvent = event -> event == 5;
        assertFalse(offered(C));
        mgr.questBook.activeEvent = event -> event == 4;
        assertTrue(offered(C));
    }

    @Test
    void oneQuestOfAGroupShutsOutTheOthers() {
        quest(A, 0, order(90, 0, 0, 0), 0);
        quest(B, 0, order(90, 0, 0, 0), 0);
        accept(A);
        assertFalse(offered(B));
        content.removeQuest(p, new WowBuffer(new byte[] {0}), (op, bytes) -> { });
        assertTrue(offered(B));
        finish(A);
        assertFalse(offered(B));
    }

    @Test
    void aQuestThatNeedsTheWholeGroupWaitsForAllOfIt() {
        quest(A, 0, order(-90, C, 0, 0), 0);
        quest(B, 0, order(-90, C, 0, 0), 0);
        quest(C, 0, QuestPage.Terms.NONE, 0);
        assertFalse(offered(C));
        finish(A);
        assertFalse(offered(C));
        finish(B);
        assertTrue(offered(C));
    }

    @Test
    void anyQuestThatOpensItIsEnough() {
        quest(A, 0, order(0, C, 0, 0), 0);
        quest(B, 0, order(0, -C, 0, 0), 0);
        quest(C, 0, QuestPage.Terms.NONE, 0);
        assertFalse(offered(C));
        accept(B);
        assertTrue(offered(C), "it is enough to have B");
        content.removeQuest(p, new WowBuffer(new byte[] {0}), (op, bytes) -> { });
        assertFalse(offered(C));
        finish(A);
        assertTrue(offered(C));
    }

    @Test
    void theNextQuestOfAChainWaitsAndAnEarlierOneGoes() {
        quest(A, 0, order(0, 0, B, 0), 0);
        quest(B, 0, QuestPage.Terms.NONE, 0);
        assertTrue(offered(B));
        accept(A);
        assertFalse(offered(B));
        content.removeQuest(p, new WowBuffer(new byte[] {0}), (op, bytes) -> { });
        accept(B);
        assertFalse(offered(A));
    }

    @Test
    void aQuestThatOnlyShowsTheWayGoesWithItsGoal() {
        quest(A, 0, order(0, 0, 0, B), 0);
        quest(B, A, QuestPage.Terms.NONE, 0);
        assertTrue(offered(B), "nobody needs the one that shows the way");
        accept(A);
        assertFalse(offered(B));
        content.removeQuest(p, new WowBuffer(new byte[] {0}), (op, bytes) -> { });
        accept(B);
        assertFalse(offered(A));
        quest(A, 0, order(0, 0, 0, C), 0);
        quest(C, 0, order(0, 0, 0, A), 0);
        assertTrue(offered(A), "two that show the way to each other");
    }

    /** Only the level never counts on this server. */
    @Test
    void aQuestFarAboveTheLevelIsThere() {
        quest(A, 0, QuestPage.Terms.NONE, 0);
        mgr.quests.put(A, new QuestTemplate(A, "High", 70, 0));
        assertTrue(offered(A));
    }

    @Test
    void noMoreThanTwentyFiveDailyQuestsADay() {
        quest(A, 0, QuestPage.Terms.NONE, QuestExtras.DAILY | 1);
        for (int i = 0; i < 24; i++) {
            p.dailyQuestDone.add(i + 1);
        }
        assertTrue(offered(A));
        p.dailyQuestDone.add(25);
        assertFalse(offered(A));
    }

    /** TP-SL34-826: a quest without the repeatable mark that is daily opens again after the reset as well. */
    @Test
    void theResetOpensEveryDailyQuest() {
        quest(A, 0, QuestPage.Terms.NONE, QuestExtras.DAILY);
        finish(A);
        assertFalse(offered(A));
        content.resetDailies(p);
        assertTrue(offered(A));
    }

    @Test
    void theDayOfTheDailyQuestsStartsAtSix() {
        ZoneId zone = ZoneId.of("Europe/Amsterdam");
        ZonedDateTime early = ZonedDateTime.of(2026, 3, 29, 5, 59, 0, 0, zone);
        long ms = early.toInstant().toEpochMilli();
        assertEquals(early.toLocalDate().toEpochDay() - 1, QuestDay.of(ms, zone));
        assertEquals(early.plusMinutes(1).toInstant().toEpochMilli(), QuestDay.nextReset(ms, zone));
        assertEquals(early.toLocalDate().toEpochDay(), QuestDay.of(ms + 60_000, zone));
        assertEquals(early.plusDays(1).plusMinutes(1).toInstant().toEpochMilli(), QuestDay.nextReset(ms + 60_000, zone));
    }

    /** TP-SL34-827: handed in at once, with the quest items that are left over. */
    @Test
    void aQuestWithoutALogTakesWhatWasHandedOutOnTheWay() {
        ItemTemplate key = new ItemTemplate();
        key.entry = 500;
        key.bonding = 4;
        mgr.items.put(500, key);
        quest(A, 0, new QuestPage.Terms(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(new QuestPage.Stack(500, 1),
                new QuestPage.Stack(501, 1)), List.of()), 0);
        Item held = new Item(77, 500);
        held.slot = Player.INVENTORY_SLOT_ITEM_START;
        p.items.put(77, held);
        assertTrue(content.completeQuest(p, map, ask(A), () -> 0L, (op, bytes) -> sent.add(op)));
        assertTrue(sent.contains(Opcodes.SMSG_QUESTGIVER_QUEST_COMPLETE));
        assertTrue(p.items.isEmpty());
        assertFalse(content.completeQuest(p, map, ask(A), () -> 0L, (op, bytes) -> sent.add(op)), "it is done for good");
    }

    /** TP-SL34-822: an item of which the player may have one keeps the quest open. */
    @Test
    void aUniqueRewardThatIsAlreadyThereKeepsTheQuest() {
        ItemTemplate ring = new ItemTemplate();
        ring.entry = 502;
        ring.maxCount = 1;
        ring.stackable = 1;
        mgr.items.put(502, ring);
        quest(A, 0, QuestPage.Terms.NONE, 1);
        mgr.questBook.put(A, new QuestPage(new QuestPage.Rewards(List.of(new QuestPage.Stack(502, 1)), List.of(), 0, 0, 0, 0,
                0, 0), QuestPage.Words.NONE, QuestPage.Terms.NONE));
        for (boolean first : new boolean[] {true, false}) {
            accept(A);
            assertEquals(first, content.completeQuest(p, map, ask(A), () -> 900L, (op, bytes) -> sent.add(op)));
        }
        assertTrue(taken(A));
        assertEquals(1, p.items.size());
    }
}
