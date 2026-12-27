package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/lua-scripts.md: quests that lie next to the scripts (TP-SL34-1070 to 1075). */
class QuestLuaScriptTest extends LuaScriptFixture {
    private static final int QUEST = 95_200;
    private static final int PREY = 60_051;
    private static final int QUEST_GIVER_FLAG = 2;
    private static final int AVAILABLE = 6;
    private static final int COMPLETE = 1;
    private static final int FAILED = 2;
    private static final String GIVER = """
            id: 95200
            title: Wolves
            details: Wolves everywhere.
            objectives: Help the actor.
            offerText: Well done.
            rewMoney: 250
            giverNpc: 60050
            turnInNpc: 60050
            """;
    private static final String TELL = """
            creature(60050, {
              on_quest_accept = function(self, player, quest) self:say("taken " .. quest .. player:quest_status(quest)) end,
              on_quest_reward = function(self, player, quest) self:say("paid " .. quest .. player:quest_status(quest)) end,
              on_emote = function(self, player, emote) %s end,
            })""";

    @BeforeEach
    void npcs() {
        for (int entry : List.of(ENTRY, PREY)) {
            world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor", 1, 35, HEALTH, 1, 0, "", "", 0));
        }
    }

    /** TP-SL34-1070 */
    @Test
    void playerShouldTakeDoAndHandInAQuestFromAFile() {
        quest(GIVER + "reqCreature: [{id: 60051, count: 2}]\n");
        script(TELL.formatted("self:credit(player, 60051)"));
        Creature c = place(ENTRY, 3);
        assertEquals(AVAILABLE, mark(c), "a yellow exclamation mark");
        assertEquals(QUEST_GIVER_FLAG, c.getInt(UpdateFields.UNIT_NPC_FLAGS));

        client.acceptQuest(world, c.guid, QUEST);
        assertEquals(List.of("taken 95200active"), chat(c));
        wave(c);
        assertEquals(0, state());
        wave(c);
        assertEquals(COMPLETE, state());
        assertEquals(2, packets(Opcodes.SMSG_QUESTUPDATE_ADD_KILL).size());

        assertTrue(contains(askReward(c), "Well done."));
        int money = p.money;
        handIn(c);
        assertEquals(money + 250, p.money);
        assertEquals("paid 95200done", chat(c).get(1));
    }

    /** TP-SL34-1071 */
    @Test
    void scriptShouldDecideAScriptedQuest() {
        quest(GIVER + "scripted: true\n");
        script(TELL.formatted("if emote == TEXT_EMOTE.WAVE then self:complete_quest(player, 95200) end"));
        Creature c = place(ENTRY, 3);
        wave(c);
        assertFalse(client.saw(Opcodes.SMSG_QUESTUPDATE_COMPLETE), "without the quest nothing happens");
        client.acceptQuest(world, c.guid, QUEST);
        assertEquals(0, state());
        int money = p.money;
        handIn(c);
        assertEquals(money, p.money, "not done yet");
        wave(c);
        assertEquals(COMPLETE, state());
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_COMPLETE));

        abandon();
        reload(TELL.formatted("self:fail_quest(player, 95200)"));
        client.acceptQuest(world, c.guid, QUEST);
        wave(c);
        assertEquals(FAILED, state());
    }

    /** TP-SL34-1072 */
    @Test
    void ordinaryQuestShouldNotBeForAScriptToDecide() {
        quest(GIVER + "reqCreature: [{id: 60051, count: 2}]\n");
        script(TELL.formatted("self:complete_quest(player, 95200)"));
        Creature c = place(ENTRY, 3);
        client.acceptQuest(world, c.guid, QUEST);
        assertTrue(logged(() -> wave(c)).contains("scripted: true"));
        assertEquals(0, state());
    }

    /** TP-SL34-1073 */
    @Test
    void reloadShouldShowNewQuestsAndTakeOldOnesAway() throws IOException {
        script("");
        Creature c = place(ENTRY, 3);
        assertEquals(0, mark(c));
        quest(GIVER);
        client.clear();
        client.say(world, ".reload scripts");
        assertTrue(client.saw(Opcodes.SMSG_QUESTGIVER_STATUS_MULTIPLE), "the mark appears at once");
        assertEquals(AVAILABLE, mark(c));
        client.acceptQuest(world, c.guid, QUEST);

        Files.delete(dir.resolve("quest.yaml"));
        assertTrue(command(".reload scripts").contains("Own quests: 0"));
        assertEquals(0, mark(c));
        assertEquals(0, c.getInt(UpdateFields.UNIT_NPC_FLAGS));
        run(1_000);
        abandon();
        assertEquals(-1, slot(), "what is left in the log can be abandoned");
    }

    /** TP-SL34-1074 */
    @Test
    void mistakeInAQuestShouldChangeNothing() {
        quest(GIVER);
        script("");
        Creature c = place(ENTRY, 3);
        for (String[] wrong : new String[][] {
                {GIVER + "titel: x\n", "quest.yaml: a quest has no titel"},
                {GIVER + "reqCreature: [{id: 1\n", "quest.yaml:1"},
                {GIVER.replace("95200", "783"), "id must be"},
                {GIVER.replace("giverNpc: 60050", "giverNpc: 60999"), "60999 is none"},
                {GIVER + "rewItem: {id: 99999999, count: 1}\n", "rewItem"}}) {
            quest(wrong[0]);
            String answer = command(".reload scripts");
            assertTrue(answer.contains("nothing changed") && answer.contains(wrong[1]), answer);
            assertEquals(AVAILABLE, mark(c));
        }
    }

    /** TP-SL34-1075: content/scripts/shav_cutiss.yaml and .lua. */
    @Test
    void theBarberShouldAskHisRiddle() throws IOException {
        world.objectMgr.creatures.put(190_012, new CreatureTemplate(190_012, "Shav Cutiss", 1, 35, HEALTH, 1, 1, "", "", 0));
        Path scripts = Path.of("../content/scripts");
        quest(Files.readString(scripts.resolve("shav_cutiss.yaml")));
        script(Files.readString(scripts.resolve("shav_cutiss.lua")));
        Creature c = place(190_012, 3);
        assertTrue(contains(talk(c), "The Barber's Riddle"), "the quest is in the window of the script");

        client.clear();
        client.acceptQuest(world, c.guid, 95_100);
        assertTrue(contains(client.payload(Opcodes.SMSG_GOSSIP_MESSAGE), "A comb."));
        assertEquals("A comb! You have a head on those shoulders, Hero.", answerRiddle(c));
        assertEquals(COMPLETE, p.questLogState[slot(95_100)]);
        assertFalse(contains(talk(c), "About your riddle"));
    }

    private String answerRiddle(Creature c) {
        WowBuffer page = new WowBuffer(client.payload(Opcodes.SMSG_GOSSIP_MESSAGE));
        page.getU64();
        int menu = page.getU32();
        WowBuffer pick = new WowBuffer(16);
        pick.putU64(c.guid);
        pick.putU32(menu);
        pick.putU32(1);
        client.handle(world, Opcodes.CMSG_GOSSIP_SELECT_OPTION, pick.array());
        return chat(c).get(0);
    }

    private byte[] talk(Creature c) {
        return ask(c, Opcodes.CMSG_GOSSIP_HELLO, 0, Opcodes.SMSG_GOSSIP_MESSAGE);
    }

    private int mark(Creature c) {
        WowBuffer b = new WowBuffer(ask(c, Opcodes.CMSG_QUESTGIVER_STATUS_QUERY, 0, Opcodes.SMSG_QUESTGIVER_STATUS));
        b.getU64();
        return b.getU8();
    }

    private byte[] askReward(Creature c) {
        return ask(c, Opcodes.CMSG_QUESTGIVER_REQUEST_REWARD, QUEST, Opcodes.SMSG_QUESTGIVER_OFFER_REWARD);
    }

    /** Asks with the guid and, unless 0, {@code more}; the packets of before stay. */
    private byte[] ask(Creature c, int opcode, int more, int answer) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(c.guid);
        if (more != 0) {
            b.putU32(more);
        }
        client.handle(world, opcode, b.array());
        List<byte[]> all = packets(answer);
        return all.get(all.size() - 1);
    }

    private void handIn(Creature c) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(c.guid);
        b.putU32(QUEST);
        b.putU32(0);
        client.handle(world, Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, b.array());
    }

    private void abandon() {
        client.handle(world, Opcodes.CMSG_QUESTLOG_REMOVE_QUEST, new byte[] {(byte) slot()});
    }

    private int state() {
        return p.questLogState[slot()];
    }

    private int slot() {
        return slot(QUEST);
    }

    private int slot(int quest) {
        for (int i = 0; i < p.questLogId.length; i++) {
            if (p.questLogId[i] == quest) {
                return i;
            }
        }
        return -1;
    }

    private static boolean contains(byte[] packet, String text) {
        return new String(packet, StandardCharsets.UTF_8).contains(text);
    }

    private void quest(String yaml) {
        try {
            Files.writeString(dir.resolve("quest.yaml"), yaml);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
