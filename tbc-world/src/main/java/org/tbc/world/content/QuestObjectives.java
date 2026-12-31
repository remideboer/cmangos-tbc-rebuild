package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.classless.HeroClassUnlock;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.Arrays;
import java.util.function.BiConsumer;

import static org.tbc.world.content.Content.*;

/**
 * How far a player is with a quest: counts kills, items, places, emotes and standing, and knows when everything is done
 * (the quest part of CMaNGOS Player.cpp).
 *
 * <p>Changes when: something else counts for a quest, or counts in another way.
 * <p>Works with: {@link QuestTemplate} and {@link QuestExtras} (what a quest asks), {@link QuestCredits} (kills and used
 * objects), {@link QuestLogFields} (shows the progress), {@link QuestMarks} (the marks after the last step).
 */
class QuestObjectives {
    private final ObjectMgr mgr;
    private final QuestGiver quests;
    final QuestCredits credits;

    QuestObjectives(ObjectMgr mgr, QuestGiver quests) {
        this.mgr = mgr;
        this.quests = quests;
        this.credits = new QuestCredits(mgr, quests);
    }

    /**
     * CMaNGOS getDialogStatus uses QUEST_STATUS_COMPLETE, not a live objective recount.
     * Spell/event complete can set the log bit before counters catch up.
     */
    boolean readyToTurnIn(Player p, int slot, QuestTemplate q) {
        return p.questLogState[slot] == QUEST_STATE_COMPLETE || objectivesMet(p, slot, q);
    }

    /** Player::CompleteQuest — log bit, QUESTUPDATE_COMPLETE, refresh nearby ? / !. */
    void markQuestObjectivesComplete(Player p, GameMap map, int slot, int questId,
                                             BiConsumer<Integer, byte[]> send) {
        p.questLogState[slot] = QUEST_STATE_COMPLETE;
        writeLogField(p, slot);
        send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
        QuestLogFields.sendLogUpdate(p, slot, send);
        if (map != null) {
            quests.marks.questGiverStatusMultiple(p, map, send);
        }
    }

    /** Creature, item, game-object, spell, and explore objectives. */
    boolean objectivesMet(Player p, int slot, QuestTemplate q) {
        for (int i = 0; i < 4; i++) {
            if (q.reqCreatureOrGOCount(i) > 0) {
                if (q.reqCreatureOrGOId(i) != 0) {
                    if (p.questLogCounts[slot][i] < q.reqCreatureOrGOCount(i)) {
                        return false;
                    }
                }
            }
        }
        if (!itemsMet(p, slot, q)) {
            return false;
        }
        CreatureHitObjective hits = mgr.questCreatureHits.get(q.id());
        if (hits != null && p.questLogCounts[slot][1] < hits.count()) {
            return false;
        }
        EmoteNearNpcObjective emote = mgr.questEmoteNearNpc.get(q.id());
        if (emote != null && p.questLogCounts[slot][HeroClassUnlock.RALLY_ROAR_COUNT_SLOT] < 1) {
            return false;
        }
        if (!ReputationGains.reached(p, q.id())) {
            return false;
        }
        QuestExtras extra = mgr.questExtras.get(q.id());
        if (extra == null) {
            return true;
        }
        boolean event = extra.reqSpell1() > 0 && q.reqCreatureOrGOId(0) == 0 || extra.exploreOrEvent();
        return !event || happened(p, slot, q);
    }

    private static boolean itemsMet(Player p, int slot, QuestTemplate q) {
        for (int i = 0; i < 4; i++) {
            if (q.reqItemId(i) > 0 && p.questLogItemCount[slot][i] < q.reqItemCount(i)) {
                return false;
            }
        }
        return true;
    }

    /** The place was found, the escort arrived or the script is over. */
    static boolean happened(Player p, int slot, QuestTemplate q) {
        return q.reqCreatureOrGOId(0) == 0 ? p.questLogCounts[slot][0] >= 1 : p.questLogEvent[slot];
    }

    /**
     * Player::AdjustQuestReqItemCount. Raises each item objective to the count already
     * in bags and bank, clamped to the requirement. Does not lower a saved counter.
     */
    void adjustQuestReqItemCounts(Player p) {
        if (p == null) {
            return;
        }
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0) {
                continue;
            }
            QuestTemplate q = mgr.quest(questId);
            if (q == null) {
                continue;
            }
            adjustQuestReqItemCount(p, slot, q);
            if (p.questLogState[slot] == QUEST_STATE_FAIL) {
                continue;
            }
            if (objectivesMet(p, slot, q)) {
                p.questLogState[slot] = QUEST_STATE_COMPLETE;
            }
        }
    }

    void adjustQuestReqItemCount(Player p, int slot, QuestTemplate q) {
        for (int i = 0; i < 4; i++) {
            int reqId = q.reqItemId(i);
            int reqCount = q.reqItemCount(i);
            if (reqId <= 0 || reqCount <= 0) {
                continue;
            }
            boolean group = QuestItems.hasCompanion(p);
            int has = Math.min(group ? QuestItems.groupItemCount(p, reqId) : QuestItems.itemCount(p, reqId), reqCount);
            if (group || has > p.questLogItemCount[slot][i]) {
                p.questLogItemCount[slot][i] = has;
            }
        }
    }

    /**
     * Counts the items of the group again. A quest is done when the player and the companions have everything together,
     * and open again when something left their bags or a companion went home with it. Call it once more after the last
     * companion left: then only what the player has counts.
     */
    void recountGroupItems(Player p, GameMap map, BiConsumer<Integer, byte[]> send) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            QuestTemplate q = p.questLogId[slot] == 0 ? null : mgr.quest(p.questLogId[slot]);
            if (q == null || QuestRewards.asked(q).isEmpty()) {
                continue;
            }
            int[] before = p.questLogItemCount[slot].clone();
            if (!QuestItems.hasCompanion(p)) {
                Arrays.fill(p.questLogItemCount[slot], 0);
            }
            adjustQuestReqItemCount(p, slot, q);
            if (p.questLogState[slot] != QUEST_STATE_FAIL) {
                sendAdded(p, slot, q, before, send);
                settle(p, map, slot, q, !Arrays.equals(before, p.questLogItemCount[slot]), send);
            }
        }
    }

    private static void sendAdded(Player p, int slot, QuestTemplate q, int[] before, BiConsumer<Integer, byte[]> send) {
        for (int i = 0; i < before.length; i++) {
            int delta = p.questLogItemCount[slot][i] - before[i];
            if (delta > 0) {
                WowBuffer pkt = new WowBuffer(8);
                pkt.putU32(q.reqItemId(i));
                pkt.putU32(delta);
                send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_ITEM, pkt.array());
            }
        }
    }

    /** The state in the log after a count. Only a missing item opens a quest again: a script may have finished the rest. */
    private void settle(Player p, GameMap map, int slot, QuestTemplate q, boolean counted,
                        BiConsumer<Integer, byte[]> send) {
        boolean wasDone = p.questLogState[slot] == QUEST_STATE_COMPLETE;
        if (!wasDone && objectivesMet(p, slot, q)) {
            markQuestObjectivesComplete(p, map, slot, q.id(), send);
        } else if (wasDone && !itemsMet(p, slot, q)) {
            p.questLogState[slot] = 0;
            QuestLogFields.sendLogSlot(p, slot, send);
            quests.marks.questGiverStatusMultiple(p, map, send);
        } else if (counted) {
            writeLogField(p, slot);
        }
    }

    public void exploreAreaTrigger(Player p, GameMap map, int triggerId, BiConsumer<Integer, byte[]> send) {
        Integer questId = mgr.areaTriggerQuests.get(triggerId);
        if (questId == null) {
            return;
        }
        int slot = slotOf(p, questId);
        if (slot < 0) {
            return;
        }
        QuestTemplate q = mgr.quest(questId);
        if (q == null) {
            return;
        }
        QuestExtras extra = mgr.questExtras.get(questId);
        if (extra == null || !extra.exploreOrEvent()) {
            return;
        }
        eventHappened(p, map, slot, q, send);
    }

    /**
     * A spell of the player, or of somebody in the group when it is not the {@code own} one, reached {@code target}. A
     * few quests ask only for the spell.
     */
    public void spellCastCredit(Player p, GameMap map, Entity target, int spellId, boolean own,
                                BiConsumer<Integer, byte[]> send) {
        credits.struck(p, map, target, spellId, own, send);
        if (!own) {
            return;
        }
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                continue;
            }
            QuestExtras extra = mgr.questExtras.get(questId);
            QuestTemplate q = extra == null || extra.reqSpell1() != spellId ? null : mgr.quest(questId);
            if (q != null && q.reqCreatureOrGOId(0) == 0) {
                eventHappened(p, map, slot, q, send);
            }
        }
    }

    public void failExpired(Player p, long nowMs, BiConsumer<Integer, byte[]> send) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questExpiry[slot] == 0 || p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                continue;
            }
            if (nowMs < p.questExpiry[slot]) {
                continue;
            }
            p.questLogState[slot] = QUEST_STATE_FAIL;
            WowBuffer fail = new WowBuffer(4);
            fail.putU32(questId);
            send.accept(Opcodes.SMSG_QUESTUPDATE_FAILEDTIMER, fail.array());
        }
    }

    /** Player::AreaExploredOrEventHappens. The client says that an objective is done, also when others are still open. */
    void eventHappened(Player p, GameMap map, int slot, QuestTemplate q, BiConsumer<Integer, byte[]> send) {
        if (p.questLogState[slot] != 0 || happened(p, slot, q)) {
            return;
        }
        if (q.reqCreatureOrGOId(0) == 0) {
            p.questLogCounts[slot][0] = 1;
        } else {
            p.questLogEvent[slot] = true;
        }
        progressed(p, map, slot, q, send);
        if (p.questLogState[slot] == 0) {
            send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(q.id()));
        }
    }

    /** The log of the client after a step, and Player::CompleteQuest when that was the last one. */
    void progressed(Player p, GameMap map, int slot, QuestTemplate q, BiConsumer<Integer, byte[]> send) {
        if (objectivesMet(p, slot, q)) {
            markQuestObjectivesComplete(p, map, slot, q.id(), send);
        } else {
            QuestLogFields.sendLogSlot(p, slot, send);
        }
    }

    /**
     * Player.cpp KilledMonsterCredit / SendQuestUpdateAddCreatureOrGo.
     */
    public void killedMonsterCredit(Player p, GameMap map, Creature victim, BiConsumer<Integer, byte[]> send) {
        if (victim == null) {
            return;
        }
        if (reputationCheck(p, send)) {
            quests.marks.questGiverStatusMultiple(p, map, send);
        }
        credit(p, map, victim.entry, victim.guid, send);
    }

    void credit(Player p, GameMap map, int entry, long guid, BiConsumer<Integer, byte[]> send) {
        credits.count(p, map, entry, guid, 0, true, send);
    }

    /**
     * Landed melee hits on a creature objective (not a kill). Misses and spells do not call this.
     */
    public void creatureHitCredit(Player p, GameMap map, Creature victim, BiConsumer<Integer, byte[]> send) {
        if (victim == null) {
            return;
        }
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                continue;
            }
            CreatureHitObjective hits = mgr.questCreatureHits.get(questId);
            if (hits == null || hits.creatureEntry() != victim.entry) {
                continue;
            }
            int cur = p.questLogCounts[slot][1];
            if (cur >= hits.count()) {
                continue;
            }
            cur++;
            p.questLogCounts[slot][1] = cur;
            WowBuffer add = new WowBuffer(24);
            add.putU32(questId);
            add.putU32(hits.creatureEntry());
            add.putU32(cur);
            add.putU32(hits.count());
            add.putU64(victim.guid);
            send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_KILL, add.array());
            writeLogField(p, slot);
            QuestTemplate q = mgr.quest(questId);
            boolean done = q != null && objectivesMet(p, slot, q);
            if (done) {
                p.questLogState[slot] = QUEST_STATE_COMPLETE;
                writeLogField(p, slot);
                send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
            }
            QuestLogFields.sendLogUpdate(p, slot, send);
            if (done) {
                quests.marks.questGiverStatusMultiple(p, map, send);
            }
        }
    }

    /**
     * CMaNGOS {@code CreatureAI::ReceiveEmote}: Hero /roar near the named trainer.
     * Returns the NPC and spell to cast, or null.
     */
    public EmoteNearNpcObjective creditTextEmoteNearNpc(Player p, GameMap map, int textEmote,
                                           BiConsumer<Integer, byte[]> send) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                continue;
            }
            EmoteNearNpcObjective obj = mgr.questEmoteNearNpc.get(questId);
            if (obj == null || obj.textEmote() != textEmote) {
                continue;
            }
            int roarSlot = HeroClassUnlock.RALLY_ROAR_COUNT_SLOT;
            if (p.questLogCounts[slot][roarSlot] >= 1) {
                continue;
            }
            Creature npc = nearestNpc(p, map, org.tbc.world.classless.HeroStarterTrainers.warriorEntries());
            if (npc == null) {
                return null;
            }
            p.questLogCounts[slot][roarSlot] = 1;
            WowBuffer add = new WowBuffer(24);
            add.putU32(questId);
            add.putU32((int) npc.entry);
            add.putU32(1);
            add.putU32(1);
            add.putU64(npc.guid);
            send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_KILL, add.array());
            writeLogField(p, slot);
            QuestTemplate q = mgr.quest(questId);
            boolean done = objectivesMet(p, slot, q);
            if (done) {
                p.questLogState[slot] = QUEST_STATE_COMPLETE;
                writeLogField(p, slot);
                send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
            }
            QuestLogFields.sendLogUpdate(p, slot, send);
            if (done) {
                quests.marks.questGiverStatusMultiple(p, map, send);
            }
            return obj;
        }
        return null;
    }

    private static Creature nearestNpc(Player p, GameMap map, int[] entries) {
        for (Creature c : map.creatures.values()) {
            if (p.distance2d(c) > INTERACT_RANGE) {
                continue;
            }
            for (int entry : entries) {
                if (c.entry == entry) {
                    return c;
                }
            }
        }
        return null;
    }

    /** Player::ReputationChanged: true when a quest that asks for a standing is done now. */
    boolean reputationCheck(Player p, BiConsumer<Integer, byte[]> send) {
        boolean done = false;
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            QuestTemplate q = p.questLogState[slot] == 0 ? mgr.quest(questId) : null;
            if (q == null || p.reputations.rules().demandOf(questId).goal() == 0 || !objectivesMet(p, slot, q)) {
                continue;
            }
            p.questLogState[slot] = QUEST_STATE_COMPLETE;
            writeLogField(p, slot);
            send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
            QuestLogFields.sendLogUpdate(p, slot, send);
            done = true;
        }
        return done;
    }

    /**
     * Player.cpp ItemAddedQuestCheck / SendQuestUpdateAddItem.
     * Item objective slots 1–4. Packet is item u32 + added count u32 — not quest id.
     */
    public void itemAddedQuestCheck(Player p, GameMap map, int entry, int count, BiConsumer<Integer, byte[]> send) {
        if (QuestItems.hasCompanion(p)) {
            recountGroupItems(p, map, send);
            return;
        }
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                continue;
            }
            QuestTemplate q = mgr.quest(questId);
            if (q == null) {
                continue;
            }
            credit(p, map, slot, q, entry, count, send);
        }
    }

    /** Counts these for one quest, which is done when nothing else is missing. */
    void credit(Player p, GameMap map, int slot, QuestTemplate q, int entry, int count,
                BiConsumer<Integer, byte[]> send) {
        int[] added = new int[1];
        int objective = creditItem(p, slot, q, entry, count, added);
        if (objective < 0) {
            return;
        }
        WowBuffer pkt = new WowBuffer(8);
        pkt.putU32(q.reqItemId(objective));
        pkt.putU32(added[0]);
        send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_ITEM, pkt.array());
        if (objectivesMet(p, slot, q)) {
            p.questLogState[slot] = QUEST_STATE_COMPLETE;
            writeLogField(p, slot);
            send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(q.id()));
            QuestLogFields.sendLogUpdate(p, slot, send);
            quests.marks.questGiverStatusMultiple(p, map, send);
        }
    }

    /** First matching item slot still short of its count, or -1. added[0] is the clamped amount. */
    static int creditItem(Player p, int slot, QuestTemplate q, int entry, int count, int[] added) {
        for (int i = 0; i < 4; i++) {
            int reqId = q.reqItemId(i);
            int reqCount = q.reqItemCount(i);
            if (reqId <= 0 || reqId != entry) {
                continue;
            }
            int cur = p.questLogItemCount[slot][i];
            if (cur >= reqCount) {
                continue;
            }
            int add = cur + count <= reqCount ? count : reqCount - cur;
            p.questLogItemCount[slot][i] = cur + add;
            added[0] = add;
            return i;
        }
        return -1;
    }
}
