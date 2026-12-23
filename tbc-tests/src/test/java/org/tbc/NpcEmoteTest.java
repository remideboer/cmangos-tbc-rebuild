package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.dbscript.Condition;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-112..114: emotes of the player, the answer of an NPC, and NPCs that emote by themselves. */
class NpcEmoteTest extends NpcScriptFixture {
    private static final int FRIENDLY = 12;
    private static final int TEXT_EMOTE_SALUTE = 78;
    private static final int TEXT_EMOTE_SIT = 86;
    private static final int TEXT_EMOTE_DANCE = 34;
    private static final int EMOTE_SALUTE = 66;
    private static final int STATE_SIT = 13;
    private static final int STATE_WORK = 69;
    private static final int ALLIANCE_ONLY = 4;
    private static final int ALLIANCE = 469;
    private static final int CONDITION_TEAM = 6;

    /** TP-SL34-112: General Marcus Jonathan returns the salute of the Alliance, and of nobody else. */
    @Test
    void anNpcAnswersTheEmoteItWaitsFor() {
        world.objectMgr.dbScriptData.put(new Condition(ALLIANCE_ONLY, CONDITION_TEAM, ALLIANCE, 0, 0, 0, 0));
        Creature general = npc(FRIENDLY, 3, row(EventAi.EVENT_RECEIVE_EMOTE, REPEAT, TEXT_EMOTE_SALUTE, ALLIANCE_ONLY,
                0, 0, act(EventAi.ACTION_EMOTE, EMOTE_SALUTE)));
        emote(client, TEXT_EMOTE_DANCE, general.guid);
        emote(client, TEXT_EMOTE_SALUTE, 0L);
        assertEquals(List.of(), gestures(general.guid), "another emote, or the same one to nobody");

        emote(client, TEXT_EMOTE_SALUTE, general.guid);
        emote(client, TEXT_EMOTE_SALUTE, general.guid);
        assertEquals(List.of(EMOTE_SALUTE, EMOTE_SALUTE), gestures(general.guid));

        p.team = 67;
        client.clear();
        emote(client, TEXT_EMOTE_SALUTE, general.guid);
        assertEquals(List.of(), gestures(general.guid));
    }

    /** TP-SL34-112: Innkeeper Allison: the emote completes the quest and she says something. */
    @Test
    void theRightEmoteCompletesTheQuest() {
        int quest = 8_356;
        world.objectMgr.quests.put(quest, new QuestTemplate(quest, "Flexing", 1, 0, 0, "", "", 0, 0, 0, 0, 1, 0, 0, 0));
        world.objectMgr.questExtras.put(quest, QuestExtras.explore());
        world.objectMgr.dbScriptData.put(new BroadcastText(10_956, "Oh, you!", "", 0, 0, 0, 0));
        p.questLogId[0] = quest;
        p.questLogState[0] = 0;
        Creature allison = npc(FRIENDLY, 3, row(EventAi.EVENT_RECEIVE_EMOTE, REPEAT, 41, 0, 0, 0,
                act(EventAi.ACTION_EMOTE, 23), act(EventAi.ACTION_QUEST_EVENT, quest, EventAi.TARGET_INVOKER, 0),
                act(EventAi.ACTION_TEXT, 10_956)));
        emote(client, 41, allison.guid);
        assertEquals(List.of(23), gestures(allison.guid));
        assertEquals(1, p.questLogState[0]);
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_COMPLETE));
        assertTrue(client.saw(Opcodes.SMSG_MESSAGECHAT));
    }

    /** TP-SL34-113: everyone nearby reads who is meant and sees the gesture; a pose has none. */
    @Test
    void bystandersSeeTheEmoteAndItsTarget() {
        world.objectMgr.dbScriptData.gesture(TEXT_EMOTE_SALUTE, EMOTE_SALUTE);
        world.objectMgr.dbScriptData.gesture(TEXT_EMOTE_SIT, STATE_SIT);
        Creature general = npc(FRIENDLY, 3);
        WowClientDouble near = enter(new World.Account(2, "SECOND", new byte[40], 3, 1, "Win", "x86"), "Near", 1);
        near.heartbeat(world, p.x + 20, p.y, p.z, 0f);
        near.clear();
        emote(client, TEXT_EMOTE_SALUTE, general.guid);

        WowBuffer line = new WowBuffer(near.payload(Opcodes.SMSG_TEXT_EMOTE));
        assertEquals(p.guid, line.getU64());
        assertEquals(TEXT_EMOTE_SALUTE, line.getU32());
        line.getU32();
        assertEquals(general.name.length() + 1, line.getU32());
        assertEquals(general.name, line.getCString());
        assertEquals(EMOTE_SALUTE, WowClientDouble.u32le(near.payload(Opcodes.SMSG_EMOTE), 0));

        near.clear();
        emote(client, TEXT_EMOTE_SIT, 0L);
        assertTrue(near.saw(Opcodes.SMSG_TEXT_EMOTE));
        assertFalse(near.saw(Opcodes.SMSG_EMOTE), "sitting down is up to the client");

        near.heartbeat(world, p.x + 30, p.y, p.z, 0f);
        near.clear();
        emote(client, TEXT_EMOTE_SALUTE, general.guid);
        assertFalse(near.saw(Opcodes.SMSG_TEXT_EMOTE), "too far away to notice");
    }

    /** TP-SL34-113 */
    @Test
    void theDeadAndUnknownEmotesDoNothing() {
        world.objectMgr.dbScriptData.gesture(TEXT_EMOTE_SALUTE, EMOTE_SALUTE);
        client.clear();
        emote(client, 9_999, 0L);
        assertFalse(client.saw(Opcodes.SMSG_TEXT_EMOTE));
        p.setHealth(0);
        emote(client, TEXT_EMOTE_SALUTE, 0L);
        assertFalse(client.saw(Opcodes.SMSG_TEXT_EMOTE));
    }

    /** TP-SL34-114: a dance goes on until something ends it, any other gesture plays once. */
    @Test
    void npcsEmoteByThemselves() {
        world.objectMgr.dbScriptData.random = bound -> 0;
        Creature worker = npc(FRIENDLY, 3,
                row(EventAi.EVENT_TIMER_OOC, 0, 1_000, 1_000, 0, 0, act(EventAi.ACTION_EMOTE, STATE_WORK)),
                row(EventAi.EVENT_TIMER_OOC, 0, 3_000, 3_000, 0, 0, act(EventAi.ACTION_EMOTE, 0)),
                row(EventAi.EVENT_TIMER_OOC, 0, 5_000, 5_000, 0, 0,
                        act(EventAi.ACTION_RANDOM_EMOTE, EMOTE_SALUTE, EMOTE_SALUTE, EMOTE_SALUTE)));
        run(2_000);
        assertEquals(STATE_WORK, client.valuesField(worker.guid, UpdateFields.UNIT_NPC_EMOTESTATE));
        client.clear();
        run(2_000);
        assertEquals(0, worker.getInt(UpdateFields.UNIT_NPC_EMOTESTATE));
        assertTrue(client.saw(Opcodes.SMSG_UPDATE_OBJECT));
        assertEquals(List.of(), gestures(worker.guid));
        run(2_000);
        assertEquals(List.of(EMOTE_SALUTE), gestures(worker.guid));
    }

    private void emote(WowClientDouble from, int textEmote, long target) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(textEmote);
        b.putU32(0);
        b.putU64(target);
        from.handle(world, Opcodes.CMSG_TEXT_EMOTE, b.array());
    }
}
