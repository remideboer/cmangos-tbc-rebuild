package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestPage;
import org.tbc.world.content.QuestPage.Emote;
import org.tbc.world.content.QuestPage.Rewards;
import org.tbc.world.content.QuestPage.Stack;
import org.tbc.world.content.QuestPage.Terms;
import org.tbc.world.content.QuestPage.Words;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.pvp.Honor;
import org.tbc.world.spell.SpellEngine;

/** Handing in a quest: the windows, everything it gives, and the quests that come back. */
class QuestDeskTest extends NpcScriptFixture {
    private static final int QUEST = 70_001;
    private static final int NEXT = 70_002;
    private static final int HERB = 71_001;
    private static final int GIFT = 71_010;
    private static final int LETTER = 71_050;
    private static final int LESSON = 99_201;
    private static final int LEARNED = 99_202;
    private static final int FRIENDLY = 35;

    private Creature giver;

    @BeforeEach
    void giver() {
        giver = npc(FRIENDLY, 2);
        giver.npcFlags = Content.UNIT_NPC_FLAG_QUESTGIVER;
        for (int item = GIFT; item < GIFT + 10; item++) {
            item(item, 1);
        }
        item(HERB, 20);
        item(LETTER, 1);
    }

    private ItemTemplate item(int entry, int stack) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.name = "Item " + entry;
        t.stackable = stack;
        t.displayId = entry + 1;
        world.objectMgr.items.put(entry, t);
        return t;
    }

    /** A quest of the giver that asks {@code herbs} and pays {@code money}. */
    private void quest(int id, int herbs, int money, Rewards rewards, Words words, Terms terms, int flags) {
        world.objectMgr.quests.put(id, new QuestTemplate(id, "Quest " + id, 1, 0, money, "Details", "Objectives", 0, 0,
                herbs == 0 ? 0 : HERB, herbs));
        world.objectMgr.questExtras.put(id, new QuestExtras(0, flags & 0xF, flags & ~0xF, 0, 0, 0f, 0f, 0, 0, 0, 0));
        world.objectMgr.questBook.put(id, new QuestPage(rewards, words, terms));
        world.objectMgr.questGivers.computeIfAbsent(giver.entry, k -> new ArrayList<>()).add(id);
        world.objectMgr.questInvolved.computeIfAbsent(giver.entry, k -> new ArrayList<>()).add(id);
    }

    private static Rewards gifts(List<Stack> items, List<Stack> choices) {
        return new Rewards(items, choices, 0, 0, 0, 0, 0, 0);
    }

    private static Rewards extra(int spell, int cast, int kills, int mail) {
        return new Rewards(List.of(), List.of(), spell, cast, kills, 0, mail, 0);
    }

    private static Terms method(int method, int nextInChain) {
        return new Terms(method, 0, 0, 0, 0, 0, 0, nextInChain, 0, 0, List.of(), List.of());
    }

    private Item carry(int entry, int count, int bag, int slot) {
        Item it = new Item(world.nextItemGuid(), entry);
        it.bag = bag;
        it.slot = slot;
        it.count = count;
        p.items.put((int) it.guid, it);
        return it;
    }

    private int held(int entry) {
        return p.items.values().stream().filter(it -> it.entry == entry).mapToInt(it -> it.count).sum();
    }

    private void click(int opcode, long guid, int quest, int... choice) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(guid);
        b.putU32(quest);
        for (int c : choice) {
            b.putU32(c);
        }
        client.clear();
        client.handle(world, opcode, b.array());
    }

    private void accept(int quest) {
        click(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, giver.guid, quest);
    }

    private void choose(int quest, int choice) {
        click(Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, giver.guid, quest, choice);
    }

    private boolean inLog(int quest) {
        return java.util.Arrays.stream(p.questLogId).anyMatch(id -> id == quest);
    }

    private int mark() {
        WowBuffer b = new WowBuffer(8);
        b.putU64(giver.guid);
        client.clear();
        client.handle(world, Opcodes.CMSG_QUESTGIVER_STATUS_QUERY, b.array());
        return client.payload(Opcodes.SMSG_QUESTGIVER_STATUS)[8];
    }

    /** The header that all windows share; returns the text. */
    private WowBuffer window(int opcode, int quest, String text) {
        assertTrue(client.saw(opcode), Opcodes.name(opcode));
        WowBuffer b = new WowBuffer(client.payload(opcode));
        b.getU64();
        assertEquals(quest, b.getU32());
        assertTrue(b.getCString().endsWith("Quest " + quest));
        assertEquals(text, b.getCString());
        return b;
    }

    private static List<Integer> numbers(WowBuffer b, int many) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < many; i++) {
            out.add(b.getU32());
        }
        return out;
    }

    /** TP-SL34-821: what is still missing, then the thanks and every reward. */
    @Test
    void theGiverAsksThenThanksAndGivesEverything() {
        List<Stack> choices = List.of(new Stack(GIFT, 1), new Stack(GIFT + 1, 1), new Stack(GIFT + 2, 1), new Stack(GIFT + 3, 2));
        List<Stack> items = List.of(new Stack(GIFT + 5, 1), new Stack(GIFT + 6, 1), new Stack(GIFT + 7, 1));
        quest(QUEST, 3, 50, gifts(items, choices), new Words("Well done.", "Where are my herbs?", "", List.of("", "", "", ""),
                List.of(), List.of(new Emote(0, 4), new Emote(500, 1)), new Emote(0, 6), new Emote(0, 5)), Terms.NONE, 0);
        accept(QUEST);

        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, giver.guid, QUEST);
        assertEquals(List.of(0, 6, 1, 0, 0, 1, HERB, 3, HERB + 1, 0, 4, 8, 16),
                numbers(window(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS, QUEST, "Where are my herbs?"), 13),
                "the first of the last four stands for a grey button");
        click(Opcodes.CMSG_QUESTGIVER_REQUEST_REWARD, giver.guid, QUEST);
        assertFalse(client.saw(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD));

        carry(HERB, 5, 0, Player.INVENTORY_SLOT_ITEM_START);
        world.content.itemAddedQuestCheck(p, map, HERB, 5, client.session()::send);
        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, giver.guid, QUEST);
        assertEquals(List.of(0, 5, 1, 0, 0, 1, HERB, 3, HERB + 1, 3, 4, 8, 16),
                numbers(window(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS, QUEST, "Where are my herbs?"), 13));
        click(Opcodes.CMSG_QUESTGIVER_REQUEST_REWARD, giver.guid, QUEST);
        assertEquals(List.of(1, 0, 2, 0, 4, 500, 1, 4, GIFT, 1, GIFT + 1, GIFT + 1, 1, GIFT + 2, GIFT + 2, 1, GIFT + 3,
                GIFT + 3, 2, GIFT + 4, 3, GIFT + 5, 1, GIFT + 6, GIFT + 6, 1, GIFT + 7, GIFT + 7, 1, GIFT + 8, 50, 0, 8, 0, 0, 0),
                numbers(window(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD, QUEST, "Well done."), 36));

        int money = p.money;
        choose(QUEST, 3);
        assertEquals(List.of(0, 0, 0, 2, 0, 1, 1, 1), List.of(held(GIFT), held(GIFT + 1), held(GIFT + 2), held(GIFT + 3),
                held(GIFT + 4), held(GIFT + 5), held(GIFT + 6), held(GIFT + 7)));
        assertEquals(2, held(HERB));
        assertEquals(money + 50, p.money);
        WowBuffer done = new WowBuffer(client.payload(Opcodes.SMSG_QUESTGIVER_QUEST_COMPLETE));
        numbers(done, 5);
        assertEquals(List.of(3, GIFT + 5, 1, GIFT + 6, 1, GIFT + 7, 1), numbers(done, 7));
    }

    /** TP-SL34-822: full bags keep the quest instead of losing the reward. */
    @Test
    void fullBagsKeepTheQuest() {
        quest(QUEST, 0, 0, gifts(List.of(new Stack(GIFT, 1), new Stack(GIFT + 1, 1)), List.of()), Words.NONE, Terms.NONE, 0);
        accept(QUEST);
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END - 1; slot++) {
            if (p.itemAt(0, slot) == null) {
                carry(GIFT + 9, 1, 0, slot);
            }
        }
        choose(QUEST, 0);
        assertTrue(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE), "one place for two items");
        assertTrue(client.saw(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD));
        assertTrue(inLog(QUEST));
        assertEquals(0, held(GIFT));

        p.items.values().removeIf(it -> it.entry == GIFT + 9);
        choose(QUEST, 0);
        assertFalse(inLog(QUEST));
        assertEquals(List.of(1, 1), List.of(held(GIFT), held(GIFT + 1)));
    }

    /** TP-SL34-823: the giver teaches, honor counts, and a letter comes. */
    @Test
    void theGiverTeachesAndHonorAndALetterCome() {
        world.spells.catalog.putTemplate(LESSON, SpellEngine.EFFECT_LEARN_SPELL, 0, 1, 0, 0, 0, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, LEARNED, 0, 0);
        world.objectMgr.dbScriptData.addMailLoot(120, new LootRow(LETTER, 100, 1, 1));
        quest(QUEST, 0, 0, extra(LEARNED, LESSON, 10, 120), Words.NONE, Terms.NONE, 0);
        p.level = 70;
        accept(QUEST);
        choose(QUEST, 0);
        assertTrue(p.spells.contains(LEARNED));
        assertTrue(client.saw(Opcodes.SMSG_LEARNED_SPELL));
        int honor = Honor.ofKills(70, 10);
        assertEquals(210, honor);
        assertEquals(honor, p.getInt(UpdateFields.PLAYER_FIELD_HONOR_CURRENCY));
        WowBuffer done = new WowBuffer(client.payload(Opcodes.SMSG_QUESTGIVER_QUEST_COMPLETE));
        assertEquals(honor * 10, numbers(done, 5).get(4), "the client divides it by ten");
        assertTrue(client.saw(Opcodes.SMSG_RECEIVED_MAIL));
    }

    /** TP-SL34-823: a character that did the quest too early learns the spell at login. */
    @Test
    void whoDidTheQuestBeforeStillLearnsTheSpell() {
        world.spells.rules.learnsWith.put(LESSON, LEARNED);
        quest(QUEST, 0, 0, extra(LEARNED, LESSON, 0, 0), Words.NONE, Terms.NONE, 0);
        p.rewardedQuests.add(QUEST);
        org.tbc.world.dbscript.QuestGifts.missed(world, p);
        assertTrue(p.spells.contains(LEARNED));
    }

    private GameObject object(int entry) {
        GameObject go = new GameObject();
        go.guid = 7_000 + entry;
        go.entry = entry;
        go.type = GameObject.TYPE_QUESTGIVER;
        go.relocate(p.x + 1, p.y, p.z, 0);
        map.add(go);
        return go;
    }

    private void use(GameObject go) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(go.guid);
        client.clear();
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
    }

    /** TP-SL34-824: a quest ends at an object, and an object with more quests shows a list. */
    @Test
    void aQuestEndsAtAnObject() {
        quest(QUEST, 0, 0, Rewards.NONE, Words.NONE, Terms.NONE, 0);
        quest(NEXT, 0, 0, Rewards.NONE, Words.NONE, Terms.NONE, 0);
        GameObject crate = object(500);
        world.objectMgr.goQuestInvolved.put(500, List.of(QUEST));
        accept(QUEST);
        use(crate);
        window(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD, QUEST, "");

        world.objectMgr.goQuestGivers.put(500, List.of(NEXT));
        use(crate);
        WowBuffer list = new WowBuffer(client.payload(Opcodes.SMSG_QUESTGIVER_QUEST_LIST));
        assertEquals(crate.guid, list.getU64());
        assertEquals("", list.getCString());
        assertEquals(List.of(0, 0), numbers(list, 2));
        assertEquals(2, list.getU8());
        assertEquals(List.of(QUEST, Content.DIALOG_STATUS_REWARD_REP, 1), numbers(list, 3));
        list.getCString();
        assertEquals(List.of(NEXT, Content.DIALOG_STATUS_AVAILABLE, 1), numbers(list, 3));

        click(Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, crate.guid, QUEST, 0);
        assertFalse(inLog(QUEST));
        assertTrue(p.rewardedQuests.contains(QUEST));
        use(crate);
        window(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, NEXT, "Details");
    }

    /** TP-SL34-825: an item starts a quest and goes, unless the quest asks for it. */
    @Test
    void anItemStartsAQuest() {
        quest(QUEST, 0, 0, Rewards.NONE, Words.NONE, Terms.NONE, 0);
        quest(NEXT, 1, 0, Rewards.NONE, Words.NONE, Terms.NONE, 0);
        item(LETTER, 1).startQuest = QUEST;
        Item letter = carry(LETTER, 1, 0, Player.INVENTORY_SLOT_ITEM_END - 1);
        long guid = UpdateBuilder.itemGuid(letter);
        click(Opcodes.CMSG_QUESTGIVER_QUERY_QUEST, guid, QUEST);
        window(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, QUEST, "Details");
        click(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, guid, QUEST);
        assertTrue(inLog(QUEST));
        assertEquals(0, held(LETTER));
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));

        world.objectMgr.items.get(HERB).startQuest = NEXT;
        Item herb = carry(HERB, 1, 0, Player.INVENTORY_SLOT_ITEM_END - 1);
        click(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, UpdateBuilder.itemGuid(herb), NEXT);
        assertTrue(inLog(NEXT));
        assertEquals(1, held(HERB));
    }

    /** TP-SL34-826: a repeatable quest comes back at once, a daily one the next day, any other never. */
    @Test
    void repeatableQuestsComeBack() {
        quest(QUEST, 2, 0, Rewards.NONE, Words.NONE, Terms.NONE, 1);
        carry(HERB, 5, 0, Player.INVENTORY_SLOT_ITEM_START + 9);
        for (int left : new int[] {3, 1}) {
            accept(QUEST);
            assertEquals(Content.DIALOG_STATUS_REWARD_REP, mark());
            choose(QUEST, 0);
            assertEquals(left, held(HERB));
        }
        accept(QUEST);
        choose(QUEST, 0);
        assertTrue(inLog(QUEST), "one herb is not enough");

        world.objectMgr.questGivers.remove(giver.entry);
        world.objectMgr.questInvolved.remove(giver.entry);
        quest(NEXT, 0, 0, Rewards.NONE, Words.NONE, Terms.NONE, QuestExtras.DAILY | 1);
        assertEquals(Content.DIALOG_STATUS_AVAILABLE_REP, mark());
        accept(NEXT);
        choose(NEXT, 0);
        accept(NEXT);
        assertFalse(inLog(NEXT));
        assertEquals(Content.DIALOG_STATUS_NONE, mark());
        world.content.resetDailies(p);
        accept(NEXT);
        assertTrue(inLog(NEXT));
    }

    /** TP-SL34-826: what lies in an extra bag is handed over too; what lies in the bank is not. */
    @Test
    void itemsInABagCountAndItemsInTheBankDoNot() {
        quest(QUEST, 2, 0, Rewards.NONE, Words.NONE, Terms.NONE, 1);
        carry(HERB, 9, 0, Player.BANK_SLOT_ITEM_START);
        accept(QUEST);
        choose(QUEST, 0);
        assertTrue(inLog(QUEST));
        assertTrue(client.saw(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS));
        carry(GIFT, 1, 0, Player.INVENTORY_SLOT_BAG_START).containerSlots = 6;
        Item inBag = carry(HERB, 2, Player.INVENTORY_SLOT_BAG_START, 3);
        choose(QUEST, 0);
        assertFalse(inLog(QUEST));
        assertFalse(p.items.containsValue(inBag));
        assertEquals(9, held(HERB));
    }

    /** TP-SL34-827: some quests are handed in without ever being in the log. */
    @Test
    void someQuestsNeedNoPlaceInTheLog() {
        quest(QUEST, 2, 0, gifts(List.of(new Stack(GIFT, 1)), List.of()), new Words("Thanks.", "Any herbs?", "",
                List.of("", "", "", ""), List.of(), List.of(), new Emote(0, 0), new Emote(0, 0)), method(0, 0), 1);
        assertEquals(Content.DIALOG_STATUS_REWARD_REP, mark());
        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, giver.guid, QUEST);
        assertEquals(0, numbers(window(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS, QUEST, "Any herbs?"), 10).get(9));
        choose(QUEST, 0);
        assertEquals(0, held(GIFT));

        carry(HERB, 4, 0, Player.INVENTORY_SLOT_ITEM_START + 9);
        for (int times = 1; times <= 2; times++) {
            click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, giver.guid, QUEST);
            assertEquals(3, numbers(window(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS, QUEST, "Any herbs?"), 10).get(9));
            click(Opcodes.CMSG_QUESTGIVER_REQUEST_REWARD, giver.guid, QUEST);
            window(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD, QUEST, "Thanks.");
            choose(QUEST, 0);
            assertEquals(times, held(GIFT));
            assertFalse(inLog(QUEST));
        }
        assertEquals(0, held(HERB));
    }

    /** TP-SL34-827: a quest that costs money waits until the money is there. */
    @Test
    void aQuestThatCostsMoneyWaitsForIt() {
        quest(QUEST, 0, -300, gifts(List.of(new Stack(GIFT, 1)), List.of()), Words.NONE, Terms.NONE, 0);
        p.setMoney(299);
        accept(QUEST);
        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, giver.guid, QUEST);
        assertEquals(300, numbers(window(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS, QUEST, ""), 5).get(4));
        choose(QUEST, 0);
        assertEquals(List.of(0, 299), List.of(held(GIFT), p.money));
        p.setMoney(301);
        choose(QUEST, 0);
        assertEquals(List.of(1, 1), List.of(held(GIFT), p.money));
    }

    /** TP-SL34-829: the giver goes on with the next quest of the chain. */
    @Test
    void theNextQuestOpensByItself() {
        quest(QUEST, 0, 0, Rewards.NONE, Words.NONE, method(2, NEXT), 0);
        quest(NEXT, 0, 0, Rewards.NONE, Words.NONE, Terms.NONE, 0);
        accept(QUEST);
        assertFalse(client.saw(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS));
        choose(QUEST, 0);
        window(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, NEXT, "Details");
    }

    /** TP-SL34-830: the log of the client gets every reward and the text of each objective. */
    @Test
    void theLogShowsRewardsAndObjectives() {
        quest(QUEST, 1, 0, new Rewards(List.of(new Stack(GIFT, 1), new Stack(GIFT + 1, 2)), List.of(new Stack(GIFT + 2, 1),
                new Stack(GIFT + 3, 1), new Stack(GIFT + 4, 3)), LEARNED, LESSON, 0, 0, 0, 0), new Words("", "", "Back to me",
                List.of("Herbs burned", "", "", ""), List.of(), List.of(), new Emote(0, 0), new Emote(0, 0)),
                new Terms(2, 0, 0, 0, 0, 0, 0, NEXT, 0, 3, List.of(), List.of()), 8);
        WowBuffer ask = new WowBuffer(4);
        ask.putU32(QUEST);
        client.clear();
        client.handle(world, Opcodes.CMSG_QUEST_QUERY, ask.array());
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_QUEST_QUERY_RESPONSE));
        List<Integer> head = numbers(b, 19);
        assertEquals(List.of(3, NEXT, LEARNED, LESSON), List.of(head.get(5), head.get(10), head.get(13), head.get(14)));
        assertEquals(List.of(GIFT, 1, GIFT + 1, 2, 0, 0, 0, 0), numbers(b, 8));
        assertEquals(List.of(GIFT + 2, 1, GIFT + 3, 1, GIFT + 4, 3, 0, 0, 0, 0, 0, 0), numbers(b, 12));
        numbers(b, 4);
        b.getCString();
        assertEquals("Objectives", b.getCString());
        assertEquals("Details", b.getCString());
        assertEquals("Back to me", b.getCString());
        assertEquals(List.of(0, 0, HERB, 1), numbers(b, 4));
        numbers(b, 12);
        assertEquals("Herbs burned", b.getCString());
    }
}
