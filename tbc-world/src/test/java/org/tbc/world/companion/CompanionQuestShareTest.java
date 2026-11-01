package org.tbc.world.companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

/** TP-COMP-019 — share a quest with a summoned companion; the companion auto-accepts. */
class CompanionQuestShareTest {
    private static final World.Account ACC =
            new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int QUEST = 88019;
    private static final int PREV = 88018;
    private static final int SHARABLE = 0x8;
    /** QuestDef.h QUEST_PARTY_MSG_*. */
    private static final int MSG_CANT_TAKE = 1;
    private static final int MSG_ACCEPT = 2;
    private static final int MSG_TOO_FAR = 4;
    private static final int MSG_LOG_FULL = 6;

    @Test
    void pushWhenCompanionMeetsTakeRulesShouldAutoAccept() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        sink.clear();
        push(sink, world, QUEST);
        Player snap = owner.companion.snapshot();
        assertEquals(QUEST, snap.questLogId[0]);
        assertEquals(MSG_ACCEPT, resultCode(sink, snap));
    }

    @Test
    void pushWhenCompanionBelowMinLevelShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 70, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        sink.clear();
        push(sink, world, QUEST);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertEquals(MSG_CANT_TAKE, resultCode(sink, owner.companion.snapshot()));
    }

    @Test
    void pushWhenPreviousQuestMissingShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, PREV, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        owner.rewardedQuests.add(PREV);
        sink.clear();
        push(sink, world, QUEST);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertEquals(MSG_CANT_TAKE, resultCode(sink, owner.companion.snapshot()));
    }

    @Test
    void pushWhenAlreadyRewardedShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        owner.companion.snapshot().rewardedQuests.add(QUEST);
        sink.clear();
        push(sink, world, QUEST);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertEquals(MSG_CANT_TAKE, resultCode(sink, owner.companion.snapshot()));
    }

    @Test
    void pushWhenQuestLogFullShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        Player snap = owner.companion.snapshot();
        for (int i = 0; i < snap.questLogId.length; i++) {
            snap.questLogId[i] = 70000 + i;
        }
        sink.clear();
        push(sink, world, QUEST);
        for (int id : snap.questLogId) {
            assertNotEquals(QUEST, id);
        }
        assertEquals(MSG_LOG_FULL, resultCode(sink, snap));
    }

    @Test
    void pushWhenCompanionBeyondTenYardsShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        owner.companion.worldBody().x = owner.x + 11f;
        sink.clear();
        push(sink, world, QUEST);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertEquals(MSG_TOO_FAR, resultCode(sink, owner.companion.snapshot()));
    }

    @Test
    void pushWhenSourceItemAndBagsFullShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 2589, 1, 0, 0));
        owner.questLogId[0] = QUEST;
        Player snap = owner.companion.snapshot();
        fillBackpack(snap);
        sink.clear();
        push(sink, world, QUEST);
        assertNotEquals(QUEST, snap.questLogId[0]);
        assertEquals(MSG_CANT_TAKE, resultCode(sink, snap));
    }

    @Test
    void pushWhenSourceItemFitsShouldAcceptAndStoreIt() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 2589, 1, 0, 0));
        owner.questLogId[0] = QUEST;
        sink.clear();
        push(sink, world, QUEST);
        Player snap = owner.companion.snapshot();
        assertEquals(QUEST, snap.questLogId[0]);
        assertEquals(1, carried(snap, 2589));
        assertEquals(MSG_ACCEPT, resultCode(sink, snap));
    }

    @Test
    void shareWhenOwnerDoesNotHaveTheQuestShouldSkip() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 0, 0, 0, 0));
        int code = world.content.shareWithCompanion(
                owner, owner.companion.snapshot(), owner.companion.worldBody(), QUEST, world::nextItemGuid);
        assertEquals(-1, code);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
    }

    @Test
    void shareWhenQuestFlagsAreNotSharableShouldSkip() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        QuestTemplate q = quest(QUEST, 1, 0, 0, 0, 0, 0);
        world.objectMgr.quests.put(QUEST, q);
        owner.questLogId[0] = QUEST;
        int missing = world.content.shareWithCompanion(
                owner, owner.companion.snapshot(), owner.companion.worldBody(), QUEST, world::nextItemGuid);
        assertEquals(-1, missing);
        world.objectMgr.questExtras.put(QUEST, new QuestExtras(0, 0, 0, 0, 0, 0f, 0f, 0, 0, 0, 0));
        int plain = world.content.shareWithCompanion(
                owner, owner.companion.snapshot(), owner.companion.worldBody(), QUEST, world::nextItemGuid);
        assertEquals(-1, plain);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
    }

    @Test
    void shareWhenBodyIsMissingShouldBeTooFar() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        int code = world.content.shareWithCompanion(
                owner, owner.companion.snapshot(), null, QUEST, world::nextItemGuid);
        assertEquals(MSG_TOO_FAR, code);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
    }

    @Test
    void pushWhenCompanionAlreadyHasTheQuestShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        owner.companion.snapshot().questLogId[0] = QUEST;
        sink.clear();
        push(sink, world, QUEST);
        assertEquals(7, resultCode(sink, owner.companion.snapshot()));
    }

    @Test
    void pushWhenCompanionAlreadyFinishedTheQuestShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        Player snap = owner.companion.snapshot();
        snap.questLogId[0] = QUEST;
        snap.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        sink.clear();
        push(sink, world, QUEST);
        assertEquals(8, resultCode(sink, snap));
        assertEquals(QUEST, snap.questLogId[0]);
    }

    @Test
    void shareWhenTemplateIsMissingShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.questExtras.put(QUEST, new QuestExtras(0, 0, SHARABLE, 0, 0, 0f, 0f, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        int code = world.content.shareWithCompanion(
                owner, owner.companion.snapshot(), owner.companion.worldBody(), QUEST, world::nextItemGuid);
        assertEquals(MSG_CANT_TAKE, code);
    }

    @Test
    void pushWhenKillObjectiveRemainsShouldAcceptIncomplete() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        QuestTemplate q = new QuestTemplate(QUEST, "Share", 1, 0, 0, "", "",
                6, 1, 0, 0,
                1, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0);
        seed(world, q);
        owner.questLogId[0] = QUEST;
        sink.clear();
        push(sink, world, QUEST);
        Player snap = owner.companion.snapshot();
        assertEquals(QUEST, snap.questLogId[0]);
        assertEquals(0, snap.questLogState[0]);
    }

    @Test
    void pushWhenQuestIsTimedShouldStampExpiry() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 0, 0));
        world.objectMgr.questExtras.put(QUEST, new QuestExtras(0, 0, SHARABLE, 60, 0, 0f, 0f, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        long before = System.currentTimeMillis();
        push(sink, world, QUEST);
        assertTrue(owner.companion.snapshot().questExpiry[0] >= before + 60_000L);
    }

    @Test
    void pushWhenSourceItemIsTheObjectiveShouldCreditIt() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        QuestTemplate q = new QuestTemplate(QUEST, "Share", 1, 0, 0, "", "",
                0, 0, 2589, 1,
                1, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 2589, 1);
        seed(world, q);
        owner.questLogId[0] = QUEST;
        push(sink, world, QUEST);
        Player snap = owner.companion.snapshot();
        assertEquals(1, snap.questLogItemCount[0][0]);
        assertEquals(Content.QUEST_STATE_COMPLETE, snap.questLogState[0]);
    }

    @Test
    void completeWhenCompanionSharesTheQuestShouldRewardAndClearTheLog() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        QuestTemplate q = new QuestTemplate(QUEST, "Share", 1, 0, 80, "", "",
                6, 1, 0, 0,
                1, 0, 25, 1,
                111, 1, 222, 1,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0);
        world.objectMgr.quests.put(QUEST, q);
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        Player snap = owner.companion.snapshot();
        snap.questLogId[0] = QUEST;
        int moneyBefore = snap.money;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        WowBuffer in = new WowBuffer(16);
        in.putU64(npc.guid);
        in.putU32(QUEST);
        in.putU32(1);
        world.content.completeQuest(owner, world.map(owner.mapId, owner.instanceId), in,
                world::nextItemGuid, sink::send, world.characters::save);
        assertEquals(0, snap.questLogId[0]);
        assertTrue(snap.rewardedQuests.contains(QUEST));
        assertEquals(moneyBefore + 80, snap.money);
        assertEquals(1, carried(snap, 25));
        assertEquals(1, carried(snap, 222));
        assertEquals(0, carried(snap, 111));
        assertTrue(chatContains(sink, "Alt completes Share."));
        Player stored = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        assertTrue(stored.rewardedQuests.contains(QUEST));
        assertEquals(0, stored.questLogId[0]);
    }

    @Test
    void completeWhenCompanionNeverAcceptedShouldLeaveThemUnchanged() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 40, 0));
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        Player snap = owner.companion.snapshot();
        int moneyBefore = snap.money;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        WowBuffer in = new WowBuffer(16);
        in.putU64(npc.guid);
        in.putU32(QUEST);
        in.putU32(0);
        world.content.completeQuest(owner, world.map(owner.mapId, owner.instanceId), in,
                world::nextItemGuid, sink::send, world.characters::save);
        assertEquals(0, snap.questLogId[0]);
        assertTrue(snap.rewardedQuests.isEmpty());
        assertEquals(moneyBefore, snap.money);
        assertFalse(chatContains(sink, "completes"));
    }

    private static Creature turnInNpc(World world, Player owner) {
        int entry = 8801;
        world.objectMgr.creatures.put(entry, new CreatureTemplate(
                entry, "Giver", 1, 12, 100, 1, Content.UNIT_NPC_FLAG_QUESTGIVER, "", "", 0));
        world.objectMgr.questInvolved.put(entry, java.util.List.of(QUEST));
        Creature npc = world.objectMgr.spawnCreature(entry, owner.mapId, owner.x, owner.y, owner.z, 0, null);
        world.map(owner.mapId, owner.instanceId).add(npc);
        return npc;
    }

    private static boolean chatContains(Sink sink, String text) {
        byte[] chat = sink.last.get(Opcodes.SMSG_MESSAGECHAT);
        return chat != null && new String(chat, java.nio.charset.StandardCharsets.UTF_8).contains(text);
    }

    private static void seed(World world, QuestTemplate q) {
        world.objectMgr.quests.put(q.id(), q);
        world.objectMgr.questExtras.put(q.id(), new QuestExtras(0, 0, SHARABLE, 0, 0, 0f, 0f, 0, 0, 0, 0));
    }

    private static void summon(World world, Player owner) {
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
    }

    private static void push(Sink sink, World world, int questId) {
        WowBuffer push = new WowBuffer(4);
        push.putU32(questId);
        sink.session.handle(world, Opcodes.CMSG_PUSHQUESTTOPARTY, push.array());
    }

    private static void fillBackpack(Player p) {
        for (int slot = Content.BACKPACK_START; slot < Content.BACKPACK_END; slot++) {
            Item it = new Item(slot, 6948);
            it.bag = 0;
            it.slot = slot;
            it.ownerGuid = org.tbc.world.entity.Guid.low(p.guid);
            p.items.put(slot, it);
        }
    }

    private static int carried(Player p, int entry) {
        int n = 0;
        for (Item it : p.items.values()) {
            if (it.entry == entry) {
                n += it.count;
            }
        }
        return n;
    }

    private static int resultCode(Sink sink, Player snap) {
        byte[] res = sink.last.get(Opcodes.MSG_QUEST_PUSH_RESULT);
        assertEquals(snap.guid, u64(res, 0));
        return res[8] & 0xFF;
    }

    private static QuestTemplate quest(int id, int minLevel, int prev, int srcItem, int srcCount,
                                       int rewMoney, int rewItem) {
        return new QuestTemplate(id, "Share", minLevel, 0, rewMoney, "", "",
                0, 0, 0, 0,
                1, 0, rewItem, rewItem > 0 ? 1 : 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                prev, 0, 0, srcItem, srcCount);
    }

    private static long u64(byte[] b, int o) {
        return (b[o] & 0xFFL) | ((b[o + 1] & 0xFFL) << 8) | ((b[o + 2] & 0xFFL) << 16)
                | ((b[o + 3] & 0xFFL) << 24) | ((b[o + 4] & 0xFFL) << 32) | ((b[o + 5] & 0xFFL) << 40)
                | ((b[o + 6] & 0xFFL) << 48) | ((b[o + 7] & 0xFFL) << 56);
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        void clear() {
            ops.clear();
            last.clear();
        }

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
