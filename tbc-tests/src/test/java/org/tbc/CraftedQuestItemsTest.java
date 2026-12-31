package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.content.QuestPage;
import org.tbc.world.content.QuestPage.Emote;
import org.tbc.world.content.QuestPage.Rewards;
import org.tbc.world.content.QuestPage.Terms;
import org.tbc.world.content.QuestPage.Words;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.profession.CoinFromOre;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.world.Account;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1346 to 1348, D-116: what the player cooked, or got in another way than by looting, counts for a quest. */
class CraftedQuestItemsTest extends NpcScriptFixture {
    private static final int QUEST = 70_201;
    private static final int SECOND = 70_202;
    private static final int FRIENDLY = 35;
    private static final int CHUNK_OF_BOAR_MEAT = 769;
    private static final int ROASTED_BOAR_MEAT = 2681;
    /** In SMSG_ITEM_PUSH_RESULT: how many came, and how many the player has now. */
    private static final int PUSH_COUNT = 37;
    private static final int PUSH_TOTAL = 41;

    private Creature giver;

    @BeforeEach
    void aQuestForFourRoastedBoarMeat() {
        world.addSession(client.session());
        giver = npc(FRIENDLY, 2);
        giver.npcFlags = Content.UNIT_NPC_FLAG_QUESTGIVER | Content.UNIT_NPC_FLAG_VENDOR;
        quest(QUEST);
        click(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, QUEST);
        run(100);
    }

    private void quest(int id) {
        world.objectMgr.quests.put(id, new QuestTemplate(id, "Quest " + id, 1, 0, 50, "Details", "Objectives", 0, 0,
                ROASTED_BOAR_MEAT, 4));
        world.objectMgr.questBook.put(id, new QuestPage(new Rewards(List.of(), List.of(), 0, 0, 0, 0, 0, 0),
                new Words("Well done.", "How goes the hunt?", "", List.of("", "", "", ""), List.of(), List.of(),
                        new Emote(0, 6), new Emote(0, 5)), Terms.NONE));
        world.objectMgr.questGivers.computeIfAbsent(giver.entry, k -> new ArrayList<>()).add(id);
        world.objectMgr.questInvolved.computeIfAbsent(giver.entry, k -> new ArrayList<>()).add(id);
    }

    private void click(int opcode, int quest, int... choice) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(giver.guid);
        b.putU32(quest);
        for (int c : choice) {
            b.putU32(c);
        }
        client.clear();
        client.handle(world, opcode, b.array());
    }

    private Item have(int entry, int count) {
        Item it = new Item(world.nextItemGuid(), entry);
        it.slot = p.firstFreeBagSlot();
        it.count = count;
        p.items.put(Guid.low(it.guid), it);
        return it;
    }

    private void fire() {
        GameObject fire = new GameObject();
        fire.guid = Guid.HIGH_GAMEOBJECT | 990_001L;
        fire.type = GameObjectUse.TYPE_SPELL_FOCUS;
        fire.spellFocusId = CoinFromOre.SPELL_FOCUS_COOKING;
        fire.spellFocusDist = 10;
        fire.relocate(p.x, p.y, p.z, 0f);
        map.add(fire);
    }

    /** One more of them, and what the popup then says: "Roasted Boar Meat: 2/4". */
    private void cook(int expectedTotal) {
        client.clear();
        client.castSpell(world, CreateSecondaries.SPELL_ROASTED_BOAR_MEAT, 1, 0);
        run(200);
        byte[] push = client.payload(Opcodes.SMSG_ITEM_PUSH_RESULT);
        assertEquals(1, WowClientDouble.u32le(push, PUSH_COUNT));
        assertEquals(expectedTotal, WowClientDouble.u32le(push, PUSH_TOTAL));
    }

    private int state(int slot) {
        return p.questLogState[slot];
    }

    private int mark() {
        WowBuffer b = new WowBuffer(8);
        b.putU64(giver.guid);
        client.clear();
        client.handle(world, Opcodes.CMSG_QUESTGIVER_STATUS_QUERY, b.array());
        return client.payload(Opcodes.SMSG_QUESTGIVER_STATUS)[8];
    }

    private void handIn(int quest) {
        assertEquals(Content.DIALOG_STATUS_REWARD, mark(), "a yellow question mark");
        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, quest);
        click(Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, quest, 0);
        assertTrue(p.rewardedQuests.contains(quest));
    }

    private void fourCookedMealsFinishTheQuest() {
        fire();
        have(CHUNK_OF_BOAR_MEAT, 5);
        for (int total = 1; total <= 3; total++) {
            cook(total);
            assertEquals(0, state(0));
        }
        cook(4);
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_COMPLETE));
        assertEquals(Content.QUEST_STATE_COMPLETE, state(0));
        cook(5);
        assertFalse(client.saw(Opcodes.SMSG_QUESTUPDATE_COMPLETE), "said once");
        handIn(QUEST);
        assertEquals(1, p.items.values().stream().filter(it -> it.entry == ROASTED_BOAR_MEAT)
                .mapToInt(it -> it.count).sum());
    }

    /** TP-SL34-1346 */
    @Test
    void aloneTheMealsCount() {
        fourCookedMealsFinishTheQuest();
    }

    /** TP-SL34-1346: as Rémi had it. */
    @Test
    void withACompanionTheMealsCount() {
        world.characters.create(ACC.id(), "Ann", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, p, "Ann", 0);
        fourCookedMealsFinishTheQuest();
    }

    /** TP-SL34-1347 */
    @Test
    void aMealFromTheMailCounts() {
        Item sent = new Item(world.nextItemGuid(), ROASTED_BOAR_MEAT);
        sent.count = 4;
        Mail mail = new Mail();
        mail.id = world.characters.nextMailId();
        mail.sender = 99;
        mail.receiver = Guid.low(p.guid);
        mail.subject = "Dinner";
        mail.deliverTime = world.nowMs() / 1000;
        mail.expireTime = mail.deliverTime + 1000;
        mail.items.add(sent);
        world.characters.storeMail(mail);
        WowBuffer take = new WowBuffer(16);
        take.putU64(1);
        take.putU32(mail.id);
        take.putU32(Guid.low(sent.guid));
        client.handle(world, Opcodes.CMSG_MAIL_TAKE_ITEM, take.array());
        run(100);
        handIn(QUEST);
    }

    /** TP-SL34-1347 */
    @Test
    void aMealBoughtBackCounts() {
        Item meal = have(ROASTED_BOAR_MEAT, 4);
        p.items.remove(Guid.low(meal.guid));
        p.buyback.put(74, meal);
        run(100);
        assertEquals(0, state(0));
        WowBuffer back = new WowBuffer(12);
        back.putU64(giver.guid);
        back.putU32(74);
        client.handle(world, Opcodes.CMSG_BUYBACK_ITEM, back.array());
        run(100);
        handIn(QUEST);
    }

    /** TP-SL34-1347 */
    @Test
    void aMealFromAnotherPlayerCounts() {
        WowClientDouble other = enter(new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"), "Cook", 1);
        world.addSession(other.session());
        Player cook = other.session().player();
        Item meal = new Item(world.nextItemGuid(), ROASTED_BOAR_MEAT);
        meal.slot = cook.firstFreeBagSlot();
        meal.count = 4;
        cook.items.put(Guid.low(meal.guid), meal);
        cook.x = p.x;
        cook.y = p.y;
        cook.z = p.z;
        WowBuffer whom = new WowBuffer(8);
        whom.putU64(p.guid);
        other.handle(world, Opcodes.CMSG_INITIATE_TRADE, whom.array());
        client.handle(world, Opcodes.CMSG_BEGIN_TRADE, new byte[0]);
        other.handle(world, Opcodes.CMSG_SET_TRADE_ITEM, new byte[] {0, (byte) 255, (byte) meal.slot});
        other.handle(world, Opcodes.CMSG_ACCEPT_TRADE, new byte[4]);
        client.handle(world, Opcodes.CMSG_ACCEPT_TRADE, new byte[4]);
        assertTrue(p.items.containsKey(Guid.low(meal.guid)), "traded");
        run(100);
        handIn(QUEST);
    }

    /** TP-SL34-1347 */
    @Test
    void mealsFromBeforeTheQuestCount() {
        quest(SECOND);
        have(ROASTED_BOAR_MEAT, 4);
        click(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, SECOND);
        run(100);
        handIn(SECOND);
    }

    /** TP-SL34-1348: the quest that got stuck before, and another for the same item that already knew. */
    @Test
    void aStuckQuestIsDoneAtTheNextStep() {
        quest(SECOND);
        click(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, SECOND);
        have(ROASTED_BOAR_MEAT, 3);
        p.questLogItemCount[1][0] = 3;
        run(100);
        assertEquals(3, p.questLogItemCount[0][0]);
        assertEquals(3, p.questLogItemCount[1][0], "not counted twice");
        have(ROASTED_BOAR_MEAT, 1);
        run(100);
        assertEquals(Content.QUEST_STATE_COMPLETE, state(0));
        assertEquals(Content.QUEST_STATE_COMPLETE, state(1));
        handIn(QUEST);
    }

    /** TP-SL34-1348: what lies in the bank cannot be handed in, and a failed quest stays failed. */
    @Test
    void theBankAndAFailedQuestStayOut() {
        Item meal = have(ROASTED_BOAR_MEAT, 4);
        meal.slot = Player.BANK_SLOT_ITEM_START;
        run(100);
        assertEquals(0, p.questLogItemCount[0][0]);
        meal.slot = p.firstFreeBagSlot();
        p.questLogState[0] = Content.QUEST_STATE_FAIL;
        run(100);
        assertEquals(Content.QUEST_STATE_FAIL, state(0));
    }
}
