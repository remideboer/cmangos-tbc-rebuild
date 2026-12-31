package org.tbc.world.companion;

import org.tbc.world.world.Account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GroupQuest;
import org.tbc.world.content.ItemTemplate;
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
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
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
    void pushWhenCompanionBelowMinLevelShouldAccept() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        seed(world, quest(QUEST, 70, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        sink.clear();
        push(sink, world, QUEST);
        assertEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertEquals(MSG_ACCEPT, resultCode(sink, owner.companion.snapshot()));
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
    void pushWhenBloodElfQuestIsNotSharableShouldSkip() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, raceLocked(512));
        owner.questLogId[0] = QUEST;
        owner.companion.snapshot().reputations.setStanding(ReputationMgr.LIST_ORGRIMMAR,
                ReputationMgr.OPPOSING_NEUTRAL_STANDING - 1);
        sink.clear();
        push(sink, world, QUEST);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
    }

    @Test
    void pushWhenSharableBloodElfQuestShouldAutoAcceptOntoHumanCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, raceLocked(512));
        world.objectMgr.questExtras.put(QUEST, new QuestExtras(0, 0, SHARABLE, 0, 0, 0f, 0f, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        owner.companion.snapshot().reputations.setStanding(ReputationMgr.LIST_ORGRIMMAR,
                ReputationMgr.OPPOSING_NEUTRAL_STANDING - 1);
        sink.clear();
        push(sink, world, QUEST);
        assertEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertTrue(chatContains(sink, "Alt accepts Share."));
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
    void acceptWhenCompanionMeetsTakeRulesShouldCopyQuestWithoutShareFlag() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 0, 0));
        Creature npc = giver(world, owner);
        sink.clear();
        WowBuffer in = new WowBuffer(12);
        in.putU64(npc.guid);
        in.putU32(QUEST);
        sink.session.handle(world, Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, in.array());
        Player snap = owner.companion.snapshot();
        assertEquals(QUEST, snap.questLogId[0]);
        assertEquals(0, snap.questLogCounts[0][0]);
        assertTrue(chatContains(sink, "Alt accepts Share."));
        Player stored = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        assertEquals(QUEST, stored.questLogId[0]);
    }

    @Test
    void acceptWhenQuestIsBloodElfOnlyShouldStillCopyOntoHumanCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, raceLocked(512));
        owner.companion.snapshot().reputations.setStanding(ReputationMgr.LIST_ORGRIMMAR,
                ReputationMgr.OPPOSING_NEUTRAL_STANDING - 1);
        Creature npc = giver(world, owner);
        sink.clear();
        accept(sink, world, owner, npc);
        assertEquals(QUEST, owner.questLogId[0]);
        assertEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertTrue(chatContains(sink, "Alt accepts Share."));
    }

    @Test
    void acceptWhenCompanionMissesPreviousQuestShouldSkip() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, PREV, 0, 0, 0, 0));
        world.objectMgr.quests.put(PREV, quest(PREV, 1, 0, 0, 0, 0, 0));
        owner.rewardedQuests.add(PREV);
        Creature npc = giver(world, owner);
        sink.clear();
        WowBuffer in = new WowBuffer(12);
        in.putU64(npc.guid);
        in.putU32(QUEST);
        sink.session.handle(world, Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, in.array());
        assertEquals(QUEST, owner.questLogId[0]);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertFalse(chatContains(sink, "accepts"));
    }

    @Test
    void acceptWhenCompanionAlreadyHasTheQuestShouldLeaveIt() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.companion.snapshot().questLogId[0] = QUEST;
        Creature npc = giver(world, owner);
        sink.clear();
        accept(sink, world, owner, npc);
        assertEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[1]);
        assertFalse(chatContains(sink, "accepts"));
    }

    @Test
    void acceptWhenCompanionLogIsFullShouldSkip() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 0, 0));
        Player snap = owner.companion.snapshot();
        for (int i = 0; i < snap.questLogId.length; i++) {
            snap.questLogId[i] = 70000 + i;
        }
        Creature npc = giver(world, owner);
        sink.clear();
        accept(sink, world, owner, npc);
        for (int id : snap.questLogId) {
            assertNotEquals(QUEST, id);
        }
        assertFalse(chatContains(sink, "accepts"));
    }

    @Test
    void acceptWhenKillObjectiveRemainsShouldCopyItIncomplete() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, new QuestTemplate(QUEST, "Share", 1, 0, 0, "", "", 6, 1));
        Creature npc = giver(world, owner);
        sink.clear();
        accept(sink, world, owner, npc);
        assertEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertEquals(0, owner.companion.snapshot().questLogState[0]);
    }

    @Test
    void acceptWhenSourceItemFitsShouldStoreItAndAbandonShouldRemoveIt() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 2589, 1, 0, 0));
        Creature npc = giver(world, owner);
        sink.clear();
        accept(sink, world, owner, npc);
        Player snap = owner.companion.snapshot();
        assertEquals(QUEST, snap.questLogId[0]);
        assertEquals(1, carried(snap, 2589));
        sink.clear();
        abandon(sink, world, 0);
        assertEquals(0, snap.questLogId[0]);
        assertEquals(0, carried(snap, 2589));
        assertTrue(chatContains(sink, "Alt abandons Share."));
        Player stored = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        assertEquals(0, stored.questLogId[0]);
    }

    @Test
    void acceptWhenCompanionBagsAreFullShouldSkipTheSourceItemQuest() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 2589, 1, 0, 0));
        fillBackpack(owner.companion.snapshot());
        Creature npc = giver(world, owner);
        sink.clear();
        accept(sink, world, owner, npc);
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertFalse(chatContains(sink, "accepts"));
    }

    @Test
    void summonWhenOwnerHasQuestShouldCopyEligibleQuest() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        owner.questLogId[1] = 99999;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        sink.clear();
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Player snap = owner.companion.snapshot();
        assertEquals(QUEST, snap.questLogId[0]);
        assertTrue(chatContains(sink, "Alt accepts Share."));
        Player stored = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        assertEquals(QUEST, stored.questLogId[0]);
    }

    @Test
    void loginWhenCompanionCharacterLoadsShouldKeepTheOwnersQuestProgress() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.objectMgr.quests.put(QUEST, new QuestTemplate(QUEST, "Share", 1, 0, 0, "", "", 6, 10));
        owner.questLogId[0] = QUEST;
        owner.questLogCounts[0][0] = 4;
        owner.questLogItemCount[0][1] = 2;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Player snap = owner.companion.snapshot();
        Player loggedIn = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        assertEquals(QUEST, loggedIn.questLogId[0]);
        assertEquals(4, loggedIn.questLogCounts[0][0]);
        assertEquals(2, loggedIn.questLogItemCount[0][1]);
        Creature victim = new Creature();
        victim.entry = 6;
        world.content.killedMonsterCredit(owner, world.map(owner.mapId, owner.instanceId), victim, sink::send);
        Player afterKill = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        assertEquals(QUEST, afterKill.questLogId[0]);
        assertEquals(5, afterKill.questLogCounts[0][0]);
        assertEquals(5, snap.questLogCounts[0][0]);
        assertEquals(2, afterKill.questLogItemCount[0][1]);
    }

    @Test
    void summonWhenCompanionMissesPreviousQuestShouldSkip() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, PREV, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        owner.rewardedQuests.add(PREV);
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        sink.clear();
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertNotEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertFalse(chatContains(sink, "accepts"));
    }

    @Test
    void abandonWhenCompanionDoesNotHaveTheQuestShouldLeaveThem() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        sink.clear();
        abandon(sink, world, 0);
        assertEquals(0, owner.questLogId[0]);
        assertEquals(0, owner.companion.snapshot().questLogId[0]);
        assertFalse(chatContains(sink, "abandons"));
    }

    @Test
    void completeWhenSwordFitsShouldPreferItOverAHigherStaff() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int sword = 88111;
        int staff = 88112;
        world.objectMgr.items.put(sword, gear(sword, Player.ITEM_CLASS_WEAPON, 7, -1, -1, 10, 0, 0));
        world.objectMgr.items.put(staff, gear(staff, Player.ITEM_CLASS_WEAPON, 10, -1, -1, 40, 0, 0));
        world.objectMgr.quests.put(QUEST, choiceQuest(80, sword, staff));
        Player snap = owner.companion.snapshot();
        snap.addWeaponProficiency(1 << 7);
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        snap.questLogId[0] = QUEST;
        int moneyBefore = snap.money;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertEquals(0, snap.questLogId[0]);
        assertTrue(snap.rewardedQuests.contains(QUEST));
        assertEquals(1, carried(snap, sword));
        assertEquals(0, carried(snap, staff));
        assertEquals(moneyBefore + 80, snap.money);
        assertTrue(chatContains(sink, "Alt completes Share."));
    }

    @Test
    void completeWhenClassCannotUseTheBetterItemShouldTakeTheFittingOne() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int sword = 88121;
        int staff = 88122;
        world.objectMgr.items.put(sword, gear(sword, Player.ITEM_CLASS_WEAPON, 7, 1, -1, 5, 0, 0));
        world.objectMgr.items.put(staff, gear(staff, Player.ITEM_CLASS_WEAPON, 10, 128, -1, 50, 0, 0));
        world.objectMgr.quests.put(QUEST, choiceQuest(10, staff, sword));
        Player snap = owner.companion.snapshot();
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        snap.questLogId[0] = QUEST;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertEquals(1, carried(snap, sword));
        assertEquals(0, carried(snap, staff));
    }

    @Test
    void completeWhenNoChoiceFitsShouldKeepTheQuestMoney() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int orcSword = 88131;
        world.objectMgr.items.put(orcSword, gear(orcSword, Player.ITEM_CLASS_WEAPON, 7, -1, 2, 20, 0, 0));
        world.objectMgr.quests.put(QUEST, choiceQuest(40, orcSword, 0));
        Player snap = owner.companion.snapshot();
        snap.addWeaponProficiency(1 << 7);
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        snap.questLogId[0] = QUEST;
        int moneyBefore = snap.money;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertEquals(0, carried(snap, orcSword));
        assertEquals(moneyBefore + 40, snap.money);
    }

    @Test
    void completeWhenPlateFitsAndClothDoesNotShouldTakeThePlate() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int cloth = 88141;
        int plate = 88142;
        world.objectMgr.items.put(cloth, gear(cloth, Player.ITEM_CLASS_ARMOR, 1, -1, -1, 30, 0, 0));
        world.objectMgr.items.put(plate, gear(plate, Player.ITEM_CLASS_ARMOR, 4, -1, -1, 10, 0, 0));
        world.objectMgr.quests.put(QUEST, choiceQuest(0, cloth, plate));
        Player snap = owner.companion.snapshot();
        snap.addArmorProficiency(1 << 4);
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        snap.questLogId[0] = QUEST;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertEquals(0, carried(snap, cloth));
        assertEquals(1, carried(snap, plate));
    }

    @Test
    void completeWhenHigherItemLevelFitsShouldReplaceTheWeakerChoice() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int weak = 88151;
        int strong = 88152;
        world.objectMgr.items.put(weak, gear(weak, Player.ITEM_CLASS_WEAPON, 7, -1, -1, 10, 2, 5));
        world.objectMgr.items.put(strong, gear(strong, Player.ITEM_CLASS_WEAPON, 7, -1, -1, 20, 2, 5));
        world.objectMgr.quests.put(QUEST, choiceQuest(0, weak, strong));
        Player snap = owner.companion.snapshot();
        snap.addWeaponProficiency(1 << 7);
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        snap.questLogId[0] = QUEST;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertEquals(0, carried(snap, weak));
        assertEquals(1, carried(snap, strong));
    }

    @Test
    void completeWhenChoicesTieShouldKeepTheFirst() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int first = 88161;
        int second = 88162;
        world.objectMgr.items.put(first, gear(first, Player.ITEM_CLASS_WEAPON, 7, -1, -1, 10, 2, 5));
        world.objectMgr.items.put(second, gear(second, Player.ITEM_CLASS_WEAPON, 7, -1, -1, 10, 2, 5));
        world.objectMgr.quests.put(QUEST, choiceQuest(0, first, second));
        Player snap = owner.companion.snapshot();
        snap.addWeaponProficiency(1 << 7);
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        snap.questLogId[0] = QUEST;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 1);
        assertEquals(1, carried(snap, first));
        assertEquals(0, carried(snap, second));
    }

    @Test
    void completeWhenCompanionDidNotHaveTheQuestShouldStillRewardAFittingItem() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int ring = 88171;
        world.objectMgr.items.put(ring, gear(ring, Player.ITEM_CLASS_ARMOR, 0, -1, -1, 5, 0, 0));
        world.objectMgr.quests.put(QUEST, choiceQuest(15, ring, 0));
        Player snap = owner.companion.snapshot();
        snap.addArmorProficiency(1 << 4);
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertTrue(snap.rewardedQuests.contains(QUEST));
        assertEquals(1, carried(snap, ring));
        assertEquals(0, snap.questLogId[0]);
        assertFalse(chatContains(sink, "accepts"));
        assertTrue(chatContains(sink, "Alt completes Share."));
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
        assertEquals(0, carried(snap, 222));
        assertEquals(0, carried(snap, 111));
        assertTrue(chatContains(sink, "Alt completes Share."));
        Player stored = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        assertTrue(stored.rewardedQuests.contains(QUEST));
        assertEquals(0, stored.questLogId[0]);
    }

    @Test
    void completeWhenCompanionMissesPreviousQuestShouldNotReward() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, PREV, 0, 0, 40, 0));
        owner.rewardedQuests.add(PREV);
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        Player snap = owner.companion.snapshot();
        int moneyBefore = snap.money;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertEquals(0, snap.questLogId[0]);
        assertTrue(snap.rewardedQuests.isEmpty());
        assertEquals(moneyBefore, snap.money);
        assertFalse(chatContains(sink, "completes"));
    }

    @Test
    void completeWhenCompanionCanTakeButNeverAcceptedShouldRewardMoney() {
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
        complete(sink, world, owner, npc, 0);
        assertEquals(0, snap.questLogId[0]);
        assertTrue(snap.rewardedQuests.contains(QUEST));
        assertEquals(moneyBefore + 40, snap.money);
        assertFalse(chatContains(sink, "accepts"));
        assertTrue(chatContains(sink, "Alt completes Share."));
    }

    @Test
    void completeWhenArmorProficiencyIsUnsetShouldStillTakeTheArmor() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int cloth = 88181;
        world.objectMgr.items.put(cloth, gear(cloth, Player.ITEM_CLASS_ARMOR, 1, -1, -1, 8, 2, 1));
        world.objectMgr.quests.put(QUEST, choiceQuest(0, cloth, 0));
        Player snap = owner.companion.snapshot();
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        snap.questLogId[0] = QUEST;
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertEquals(1, carried(snap, cloth));
    }

    @Test
    void abandonWhenCompanionHasTheQuestShouldClearIt() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        Player snap = owner.companion.snapshot();
        snap.questLogId[0] = QUEST;
        sink.clear();
        abandon(sink, world, 0);
        assertEquals(0, owner.questLogId[0]);
        assertEquals(0, snap.questLogId[0]);
        assertTrue(chatContains(sink, "Alt abandons Share."));
        Player stored = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        assertEquals(0, stored.questLogId[0]);
    }

    @Test
    void abandonWhenQuestTemplateIsMissingShouldClearWithoutChat() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        int missing = 88099;
        owner.questLogId[0] = missing;
        Player snap = owner.companion.snapshot();
        snap.questLogId[0] = missing;
        sink.clear();
        abandon(sink, world, 0);
        assertEquals(0, snap.questLogId[0]);
        assertFalse(chatContains(sink, "abandons"));
    }

    @Test
    void turnInWhenQuestItemsAreSplitAcrossCompanionsShouldCompleteAndConsumeThem() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Beryl", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Cade", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Beryl", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Cade", 1));
        int item = 2589;
        QuestTemplate q = new QuestTemplate(QUEST, "Collect", 1, 0, 0, "", "",
                0, 0, item, 8,
                1, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0);
        world.objectMgr.quests.put(QUEST, q);
        owner.questLogId[0] = QUEST;
        Player beryl = owner.companions[0].snapshot();
        Player cade = owner.companions[1].snapshot();
        beryl.questLogId[0] = QUEST;
        cade.questLogId[0] = QUEST;
        giveStack(owner, item, 5, 1);
        giveStack(beryl, item, 2, 2);
        giveStack(cade, item, 1, 3);
        sink.clear();
        world.content.itemAddedQuestCheck(owner, world.map(owner.mapId, owner.instanceId),
                item, 1, sink::send);
        assertEquals(8, owner.questLogItemCount[0][0]);
        assertEquals(8, beryl.questLogItemCount[0][0]);
        assertEquals(8, cade.questLogItemCount[0][0]);
        assertEquals(Content.QUEST_STATE_COMPLETE, owner.questLogState[0]);
        Creature npc = turnInNpc(world, owner);
        sink.clear();
        complete(sink, world, owner, npc, 0);
        assertTrue(owner.rewardedQuests.contains(QUEST));
        assertTrue(beryl.rewardedQuests.contains(QUEST));
        assertTrue(cade.rewardedQuests.contains(QUEST));
        assertEquals(0, carried(owner, item));
        assertEquals(0, carried(beryl, item));
        assertEquals(0, carried(cade, item));
    }

    @Test
    void checkWhenTheGroupIsShortShouldStayIncomplete() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player owner = sink.session.player();
        summon(world, owner);
        int item = 2589;
        world.objectMgr.quests.put(QUEST, collectQuest(item, 8));
        owner.questLogId[0] = QUEST;
        Player alt = owner.companion.snapshot();
        alt.questLogId[0] = QUEST;
        giveStack(owner, item, 3, 1);
        giveStack(alt, item, 1, 2);
        sink.clear();
        world.content.itemAddedQuestCheck(owner, world.map(owner.mapId, owner.instanceId),
                item, 1, sink::send);
        assertEquals(4, owner.questLogItemCount[0][0]);
        assertEquals(4, alt.questLogItemCount[0][0]);
        assertNotEquals(Content.QUEST_STATE_COMPLETE, owner.questLogState[0]);
        assertFalse(sink.last.containsKey(Opcodes.SMSG_QUESTUPDATE_COMPLETE));
        WowBuffer add = new WowBuffer(sink.last.get(Opcodes.SMSG_QUESTUPDATE_ADD_ITEM));
        assertEquals(item, add.getU32());
        assertEquals(4, add.getU32());
        Creature npc = turnInNpc(world, owner);
        complete(sink, world, owner, npc, 0);
        assertFalse(owner.rewardedQuests.contains(QUEST));
        assertEquals(3, carried(owner, item));
        assertEquals(1, carried(alt, item));
    }

    @Test
    void checkWhenAlreadyCompleteShouldNotSendCompleteAgain() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player owner = sink.session.player();
        summon(world, owner);
        int item = 2589;
        world.objectMgr.quests.put(QUEST, collectQuest(item, 8));
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        owner.questLogItemCount[0][0] = 8;
        owner.companion.snapshot().questLogId[0] = QUEST;
        giveStack(owner, item, 8, 1);
        sink.clear();
        world.content.itemAddedQuestCheck(owner, world.map(owner.mapId, owner.instanceId),
                item, 1, sink::send);
        assertEquals(Content.QUEST_STATE_COMPLETE, owner.questLogState[0]);
        assertFalse(sink.last.containsKey(Opcodes.SMSG_QUESTUPDATE_COMPLETE));
    }

    @Test
    void checkWhenTheQuestTemplateIsMissingShouldLeaveTheLog() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player owner = sink.session.player();
        summon(world, owner);
        int missing = 88099;
        owner.questLogId[0] = missing;
        world.content.itemAddedQuestCheck(owner, world.map(owner.mapId, owner.instanceId),
                2589, 1, sink::send);
        assertEquals(missing, owner.questLogId[0]);
        assertNotEquals(Content.QUEST_STATE_COMPLETE, owner.questLogState[0]);
    }

    @Test
    void checkWhenTheQuestIsFailedShouldStayFailed() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player owner = sink.session.player();
        summon(world, owner);
        int item = 2589;
        world.objectMgr.quests.put(QUEST, collectQuest(item, 8));
        owner.questLogId[0] = QUEST;
        owner.questLogState[0] = Content.QUEST_STATE_FAIL;
        owner.companion.snapshot().questLogId[0] = QUEST;
        giveStack(owner, item, 8, 1);
        sink.clear();
        world.content.itemAddedQuestCheck(owner, world.map(owner.mapId, owner.instanceId),
                item, 1, sink::send);
        assertEquals(Content.QUEST_STATE_FAIL, owner.questLogState[0]);
        assertFalse(sink.last.containsKey(Opcodes.SMSG_QUESTUPDATE_COMPLETE));
        Creature npc = turnInNpc(world, owner);
        complete(sink, world, owner, npc, 0);
        assertFalse(owner.rewardedQuests.contains(QUEST));
        assertEquals(8, carried(owner, item));
    }

    @Test
    void turnInWhenTheOwnerHoldsEveryItemShouldLeaveTheCompanionRemainder() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player owner = sink.session.player();
        summon(world, owner);
        int item = 2589;
        world.objectMgr.quests.put(QUEST, collectQuest(item, 8));
        owner.questLogId[0] = QUEST;
        Player alt = owner.companion.snapshot();
        alt.questLogId[0] = QUEST;
        giveStack(owner, item, 8, 1);
        giveStack(alt, item, 3, 2);
        world.content.itemAddedQuestCheck(owner, world.map(owner.mapId, owner.instanceId),
                item, 1, sink::send);
        assertEquals(Content.QUEST_STATE_COMPLETE, owner.questLogState[0]);
        Creature npc = turnInNpc(world, owner);
        complete(sink, world, owner, npc, 0);
        assertTrue(owner.rewardedQuests.contains(QUEST));
        assertTrue(alt.rewardedQuests.contains(QUEST));
        assertEquals(0, carried(owner, item));
        assertEquals(3, carried(alt, item));
    }

    /** TP-SL34-1340 and 1341; the quest without items in the same log is left alone. */
    @Test
    void recountWhenItemsLeaveTheGroupShouldOpenTheQuestAgain() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player owner = sink.session.player();
        summon(world, owner);
        int item = 2589;
        world.objectMgr.quests.put(QUEST, collectQuest(item, 8));
        world.objectMgr.quests.put(PREV, quest(PREV, 1, 0, 0, 0, 0, 0));
        owner.questLogId[0] = QUEST;
        owner.questLogId[1] = PREV;
        owner.questLogState[1] = Content.QUEST_STATE_COMPLETE;
        giveStack(owner, item, 5, 1);
        giveStack(owner.companion.snapshot(), item, 3, 2);
        recount(world, owner, sink);
        assertEquals(Content.QUEST_STATE_COMPLETE, owner.questLogState[0]);

        owner.companion.snapshot().items.clear();
        recount(world, owner, sink);
        assertEquals(0, owner.questLogState[0]);
        assertEquals(5, owner.questLogItemCount[0][0]);

        giveStack(owner.companion.snapshot(), item, 3, 2);
        recount(world, owner, sink);
        assertEquals(Content.QUEST_STATE_COMPLETE, owner.questLogState[0]);
        world.companions.dismiss(world, owner);
        recount(world, owner, sink);
        assertEquals(0, owner.questLogState[0]);
        assertEquals(5, owner.questLogItemCount[0][0]);
        assertEquals(Content.QUEST_STATE_COMPLETE, owner.questLogState[1]);
    }

    /** TP-SL34-1342 */
    @Test
    void turnInWhenACompanionWithoutTheQuestPaysShouldSaveOnlyThatOne() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player owner = sink.session.player();
        summon(world, owner);
        world.characters.create(ACC.id(), "Cade", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Cade", 1));
        int item = 2589;
        world.objectMgr.quests.put(QUEST, collectQuest(item, 8));
        owner.questLogId[0] = QUEST;
        Player payer = owner.companions[0].snapshot();
        Player idle = owner.companions[1].snapshot();
        giveStack(owner, item, 5, 1);
        giveStack(payer, item, 3, 2);
        for (Player snap : List.of(payer, idle)) {
            snap.rewardedQuests.add(QUEST);
            snap.dirty = false;
        }
        recount(world, owner, sink);
        List<Player> saved = new ArrayList<>();
        WowBuffer in = new WowBuffer(16);
        in.putU64(turnInNpc(world, owner).guid);
        in.putU32(QUEST);
        in.putU32(0);
        assertTrue(world.content.completeQuest(owner, world.map(owner.mapId, owner.instanceId), in,
                world::nextItemGuid, sink::send, saved::add));
        assertEquals(0, carried(payer, item));
        assertTrue(saved.contains(payer));
        assertFalse(saved.contains(idle));
    }

    private static void recount(World world, Player owner, Sink sink) {
        GroupQuest.recount(owner, world.map(owner.mapId, owner.instanceId), world.objectMgr, sink::send);
    }

    @Test
    void removeWhenTheSlotIsEmptyShouldLeaveTheCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summon(world, owner);
        world.objectMgr.quests.put(QUEST, quest(QUEST, 1, 0, 0, 0, 0, 0));
        owner.companion.snapshot().questLogId[0] = QUEST;
        sink.clear();
        abandon(sink, world, 1);
        assertEquals(QUEST, owner.companion.snapshot().questLogId[0]);
        assertFalse(chatContains(sink, "abandons"));
    }

    private static Creature giver(World world, Player owner) {
        int entry = 8802;
        world.objectMgr.creatures.put(entry, new CreatureTemplate(
                entry, "Giver", 1, 12, 100, 1, Content.UNIT_NPC_FLAG_QUESTGIVER, "", "", 0));
        world.objectMgr.questGivers.put(entry, new ArrayList<>(List.of(QUEST)));
        Creature npc = world.objectMgr.spawnCreature(entry, owner.mapId, owner.x, owner.y, owner.z, 0, null);
        world.map(owner.mapId, owner.instanceId).add(npc);
        return npc;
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

    private static void accept(Sink sink, World world, Player owner, Creature npc) {
        WowBuffer in = new WowBuffer(12);
        in.putU64(npc.guid);
        in.putU32(QUEST);
        sink.session.handle(world, Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, in.array());
    }

    private static void abandon(Sink sink, World world, int slot) {
        WowBuffer in = new WowBuffer(1);
        in.putU8(slot);
        sink.session.handle(world, Opcodes.CMSG_QUESTLOG_REMOVE_QUEST, in.array());
    }

    private static void complete(Sink sink, World world, Player owner, Creature npc, int reward) {
        WowBuffer in = new WowBuffer(16);
        in.putU64(npc.guid);
        in.putU32(QUEST);
        in.putU32(reward);
        world.content.completeQuest(owner, world.map(owner.mapId, owner.instanceId), in,
                world::nextItemGuid, sink::send, world.characters::save);
    }

    private static QuestTemplate choiceQuest(int rewMoney, int choice1, int choice2) {
        return new QuestTemplate(QUEST, "Share", 1, 0, rewMoney, "", "",
                0, 0, 0, 0,
                1, 0, 0, 0,
                choice1, choice1 > 0 ? 1 : 0, choice2, choice2 > 0 ? 1 : 0);
    }

    private static ItemTemplate gear(int entry, int itemClass, int subClass, int allowableClass, int allowableRace,
                                     int itemLevel, int quality, int sellPrice) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = itemClass;
        t.subClass = subClass;
        t.allowableClass = allowableClass;
        t.allowableRace = allowableRace;
        t.itemLevel = itemLevel;
        t.quality = quality;
        t.sellPrice = sellPrice;
        t.name = "Reward";
        return t;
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

    private static QuestTemplate collectQuest(int item, int count) {
        return new QuestTemplate(QUEST, "Collect", 1, 0, 0, "", "",
                0, 0, item, count,
                1, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0);
    }

    private static void giveStack(Player p, int entry, int count, int slot) {
        Item it = new Item(slot, entry);
        it.count = count;
        it.bag = 0;
        it.slot = slot;
        it.ownerGuid = org.tbc.world.entity.Guid.low(p.guid);
        p.items.put(slot, it);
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

    /** Blood-elf RequiredRaces is 512. The human companion is outside that mask. */
    private static QuestTemplate raceLocked(int requiredRaces) {
        return new QuestTemplate(QUEST, "Share", 1, 0, 0, "", "",
                0, 0, 0, 0,
                1, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, requiredRaces, 0, 0, 0);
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
