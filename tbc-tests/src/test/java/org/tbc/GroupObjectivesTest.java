package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionPartyAddon;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.QuestPage;
import org.tbc.world.content.QuestPage.Emote;
import org.tbc.world.content.QuestPage.Rewards;
import org.tbc.world.content.QuestPage.Terms;
import org.tbc.world.content.QuestPage.Words;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL34-1338 to 1343, D-114: the items for a quest count for the player and the companions together, and the client can hand
 * them in. It counts only the bags of the player, so the giver may not show it the window with the button Continue.
 */
class GroupObjectivesTest extends NpcScriptFixture {
    private static final int QUEST = 70_101;
    private static final int OTHER = 70_102;
    private static final int FRIENDLY = 35;
    private static final int PACK_SLOT = Player.INVENTORY_SLOT_ITEM_START;

    private final ItemTemplate herb = new ItemTemplate();
    private Creature giver;
    private Player ann;
    private Player bob;

    @BeforeEach
    void aGroupOfThreeWithAQuestForEightHerbs() {
        world.addSession(client.session());
        herb.entry = 71_101;
        herb.name = "Herb";
        herb.stackable = 20;
        herb.displayId = 1;
        world.objectMgr.items.put(herb.entry, herb);
        giver = npc(FRIENDLY, 2);
        giver.npcFlags = Content.UNIT_NPC_FLAG_QUESTGIVER;
        quest(QUEST);
        ann = companion("Ann", 0);
        bob = companion("Bob", 1);
        click(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, QUEST);
    }

    private void quest(int id) {
        world.objectMgr.quests.put(id, new QuestTemplate(id, "Quest " + id, 1, 0, 50, "Details", "Objectives", 0, 0,
                herb.entry, 8));
        world.objectMgr.questBook.put(id, new QuestPage(new Rewards(List.of(), List.of(), 0, 0, 0, 0, 0, 0),
                new Words("Well done.", "Where are my herbs?", "", List.of("", "", "", ""), List.of(), List.of(),
                        new Emote(0, 6), new Emote(0, 5)), Terms.NONE));
        world.objectMgr.questGivers.computeIfAbsent(giver.entry, k -> new ArrayList<>()).add(id);
        world.objectMgr.questInvolved.computeIfAbsent(giver.entry, k -> new ArrayList<>()).add(id);
    }

    private Player companion(String name, int slot) {
        world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, p, name, slot);
        return p.companions[slot].snapshot();
    }

    private Item carry(Player who, int count) {
        Item it = new Item(world.nextItemGuid(), herb.entry);
        it.slot = PACK_SLOT + 10;
        it.count = count;
        who.items.put((int) it.guid, it);
        return it;
    }

    /** The example of Rémi: the player 5, one companion 2 and the other 1. */
    private void share(int player, int first, int second) {
        carry(p, player);
        carry(ann, first);
        carry(bob, second);
        client.clear();
        run(600);
    }

    private int held(Player who) {
        return who.items.values().stream().filter(it -> it.entry == herb.entry).mapToInt(it -> it.count).sum();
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

    private void handIn(int quest) {
        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, quest);
        click(Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, quest, 0);
    }

    private int state(Player who, int quest) {
        for (int slot = 0; slot < who.questLogId.length; slot++) {
            if (who.questLogId[slot] == quest) {
                return who.questLogState[slot];
            }
        }
        return -1;
    }

    private int mark() {
        WowBuffer b = new WowBuffer(8);
        b.putU64(giver.guid);
        client.clear();
        client.handle(world, Opcodes.CMSG_QUESTGIVER_STATUS_QUERY, b.array());
        return client.payload(Opcodes.SMSG_QUESTGIVER_STATUS)[8];
    }

    private void assertRefused(int quest) {
        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, quest);
        assertTrue(client.saw(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS));
        assertFalse(client.saw(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD));
        click(Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, quest, 0);
        assertFalse(p.rewardedQuests.contains(quest));
    }

    /** TP-SL34-1338 */
    @Test
    void theGroupHasEightTogetherAndHandsThemIn() {
        share(5, 2, 1);
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_COMPLETE));
        assertEquals(List.of(1, 1, 1), List.of(state(p, QUEST), state(ann, QUEST), state(bob, QUEST)));
        assertEquals(Content.DIALOG_STATUS_REWARD, mark());

        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, QUEST);
        assertFalse(client.saw(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS), "its button Continue stays grey in the client");
        assertTrue(client.saw(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD));
        click(Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, QUEST, 0);
        assertEquals(List.of(0, 0, 0), List.of(held(p), held(ann), held(bob)));
        for (Player who : List.of(p, ann, bob)) {
            assertTrue(who.rewardedQuests.contains(QUEST), who.name);
        }
    }

    /** TP-SL34-1339: no more than the quest asks, the player first. */
    @Test
    void whatIsLeftOverStaysWithTheCompanions() {
        share(5, 2, 4);
        handIn(QUEST);
        assertEquals(List.of(0, 0, 3), List.of(held(p), held(ann), held(bob)));
    }

    /** TP-SL34-1339: then nothing is different from the original game. */
    @Test
    void aPlayerWithEverythingGetsTheUsualWindow() {
        share(8, 2, 0);
        click(Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, QUEST);
        assertTrue(client.saw(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS));
        click(Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, QUEST, 0);
        assertEquals(List.of(0, 2), List.of(held(p), held(ann)));
    }

    /** TP-SL34-1340: just before the click, and after the log has caught up. */
    @Test
    void aCompanionThatGoesHomeTakesItsPartAlong() {
        share(5, 2, 1);
        world.companions.dismiss(world, p, 1);
        assertRefused(QUEST);
        run(600);
        assertEquals(0, state(p, QUEST));
        assertEquals(Content.DIALOG_STATUS_INCOMPLETE, mark());
        world.companions.dismiss(world, p, 0);
        run(600);
        assertEquals(5, p.questLogItemCount[0][0], "alone, only the own bags count");
        assertRefused(QUEST);
        assertEquals(5, held(p));
    }

    /** TP-SL34-1341: into the bank, out of it again, and sold. */
    @Test
    void whatLeavesTheBagsNoLongerCounts() {
        share(5, 2, 1);
        Item own = p.items.values().stream().filter(it -> it.entry == herb.entry).findFirst().orElseThrow();
        int bag = own.slot;
        own.slot = Player.BANK_SLOT_ITEM_START;
        client.clear();
        run(600);
        assertEquals(0, state(p, QUEST));
        assertEquals(0, state(ann, QUEST));
        assertTrue(client.saw(Opcodes.SMSG_QUESTGIVER_STATUS_MULTIPLE), "the mark above the giver changes");
        assertRefused(QUEST);
        own.slot = bag;
        run(600);
        assertEquals(1, state(p, QUEST));
        bob.items.values().removeIf(it -> it.entry == herb.entry);
        run(600);
        assertEquals(0, state(p, QUEST));
    }

    /** TP-SL34-1341: both are done, and the first takes the herbs of the second. */
    @Test
    void twoQuestsForTheSameItem() {
        quest(OTHER);
        click(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, OTHER);
        share(5, 2, 3);
        assertEquals(List.of(1, 1), List.of(state(p, QUEST), state(p, OTHER)));
        handIn(QUEST);
        assertEquals(2, held(p) + held(ann) + held(bob));
        run(600);
        assertEquals(0, state(p, OTHER));
        assertRefused(OTHER);
    }

    /** TP-SL34-1342: a crash after this does not bring its herbs back. */
    @Test
    void aCompanionWithoutTheQuestPaysAndIsSaved() {
        ann.rewardedQuests.add(QUEST);
        Arrays.fill(ann.questLogId, 0);
        share(5, 3, 0);
        world.characters.save(ann);
        ann.dirty = false;
        handIn(QUEST);
        assertTrue(p.rewardedQuests.contains(QUEST));
        assertEquals(0, held(ann));
        assertFalse(ann.dirty, "saved");
    }

    /** TP-SL34-1343: the totals for the quest log, once for every change. */
    @Test
    void theAddOnHearsTheTotals() {
        CompanionPartyAddon.handleInbound(client.session(), world, "CompanionBar\tenable");
        share(5, 2, 0);
        assertEquals(List.of("GroupQuest;" + QUEST + ";0;7;Herb"), told());
        client.clear();
        run(1_500);
        assertEquals(List.of(), told());
        carry(bob, 1);
        run(600);
        assertEquals(List.of("GroupQuest;" + QUEST + ";1;8;Herb"), told());
        client.clear();
        world.companions.dismiss(world, p, 0);
        world.companions.dismiss(world, p, 1);
        run(600);
        assertEquals(List.of("GroupQuest;" + QUEST + ";"), told());
    }

    private List<String> told() {
        return packets(Opcodes.SMSG_MESSAGECHAT).stream().map(b -> new String(b, StandardCharsets.UTF_8))
                .filter(text -> text.contains("GroupQuest;"))
                .map(text -> text.substring(text.indexOf("GroupQuest;"), text.indexOf('\0', text.indexOf("GroupQuest;"))))
                .toList();
    }
}
