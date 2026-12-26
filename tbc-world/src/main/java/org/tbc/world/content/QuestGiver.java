package org.tbc.world.content;

import static org.tbc.world.content.Content.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.WorldSession;

/**
 * Quest giver: CMSG_QUESTGIVER_* dialog, quest log slots, objective credit and rewards
 * (CMaNGOS QuestHandler.cpp / Player.cpp quest methods). Split out of Content; Content is the facade.
 */
final class QuestGiver {

    private final ObjectMgr mgr;

    QuestGiver(ObjectMgr mgr) {
        this.mgr = mgr;
    }
    public void queryQuest(Player p, GameMap map, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        if (in.remaining() < 12) {
            return;
        }
        long guid = in.getU64();
        int questId = in.getU32();
        long giverGuid = resolveQuestGiverGuid(p, map, guid, questId, true);
        if (giverGuid == 0) {
            return;
        }
        QuestTemplate q = mgr.quest(questId);
        if (q == null) {
            return;
        }
        send.accept(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, encodeDetails(giverGuid, q));
    }

    /** HandleQuestgiverRequestRewardOpcode → PlayerMenu::SendQuestGiverOfferReward. */
    public void requestReward(Player p, GameMap map, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        if (in.remaining() < 12) {
            return;
        }
        long guid = in.getU64();
        int questId = in.getU32();
        long giverGuid = resolveQuestGiverGuid(p, map, guid, questId, false);
        if (giverGuid == 0) {
            return;
        }
        int slot = slotOf(p, questId);
        if (slot < 0) {
            return;
        }
        QuestTemplate q = mgr.quest(questId);
        if (q == null || !readyToTurnIn(p, slot, q)) {
            return;
        }
        send.accept(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD, encodeOfferReward(giverGuid, q));
    }

    /**
     * CMSG_QUESTGIVER_STATUS_QUERY. GossipDef.cpp SendQuestGiverStatus; QuestHandler.cpp getDialogStatus.
     * Missing questgiver: no packet. Found: raw guid + uint8 status.
     */
    public void questGiverStatusQuery(Player p, GameMap map, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature c = creature(map, guid);
        if (c == null) {
            GameObject go = map.gameObjects.get(guid);
            if (go == null) {
                return;
            }
            sendQuestGiverStatus(p, go.guid, goDialogStatus(p, go.entry), send);
            return;
        }
        sendQuestGiverStatus(p, c, send);
    }

    /** GossipDef.cpp SendQuestGiverStatus. Visible questgivers, not only those inside interact range. */
    public void sendQuestGiverStatus(Player p, Creature c, BiConsumer<Integer, byte[]> send) {
        WowBuffer out = new WowBuffer(9);
        out.putU64(c.guid);
        out.putU8(dialogStatus(p, c));
        send.accept(Opcodes.SMSG_QUESTGIVER_STATUS, out.array());
    }

    private void sendQuestGiverStatus(Player p, long guid, int status, BiConsumer<Integer, byte[]> send) {
        WowBuffer out = new WowBuffer(9);
        out.putU64(guid);
        out.putU8(status);
        send.accept(Opcodes.SMSG_QUESTGIVER_STATUS, out.array());
    }

    /**
     * CMSG_QUESTGIVER_STATUS_MULTIPLE_QUERY. Player.cpp SendQuestGiverStatusMultiple:
     * questgivers inside visibility, plus any questgiver the client already has
     * ({@code m_clientGUIDs} / session seen). Creatures with {@code UNIT_NPC_FLAG_QUESTGIVER}
     * and gameobjects with {@code GAMEOBJECT_TYPE_QUESTGIVER}. Raw guid + uint8 status;
     * count prefix. Recv ignored.
     */
    public void questGiverStatusMultiple(Player p, GameMap map, BiConsumer<Integer, byte[]> send) {
        Map<Long, Integer> found = new LinkedHashMap<>();
        for (Creature c : map.nearbyCreatures(p, GameMap.VISIBILITY)) {
            if ((c.npcFlags & UNIT_NPC_FLAG_QUESTGIVER) != 0) {
                found.put(c.guid, dialogStatus(p, c));
            }
        }
        for (GameObject go : map.gameObjects.values()) {
            if (go.type == GameObject.TYPE_QUESTGIVER && p.distance2d(go) <= GameMap.VISIBILITY) {
                found.putIfAbsent(go.guid, goDialogStatus(p, go.entry));
            }
        }
        if (p.session != null) {
            for (long guid : p.session.seenGuids()) {
                if (found.containsKey(guid)) {
                    continue;
                }
                Creature c = creature(map, guid);
                if (c != null && (c.npcFlags & UNIT_NPC_FLAG_QUESTGIVER) != 0) {
                    found.put(c.guid, dialogStatus(p, c));
                    continue;
                }
                GameObject go = map.gameObjects.get(guid);
                if (go != null && go.type == GameObject.TYPE_QUESTGIVER) {
                    found.put(go.guid, goDialogStatus(p, go.entry));
                }
            }
        }
        WowBuffer out = new WowBuffer(4 + found.size() * 9);
        out.putU32(found.size());
        for (Map.Entry<Long, Integer> e : found.entrySet()) {
            out.putU64(e.getKey());
            out.putU8(e.getValue());
        }
        send.accept(Opcodes.SMSG_QUESTGIVER_STATUS_MULTIPLE, out.array());
    }

    /**
     * QuestHandler.cpp getDialogStatus. Higher QuestDef.h value wins
     * (reward 8, available 6, incomplete 3).
     */
    int dialogStatus(Player p, Creature c) {
        int best = DIALOG_STATUS_NONE;
        best = raiseStatus(p, c.entry, mgr.questInvolved.get(c.entry), true, best);
        best = raiseStatus(p, c.entry, mgr.questGivers.get(c.entry), false, best);
        return best;
    }

    private int goDialogStatus(Player p, int entry) {
        int best = DIALOG_STATUS_NONE;
        best = raiseStatus(p, entry, mgr.goQuestInvolved.get(entry), true, best);
        best = raiseStatus(p, entry, mgr.goQuestGivers.get(entry), false, best);
        return best;
    }

    private int raiseStatus(Player p, int entry, List<Integer> quests, boolean involved, int best) {
        if (quests == null) {
            return best;
        }
        for (int questId : quests) {
            int status = relationStatus(p, entry, questId, involved);
            if (status > best) {
                best = status;
            }
        }
        return best;
    }

    private int relationStatus(Player p, int entry, int questId, boolean involved) {
        QuestTemplate q = mgr.quest(questId);
        if (q == null) {
            return DIALOG_STATUS_NONE;
        }
        int slot = slotOf(p, questId);
        if (slot >= 0) {
            if (readyToTurnIn(p, slot, q)) {
                return involved ? DIALOG_STATUS_REWARD : DIALOG_STATUS_NONE;
            }
            return DIALOG_STATUS_INCOMPLETE;
        }
        if (!involved && canTake(p, q)) {
            return DIALOG_STATUS_AVAILABLE;
        }
        return DIALOG_STATUS_NONE;
    }

    /** Player::CanTakeQuest for race, previous quest, and already rewarded. Level does not gate. */
    boolean canTake(Player p, QuestTemplate q) {
        return canTake(p, q, true);
    }

    /**
     * Companion copy and share skip the race mask. The owner already qualified, and the
     * companion is doing that quest with them.
     */
    private boolean canTake(Player p, QuestTemplate q, boolean enforceRace) {
        if (p.rewardedQuests.contains(q.id())) {
            return false;
        }
        if (enforceRace && !raceMatches(p, q.requiredRaces())
                && !org.tbc.world.CrossFaction.allowsOtherTeamQuest(p, q.requiredRaces())) {
            return false;
        }
        if (!repAndDailyAllow(p, q)) {
            return false;
        }
        if (org.tbc.world.classless.HeroClassUnlock.isHeroOnly(q.id())
                && !org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            return false;
        }
        return prevSatisfied(p, q.prevQuestId());
    }

    private boolean repAndDailyAllow(Player p, QuestTemplate q) {
        QuestExtras extra = mgr.questExtras.get(q.id());
        if (extra != null && extra.isDaily() && p.dailyQuestDone.contains(q.id())) {
            return false;
        }
        if (extra != null && extra.reqRepFaction() > 0 && p.reputationStanding(extra.reqRepFaction()) < extra.reqRepValue()) {
            return false;
        }
        return ReputationGains.mayTake(p, q.id());
    }

    static boolean raceMatches(Player p, int requiredRaces) {
        if (requiredRaces == 0) {
            return true;
        }
        int bit = p.race <= 0 ? 0 : 1 << (p.race - 1);
        return (requiredRaces & bit) != 0;
    }

    static boolean prevSatisfied(Player p, int prevQuestId) {
        if (prevQuestId == 0) {
            return true;
        }
        if (prevQuestId > 0) {
            return p.rewardedQuests.contains(prevQuestId);
        }
        return slotOf(p, -prevQuestId) >= 0;
    }

    /**
     * CMaNGOS getDialogStatus uses QUEST_STATUS_COMPLETE, not a live objective recount.
     * Spell/event complete can set the log bit before counters catch up.
     */
    boolean readyToTurnIn(Player p, int slot, QuestTemplate q) {
        return p.questLogState[slot] == QUEST_STATE_COMPLETE || objectivesMet(p, slot, q);
    }

    /** Player::CompleteQuest — log bit, QUESTUPDATE_COMPLETE, refresh nearby ? / !. */
    private void markQuestObjectivesComplete(Player p, GameMap map, int slot, int questId,
                                             BiConsumer<Integer, byte[]> send) {
        p.questLogState[slot] = QUEST_STATE_COMPLETE;
        writeLogField(p, slot);
        send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
        sendLogUpdate(p, slot, send);
        if (map != null) {
            questGiverStatusMultiple(p, map, send);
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
            if (q.reqItemCount(i) > 0) {
                if (q.reqItemId(i) > 0) {
                    if (p.questLogItemCount[slot][i] < q.reqItemCount(i)) {
                        return false;
                    }
                }
            }
        }
        CreatureHitObjective hits = mgr.questCreatureHits.get(q.id());
        if (hits != null && p.questLogCounts[slot][1] < hits.count()) {
            return false;
        }
        EmoteNearNpcObjective emote = mgr.questEmoteNearNpc.get(q.id());
        if (emote != null && p.questLogCounts[slot][org.tbc.world.classless.HeroClassUnlock.RALLY_ROAR_COUNT_SLOT] < 1) {
            return false;
        }
        if (!ReputationGains.reached(p, q.id())) {
            return false;
        }
        QuestExtras extra = mgr.questExtras.get(q.id());
        if (extra == null) {
            return true;
        }
        boolean event = extra.reqSpell1() > 0 || extra.exploreOrEvent() || q.type() == QUEST_TYPE_ESCORT;
        if (!event) {
            return true;
        }
        return p.questLogCounts[slot][0] >= 1;
    }

    public void acceptQuest(Player p, GameMap map, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        acceptQuest(p, map, in, () -> 0L, send, player -> { });
    }

    public void acceptQuest(Player p, GameMap map, WowBuffer in, LongSupplier nextItemGuid,
                            BiConsumer<Integer, byte[]> send) {
        acceptQuest(p, map, in, nextItemGuid, send, player -> { });
    }

    public void acceptQuest(Player p, GameMap map, WowBuffer in, LongSupplier nextItemGuid,
                            BiConsumer<Integer, byte[]> send, Consumer<Player> persist) {
        if (in.remaining() < 12) {
            return;
        }
        long guid = in.getU64();
        int questId = in.getU32();
        Creature c = creature(map, guid);
        GameObject go = null;
        int giverEntry;
        if (c != null) {
            if (outOfRange(p, c) || !gives(c.entry, questId)) {
                return;
            }
            giverEntry = c.entry;
        } else {
            go = map.gameObjects.get(guid);
            if (go == null || p.distance2d(go) > INTERACT_RANGE || !goGives(go.entry, questId)) {
                return;
            }
            giverEntry = go.entry;
        }
        QuestTemplate taken = mgr.quest(questId);
        if (taken == null || !repAndDailyAllow(p, taken)) {
            return;
        }
        if (org.tbc.world.classless.HeroClassUnlock.isHeroOnly(questId)
                && !org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            return;
        }
        if (!prevSatisfied(p, taken.prevQuestId())) {
            return;
        }
        if (slotOf(p, questId) >= 0) {
            return;
        }
        int slot = freeSlot(p);
        if (slot < 0) {
            send.accept(Opcodes.SMSG_QUESTLOG_FULL, new byte[0]);
            return;
        }
        int need = sourceItemsToGive(p, taken);
        if (need > 0 && !ItemStore.hasRoomForNewItem(p, mgr.items, taken.srcItemId(), need)) {
            send.accept(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE, encodeEquipErr(50));
            return;
        }
        if (c != null && taken.type() == QUEST_TYPE_ESCORT) {
            c.followTarget = p.guid;
        }
        addAcceptedQuest(p, taken, nextItemGuid, send);
        send.accept(Opcodes.SMSG_GOSSIP_COMPLETE, new byte[0]);
        if (objectivesMet(p, slot, taken)) {
            markQuestObjectivesComplete(p, map, slot, questId, send);
        } else if (c != null) {
            sendQuestGiverStatus(p, c, send);
        } else {
            sendQuestGiverStatus(p, go.guid, goDialogStatus(p, giverEntry), send);
        }
        copyOwnerQuests(p, nextItemGuid, send, persist);
    }

    /** QuestDef.h QUEST_PARTY_MSG_ACCEPT. Owner cannot share: {@link #SHARE_SKIP}. */
    public static final int SHARE_SKIP = -1;
    public static final int PARTY_MSG_CANT_TAKE = 1;
    public static final int PARTY_MSG_ACCEPT = 2;
    public static final int PARTY_MSG_TOO_FAR = 4;
    public static final int PARTY_MSG_LOG_FULL = 6;
    public static final int PARTY_MSG_HAVE_QUEST = 7;
    public static final int PARTY_MSG_FINISH_QUEST = 8;
    /** HandlePushQuestToParty distance check. */
    public static final float SHARE_RANGE = 10f;

    /**
     * HandlePushQuestToParty + PlayerbotAI::AcceptQuest for one companion snapshot.
     * Writes the log when the companion may take the quest. No quest-details packet.
     */
    public int shareWithCompanion(Player owner, Player dest, Creature body, int questId,
                                  LongSupplier nextItemGuid) {
        if (!canShare(owner, questId)) {
            return SHARE_SKIP;
        }
        if (body == null || shareDistance(owner, body) > SHARE_RANGE) {
            return PARTY_MSG_TOO_FAR;
        }
        int existing = slotOf(dest, questId);
        if (existing >= 0) {
            if (dest.questLogState[existing] == QUEST_STATE_COMPLETE) {
                return PARTY_MSG_FINISH_QUEST;
            }
            return PARTY_MSG_HAVE_QUEST;
        }
        QuestTemplate taken = mgr.quest(questId);
        if (taken == null || !canTake(dest, taken, false)) {
            return PARTY_MSG_CANT_TAKE;
        }
        if (freeSlot(dest) < 0) {
            return PARTY_MSG_LOG_FULL;
        }
        int give = sourceItemsToGive(dest, taken);
        if (give > 0 && !ItemStore.hasRoomForNewItem(dest, mgr.items, taken.srcItemId(), give)) {
            return PARTY_MSG_CANT_TAKE;
        }
        BiConsumer<Integer, byte[]> quiet = (op, bytes) -> { };
        addAcceptedQuest(dest, taken, nextItemGuid, quiet);
        int slot = slotOf(dest, questId);
        if (objectivesMet(dest, slot, taken)) {
            markQuestObjectivesComplete(dest, null, slot, questId, quiet);
        }
        return PARTY_MSG_ACCEPT;
    }

    /** Player::CanShareQuest — current log entry and QUEST_FLAGS_SHARABLE. */
    private boolean canShare(Player owner, int questId) {
        if (slotOf(owner, questId) < 0) {
            return false;
        }
        QuestExtras extra = mgr.questExtras.get(questId);
        return extra != null && (extra.questFlags() & QuestExtras.SHARABLE) != 0;
    }

    private static float shareDistance(Player owner, Creature body) {
        float dx = body.x - owner.x;
        float dy = body.y - owner.y;
        float dz = body.z - owner.z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Each summoned companion takes the owner's open quests. Race does not block a companion. */
    void copyOwnerQuests(Player owner, LongSupplier nextItemGuid, BiConsumer<Integer, byte[]> send,
                         Consumer<Player> persist) {
        for (int id : owner.questLogId) {
            if (id <= 0) {
                continue;
            }
            QuestTemplate q = mgr.quest(id);
            if (q == null) {
                continue;
            }
            copyAcceptedQuest(owner, q, nextItemGuid, send, persist, true);
        }
    }

    private void copyAcceptedQuest(Player owner, QuestTemplate taken, LongSupplier nextItemGuid,
                                   BiConsumer<Integer, byte[]> send, Consumer<Player> persist, boolean announce) {
        BiConsumer<Integer, byte[]> quiet = (op, bytes) -> { };
        for (Companion c : owner.companions) {
            if (c == null) {
                continue;
            }
            Player snap = c.snapshot();
            int ownerSlot = slotOf(owner, taken.id());
            int existing = slotOf(snap, taken.id());
            if (existing >= 0) {
                if (ownerSlot >= 0) {
                    copyQuestProgress(owner, ownerSlot, snap, existing);
                    persist.accept(snap);
                }
                continue;
            }
            if (!canTake(snap, taken, false) || freeSlot(snap) < 0) {
                continue;
            }
            int give = sourceItemsToGive(snap, taken);
            if (give > 0 && !ItemStore.hasRoomForNewItem(snap, mgr.items, taken.srcItemId(), give)) {
                continue;
            }
            addAcceptedQuest(snap, taken, nextItemGuid, quiet);
            int slot = slotOf(snap, taken.id());
            if (ownerSlot >= 0) {
                copyQuestProgress(owner, ownerSlot, snap, slot);
            }
            if (objectivesMet(snap, slot, taken)) {
                markQuestObjectivesComplete(snap, null, slot, taken.id(), quiet);
            }
            if (announce) {
                send.accept(Opcodes.SMSG_MESSAGECHAT, WorldSession.chatPacket(
                        0, 0, 0, 0, snap.name + " accepts " + taken.title() + ".", 0));
            }
            persist.accept(snap);
        }
    }

    private void abandonCompanions(Player owner, int questId, QuestTemplate abandoned,
                                   BiConsumer<Integer, byte[]> send, Consumer<Player> persist) {
        BiConsumer<Integer, byte[]> quiet = (op, bytes) -> { };
        for (Companion c : owner.companions) {
            if (c == null) {
                continue;
            }
            Player snap = c.snapshot();
            int slot = slotOf(snap, questId);
            if (slot < 0) {
                continue;
            }
            clearQuestSlot(snap, slot);
            writeLogField(snap, slot);
            if (abandoned != null && abandoned.sourceItemCount() > 0) {
                destroyItemCount(snap, abandoned.srcItemId(), abandoned.sourceItemCount(), quiet);
            }
            if (abandoned != null) {
                send.accept(Opcodes.SMSG_MESSAGECHAT, WorldSession.chatPacket(
                        0, 0, 0, 0, snap.name + " abandons " + abandoned.title() + ".", 0));
            }
            persist.accept(snap);
        }
    }

    /**
     * Choice reward the companion can use. Highest item level, then quality, then sell price.
     * {@code -1} means none fit, so the quest money is the reward.
     */
    private int rewardChoice(Player p, QuestTemplate q) {
        int best = -1;
        long bestScore = Long.MIN_VALUE;
        for (int i = 0; i < 2; i++) {
            int itemId = q.rewChoiceItemId(i);
            if (itemId <= 0) {
                continue;
            }
            ItemTemplate t = mgr.item(itemId);
            if (!rewardFits(p, t)) {
                continue;
            }
            long score = rewardScore(t);
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    private static boolean rewardFits(Player p, ItemTemplate t) {
        if (t == null || !maskAllows(t.allowableClass, p.clazz) || !maskAllows(t.allowableRace, p.race)) {
            return false;
        }
        if (t.itemClass == Player.ITEM_CLASS_WEAPON && p.weaponProficiency() != 0
                && (p.weaponProficiency() & (1 << t.subClass)) == 0) {
            return false;
        }
        if (t.itemClass == Player.ITEM_CLASS_ARMOR && t.subClass != 0 && p.armorProficiency() != 0
                && (p.armorProficiency() & (1 << t.subClass)) == 0) {
            return false;
        }
        return true;
    }

    private static boolean maskAllows(int mask, int index) {
        return mask == -1 || (mask & (1 << (index - 1))) != 0;
    }

    private static long rewardScore(ItemTemplate t) {
        return t.itemLevel * 1_000_000L + t.quality * 10_000L + t.sellPrice;
    }

    /** Player::AddQuest log write plus source items. Caller already checked the slot and bags. */
    private void addAcceptedQuest(Player p, QuestTemplate taken, LongSupplier nextItemGuid,
                                  BiConsumer<Integer, byte[]> send) {
        int slot = freeSlot(p);
        clearQuestSlot(p, slot);
        p.questLogId[slot] = taken.id();
        ReputationGains.taken(p, taken.id(), send);
        QuestExtras extra = mgr.questExtras.get(taken.id());
        if (extra != null && extra.limitSeconds() > 0) {
            p.questExpiry[slot] = System.currentTimeMillis() + extra.limitSeconds() * 1000L;
        }
        int need = sourceItemsToGive(p, taken);
        if (need > 0) {
            storeRewardItem(p, taken.srcItemId(), need, nextItemGuid, send);
            int[] added = new int[1];
            int objective = creditItem(p, slot, taken, taken.srcItemId(), need, added);
            if (objective >= 0) {
                WowBuffer pkt = new WowBuffer(8);
                pkt.putU32(taken.reqItemId(objective));
                pkt.putU32(added[0]);
                send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_ITEM, pkt.array());
            }
        }
        adjustQuestReqItemCount(p, slot, taken);
        writeLogField(p, slot);
        sendLogUpdate(p, slot, send);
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

    private void adjustQuestReqItemCount(Player p, int slot, QuestTemplate q) {
        for (int i = 0; i < 4; i++) {
            int reqId = q.reqItemId(i);
            int reqCount = q.reqItemCount(i);
            if (reqId <= 0 || reqCount <= 0) {
                continue;
            }
            int held = hasCompanion(p) ? groupItemCount(p, reqId) : itemCount(p, reqId);
            int has = Math.min(held, reqCount);
            if (hasCompanion(p)) {
                if (p.questLogItemCount[slot][i] != has) {
                    p.questLogItemCount[slot][i] = has;
                }
            } else if (has > p.questLogItemCount[slot][i]) {
                p.questLogItemCount[slot][i] = has;
            }
        }
    }

    private static boolean hasCompanion(Player p) {
        for (Companion c : p.companions) {
            if (c != null) {
                return true;
            }
        }
        return false;
    }

    /** Owner bags plus every summoned companion. Item objectives use this sum. */
    private static int groupItemCount(Player owner, int entry) {
        int has = itemCount(owner, entry);
        for (Companion c : owner.companions) {
            if (c != null) {
                has += itemCount(c.snapshot(), entry);
            }
        }
        return has;
    }

    /**
     * Take the required count once, starting with the owner, then companions.
     * A companion who holds 2 of 8 loses those 2, not another full 8.
     */
    private void consumeSharedQuestItems(Player owner, QuestTemplate q, BiConsumer<Integer, byte[]> send) {
        BiConsumer<Integer, byte[]> quiet = (op, bytes) -> { };
        for (int i = 0; i < 4; i++) {
            int reqId = q.reqItemId(i);
            int left = q.reqItemCount(i);
            if (reqId <= 0) {
                continue;
            }
            left = destroyUpTo(owner, reqId, left, send);
            for (Companion c : owner.companions) {
                if (c == null || left <= 0) {
                    continue;
                }
                left = destroyUpTo(c.snapshot(), reqId, left, quiet);
            }
        }
    }

    private int destroyUpTo(Player p, int itemId, int count, BiConsumer<Integer, byte[]> send) {
        int before = itemCount(p, itemId);
        destroyItemCount(p, itemId, count, send);
        int removed = Math.max(0, before - itemCount(p, itemId));
        return count - removed;
    }

    private void refreshSharedItemObjectives(Player p, GameMap map, BiConsumer<Integer, byte[]> send) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0) {
                continue;
            }
            QuestTemplate q = mgr.quest(questId);
            if (q == null) {
                continue;
            }
            int[] before = p.questLogItemCount[slot].clone();
            adjustQuestReqItemCount(p, slot, q);
            if (p.questLogState[slot] == QUEST_STATE_FAIL) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                int delta = p.questLogItemCount[slot][i] - before[i];
                if (delta > 0) {
                    WowBuffer pkt = new WowBuffer(8);
                    pkt.putU32(q.reqItemId(i));
                    pkt.putU32(delta);
                    send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_ITEM, pkt.array());
                }
            }
            boolean wasComplete = p.questLogState[slot] == QUEST_STATE_COMPLETE;
            if (objectivesMet(p, slot, q)) {
                p.questLogState[slot] = QUEST_STATE_COMPLETE;
            }
            writeLogField(p, slot);
            if (!wasComplete && p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
                sendLogUpdate(p, slot, send);
                questGiverStatusMultiple(p, map, send);
            }
        }
    }

    private static int itemCount(Player p, int entry) {
        int has = 0;
        for (Item it : p.items.values()) {
            if (it != null && it.entry == entry && it.count > 0) {
                has += it.count;
            }
        }
        return has;
    }

    /** Player::CanGiveQuestSourceItemIfNeed — only the shortfall is created. */
    private static int sourceItemsToGive(Player p, QuestTemplate q) {
        int count = q.sourceItemCount();
        if (count <= 0) {
            return 0;
        }
        int has = 0;
        for (Item it : p.items.values()) {
            if (it.entry == q.srcItemId()) {
                has += it.count;
            }
        }
        return Math.max(0, count - has);
    }

    /** HandleQuestLogRemoveQuest → SetQuestSlot(slot, 0). */
    public void removeQuest(Player p, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        removeQuest(p, in, send, player -> { });
    }

    public void removeQuest(Player p, WowBuffer in, BiConsumer<Integer, byte[]> send, Consumer<Player> persist) {
        if (in.remaining() < 1) {
            return;
        }
        int slot = in.getU8();
        if (slot >= MAX_QUEST_LOG_SIZE) {
            return;
        }
        int questId = p.questLogId[slot];
        QuestTemplate abandoned = mgr.quest(questId);
        clearQuestSlot(p, slot);
        writeLogField(p, slot);
        int base = UpdateFields.PLAYER_QUEST_LOG_1_1 + slot * 4;
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, base, base + 1, base + 2));
        send.accept(upd.opcode(), upd.payload());
        if (abandoned != null && abandoned.sourceItemCount() > 0) {
            destroyItemCount(p, abandoned.srcItemId(), abandoned.sourceItemCount(), send);
        }
        if (questId > 0) {
            abandonCompanions(p, questId, abandoned, send, persist);
        }
    }

    public void completeQuest(Player p, GameMap map, WowBuffer in, LongSupplier nextItemGuid,
                              BiConsumer<Integer, byte[]> send) {
        completeQuest(p, map, in, nextItemGuid, send, player -> { });
    }

    public void completeQuest(Player p, GameMap map, WowBuffer in, LongSupplier nextItemGuid,
                              BiConsumer<Integer, byte[]> send, Consumer<Player> persist) {
        if (in.remaining() < 12) {
            return;
        }
        long guid = in.getU64();
        int questId = in.getU32();
        int reward = 0;
        if (in.remaining() >= 4) {
            reward = in.getU32();
        }
        if (reward >= QUEST_REWARD_CHOICES_COUNT) {
            return;
        }
        if (resolveQuestGiverGuid(p, map, guid, questId, false) == 0) {
            return;
        }
        int slot = slotOf(p, questId);
        if (slot < 0) {
            return;
        }
        QuestTemplate q = mgr.quest(questId);
        if (q == null || p.questLogState[slot] == QUEST_STATE_FAIL) {
            return;
        }
        if (hasCompanion(p)) {
            adjustQuestReqItemCount(p, slot, q);
            if (objectivesMet(p, slot, q)) {
                p.questLogState[slot] = QUEST_STATE_COMPLETE;
            }
        }
        if (!readyToTurnIn(p, slot, q)) {
            return;
        }
        if (org.tbc.world.classless.HeroClassUnlock.isHeroOnly(questId) && !p.alive()) {
            return;
        }
        int[] granted = rewardTurnIn(p, slot, q, reward, nextItemGuid, send, true);
        send.accept(Opcodes.SMSG_QUESTGIVER_QUEST_COMPLETE, encodeQuestComplete(q, granted[0], granted[1], 0));
        questGiverStatusMultiple(p, map, send);
        copyAcceptedQuest(p, q, nextItemGuid, send, persist, false);
        rewardSharedCompanions(p, q, nextItemGuid, send, persist);
    }

    /**
     * Owner turn-in also finishes the quest on each companion who accepted it.
     * Companion objectives are not required.
     */
    private void rewardSharedCompanions(Player owner, QuestTemplate q, LongSupplier nextItemGuid,
                                        BiConsumer<Integer, byte[]> ownerSend, Consumer<Player> persist) {
        BiConsumer<Integer, byte[]> quiet = (op, bytes) -> { };
        for (Companion c : owner.companions) {
            if (c == null) {
                continue;
            }
            Player snap = c.snapshot();
            int slot = slotOf(snap, q.id());
            if (slot < 0) {
                continue;
            }
            rewardTurnIn(snap, slot, q, rewardChoice(snap, q), nextItemGuid, quiet, false);
            ownerSend.accept(Opcodes.SMSG_MESSAGECHAT, WorldSession.chatPacket(
                    0, 0, 0, 0, snap.name + " completes " + q.title() + ".", 0));
            persist.accept(snap);
        }
    }

    /** Player::RewardQuest. Returns xp, then copper granted, for SMSG_QUESTGIVER_QUEST_COMPLETE. */
    private int[] rewardTurnIn(Player p, int slot, QuestTemplate q, int reward, LongSupplier nextItemGuid,
                               BiConsumer<Integer, byte[]> send, boolean takeItems) {
        int questId = q.id();
        if (takeItems) {
            if (hasCompanion(p)) {
                consumeSharedQuestItems(p, q, send);
            } else {
                for (int i = 0; i < 4; i++) {
                    int reqId = q.reqItemId(i);
                    if (reqId > 0) {
                        destroyItemCount(p, reqId, q.reqItemCount(i), send);
                    }
                }
            }
        }
        p.questLogState[slot] = QUEST_STATE_COMPLETE;
        send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
        int xp;
        int money = q.rewMoney();
        int shown = shownQuestLevel(q);
        if (p.level < Player.MAX_LEVEL) {
            xp = QuestXp.xpValue(p.level, shown, q.rewMoneyMaxLevel());
            int[] changed = p.giveXp(xp, null);
            if (changed.length > 0) {
                var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, changed));
                send.accept(upd.opcode(), upd.payload());
            }
        } else {
            xp = 0;
            money += QuestXp.moneyAtCap(p.level, shown, q.rewMoneyMaxLevel());
        }
        p.setMoney(p.money + money);
        var purse = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        send.accept(purse.opcode(), purse.payload());
        storeRewardItem(p, q.rewItemId1(), q.rewItemCount1(), nextItemGuid, send);
        storeRewardItem(p, q.rewChoiceItemId(reward), q.rewChoiceItemCount(reward), nextItemGuid, send);
        p.rewardedQuests.add(questId);
        int rewSpell = mgr.questRewSpell.getOrDefault(questId, 0);
        learnQuestRewardSpell(p, rewSpell, send);
        if (questId == org.tbc.world.classless.HeroClassUnlock.QUEST_HEROS_FIRST_LESSON) {
            learnQuestRewardSpell(p, org.tbc.world.spell.SpellEngine.SPELL_BATTLE_STANCE, send);
        }
        QuestExtras extra = mgr.questExtras.get(questId);
        ReputationGains.quest(p, questId, extra, send);
        org.tbc.world.CrossFaction.penalizeHarm(p, q, mgr, send);
        if (extra != null && extra.isDaily()) {
            p.dailyQuestDone.add(questId);
        }
        clearQuestSlot(p, slot);
        writeLogField(p, slot);
        sendLogUpdate(p, slot, send);
        reputationCheck(p, send);
        return new int[] { xp, money };
    }

    private static void learnQuestRewardSpell(Player p, int spellId, BiConsumer<Integer, byte[]> send) {
        if (spellId <= 0 || p.spells.contains(spellId)) {
            return;
        }
        p.spells.add(spellId);
        WowBuffer learned = new WowBuffer(4);
        learned.putU32(spellId);
        send.accept(Opcodes.SMSG_LEARNED_SPELL, learned.array());
    }

    private void storeRewardItem(Player p, int itemId, int count, LongSupplier nextItemGuid,
                                 BiConsumer<Integer, byte[]> send) {
        if (itemId <= 0 || count <= 0) {
            return;
        }
        long firstGuid = nextItemGuid.getAsLong();
        if (firstGuid == 0) {
            return;
        }
        List<StoredItem> stored = mgr.storeNewItem(p, itemId, count, new LongSupplier() {
            private boolean first = true;

            @Override
            public long getAsLong() {
                if (first) {
                    first = false;
                    return firstGuid;
                }
                return nextItemGuid.getAsLong();
            }
        });
        if (stored.isEmpty()) {
            return;
        }
        p.dirty = true;
        for (StoredItem s : stored) {
            if (s.created()) {
                StoredItemAnnounce.send(p, s.item(), send);
            } else {
                var stack = UpdateBuilder.maybeCompress(
                        UpdateBuilder.valuesItem(s.item(), UpdateFields.ITEM_FIELD_STACK_COUNT));
                send.accept(stack.opcode(), stack.payload());
            }
        }
        send.accept(Opcodes.SMSG_ITEM_PUSH_RESULT, encodePush(p, stored.get(0).item(), count));
    }

    /**
     * Player::DestroyItemCount(entry, count, update=true). Walks backpack stacks matching
     * {@code itemId}, reducing or removing until {@code count} is consumed.
     */
    public void destroyItemCount(Player p, int itemId, int count, BiConsumer<Integer, byte[]> send) {
        if (itemId <= 0 || count <= 0) {
            return;
        }
        int left = count;
        List<Item> stacks = new ArrayList<>();
        for (Item it : p.items.values()) {
            if (it.entry == itemId && it.bag == 0) {
                stacks.add(it);
            }
        }
        for (Item it : stacks) {
            if (left <= 0) {
                break;
            }
            if (it.count <= left) {
                left -= it.count;
                p.items.remove(Guid.low(it.guid));
                int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2;
                p.setGuid(field, 0);
                p.dirty = true;
                var inv = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
                send.accept(inv.opcode(), inv.payload());
                WowBuffer destroy = new WowBuffer(8);
                destroy.putU64(UpdateBuilder.itemGuid(it));
                send.accept(Opcodes.SMSG_DESTROY_OBJECT, destroy.array());
            } else {
                it.count -= left;
                left = 0;
                p.dirty = true;
                var stack = UpdateBuilder.maybeCompress(
                        UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_STACK_COUNT));
                send.accept(stack.opcode(), stack.payload());
            }
        }
    }

    boolean goGives(int entry, int questId) {
        List<Integer> list = mgr.goQuestGivers.get(entry);
        return list != null && list.contains(questId);
    }

    boolean goInvolves(int entry, int questId) {
        List<Integer> list = mgr.goQuestInvolved.get(entry);
        return list != null && list.contains(questId);
    }

    /** Creature or game-object questgiver in range; {@code offer} allows giver or involved. */
    private long resolveQuestGiverGuid(Player p, GameMap map, long guid, int questId, boolean offer) {
        Creature c = creature(map, guid);
        if (c != null) {
            if (outOfRange(p, c) || !questNpcRelated(c.entry, questId, offer, false)) {
                return 0;
            }
            return c.guid;
        }
        GameObject go = map.gameObjects.get(guid);
        if (go != null) {
            if (p.distance2d(go) > INTERACT_RANGE || !questNpcRelated(go.entry, questId, offer, true)) {
                return 0;
            }
            return go.guid;
        }
        return itemQuestGiver(p, guid, questId, offer);
    }

    /** Item in the player's bags whose item_template.startquest is this quest. */
    private long itemQuestGiver(Player p, long guid, int questId, boolean offer) {
        if (!offer) {
            return 0;
        }
        int low = Guid.low(guid);
        Item held = null;
        for (Item it : p.items.values()) {
            if (it != null && (it.guid == guid || Guid.low(it.guid) == low)) {
                held = it;
                break;
            }
        }
        if (held == null) {
            return 0;
        }
        ItemTemplate proto = mgr.item(held.entry);
        if (proto == null || proto.startQuest != questId) {
            return 0;
        }
        return guid;
    }

    private boolean questNpcRelated(int entry, int questId, boolean offer, boolean gameObject) {
        if (gameObject) {
            if (offer && goGives(entry, questId)) {
                return true;
            }
            return goInvolves(entry, questId);
        }
        if (offer) {
            return offersOrInvolves(entry, questId);
        }
        return involves(entry, questId);
    }

    /** Using a questgiver object opens its quest. Using an objective object credits the negative id. */
    public boolean useGameObject(Player p, GameMap map, GameObject go, BiConsumer<Integer, byte[]> send) {
        if (go == null || p.distance2d(go) > INTERACT_RANGE) {
            return false;
        }
        boolean credited = creditGameObject(p, map, go, send);
        List<Integer> offered = mgr.goQuestGivers.get(go.entry);
        if (offered == null) {
            return credited;
        }
        for (int questId : offered) {
            QuestTemplate q = mgr.quest(questId);
            if (q != null && canTake(p, q)) {
                send.accept(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, encodeDetails(go.guid, q));
                return true;
            }
        }
        return credited;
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
        if (p.questLogCounts[slot][0] > 0) {
            return;
        }
        p.questLogCounts[slot][0] = 1;
        finishObjective(p, map, slot, q, q.id(), send);
    }

    public void spellCastCredit(Player p, GameMap map, int spellId, BiConsumer<Integer, byte[]> send) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                continue;
            }
            QuestExtras extra = mgr.questExtras.get(questId);
            if (extra == null || extra.reqSpell1() != spellId || p.questLogCounts[slot][0] > 0) {
                continue;
            }
            QuestTemplate q = mgr.quest(questId);
            if (q == null) {
                continue;
            }
            p.questLogCounts[slot][0] = 1;
            finishObjective(p, map, slot, q, spellId, send);
        }
    }

    public void tickEscort(Player p, GameMap map, BiConsumer<Integer, byte[]> send) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                continue;
            }
            QuestTemplate q = mgr.quest(questId);
            QuestExtras extra = mgr.questExtras.get(questId);
            if (q == null || q.type() != QUEST_TYPE_ESCORT || extra == null || p.questLogCounts[slot][0] > 0) {
                continue;
            }
            double dx = p.x - extra.pointX();
            double dy = p.y - extra.pointY();
            if (dx * dx + dy * dy > 25) {
                continue;
            }
            p.questLogCounts[slot][0] = 1;
            finishObjective(p, map, slot, q, questId, send);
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

    public void resetDailies(Player p) {
        for (int questId : p.dailyQuestDone) {
            p.rewardedQuests.remove(questId);
        }
        p.dailyQuestDone.clear();
    }

    private boolean creditGameObject(Player p, GameMap map, GameObject go, BiConsumer<Integer, byte[]> send) {
        boolean credited = false;
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == QUEST_STATE_COMPLETE) {
                continue;
            }
            QuestTemplate q = mgr.quest(questId);
            if (q == null) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                int req = q.reqCreatureOrGOId(i);
                if (req >= 0 || req != -go.entry) {
                    continue;
                }
                int have = p.questLogCounts[slot][i];
                int need = q.reqCreatureOrGOCount(i);
                if (have >= need) {
                    continue;
                }
                p.questLogCounts[slot][i] = have + 1;
                finishObjective(p, map, slot, q, req, send);
                credited = true;
            }
        }
        return credited;
    }

    void finishObjective(Player p, GameMap map, int slot, QuestTemplate q, int objectiveId,
                                 BiConsumer<Integer, byte[]> send) {
        WowBuffer add = new WowBuffer(24);
        add.putU32(q.id());
        add.putU32(objectiveId);
        add.putU32(p.questLogCounts[slot][0]);
        add.putU32(1);
        add.putU64(0);
        send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_KILL, add.array());
        writeLogField(p, slot);
        sendLogUpdate(p, slot, send);
        if (objectivesMet(p, slot, q)) {
            p.questLogState[slot] = QUEST_STATE_COMPLETE;
            writeLogField(p, slot);
            sendLogUpdate(p, slot, send);
            send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(q.id()));
            questGiverStatusMultiple(p, map, send);
        }
    }

    /** Log slot fields after a change of state. */
    void sendLogSlot(Player p, int slot, BiConsumer<Integer, byte[]> send) {
        writeLogField(p, slot);
        sendLogUpdate(p, slot, send);
    }

    boolean gives(int entry, int questId) {
        List<Integer> list = mgr.questGivers.get(entry);
        return list != null && list.contains(questId);
    }

    boolean involves(int entry, int questId) {
        List<Integer> list = mgr.questInvolved.get(entry);
        return list != null && list.contains(questId);
    }

    boolean offersOrInvolves(int entry, int questId) {
        return gives(entry, questId) || involves(entry, questId);
    }

    /**
     * Player.cpp KilledMonsterCredit / SendQuestUpdateAddCreatureOrGo.
     * Creature objective slots 1–4. Game-object objectives (negative ids) are later.
     */
    public void killedMonsterCredit(Player p, GameMap map, Creature victim, BiConsumer<Integer, byte[]> send) {
        if (victim == null) {
            return;
        }
        if (reputationCheck(p, send)) {
            questGiverStatusMultiple(p, map, send);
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
            int objective = creditCreature(p, slot, q, victim.entry);
            if (objective < 0) {
                continue;
            }
            int cur = p.questLogCounts[slot][objective];
            int reqCount = q.reqCreatureOrGOCount(objective);
            WowBuffer add = new WowBuffer(24);
            add.putU32(questId);
            add.putU32(q.reqCreatureOrGOId(objective));
            add.putU32(cur);
            add.putU32(reqCount);
            add.putU64(victim.guid);
            send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_KILL, add.array());
            writeLogField(p, slot);
            boolean done = objectivesMet(p, slot, q);
            if (done) {
                p.questLogState[slot] = QUEST_STATE_COMPLETE;
                writeLogField(p, slot);
                send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
            }
            sendLogUpdate(p, slot, send);
            if (done) {
                questGiverStatusMultiple(p, map, send);
            }
        }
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
            sendLogUpdate(p, slot, send);
            if (done) {
                questGiverStatusMultiple(p, map, send);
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
            int roarSlot = org.tbc.world.classless.HeroClassUnlock.RALLY_ROAR_COUNT_SLOT;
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
            sendLogUpdate(p, slot, send);
            if (done) {
                questGiverStatusMultiple(p, map, send);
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

    /** First matching creature slot that still needs a kill, or -1. */
    private static int creditCreature(Player p, int slot, QuestTemplate q, int entry) {
        for (int i = 0; i < 4; i++) {
            int reqId = q.reqCreatureOrGOId(i);
            int reqCount = q.reqCreatureOrGOCount(i);
            if (reqId <= 0 || reqId != entry) {
                continue;
            }
            int cur = p.questLogCounts[slot][i];
            if (cur >= reqCount) {
                continue;
            }
            p.questLogCounts[slot][i] = cur + 1;
            return i;
        }
        return -1;
    }

    /** Player::ReputationChanged: true when a quest that asks for a standing is done now. */
    private boolean reputationCheck(Player p, BiConsumer<Integer, byte[]> send) {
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
            sendLogUpdate(p, slot, send);
            done = true;
        }
        return done;
    }

    /**
     * Player.cpp ItemAddedQuestCheck / SendQuestUpdateAddItem.
     * Item objective slots 1–4. Packet is item u32 + added count u32 — not quest id.
     */
    public void itemAddedQuestCheck(Player p, GameMap map, int entry, int count, BiConsumer<Integer, byte[]> send) {
        if (hasCompanion(p)) {
            refreshSharedItemObjectives(p, map, send);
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
            int[] added = new int[1];
            int objective = creditItem(p, slot, q, entry, count, added);
            if (objective < 0) {
                continue;
            }
            WowBuffer pkt = new WowBuffer(8);
            pkt.putU32(q.reqItemId(objective));
            pkt.putU32(added[0]);
            send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_ITEM, pkt.array());
            if (objectivesMet(p, slot, q)) {
                p.questLogState[slot] = QUEST_STATE_COMPLETE;
                writeLogField(p, slot);
                send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
                sendLogUpdate(p, slot, send);
                questGiverStatusMultiple(p, map, send);
            }
        }
    }

    /** First matching item slot still short of its count, or -1. added[0] is the clamped amount. */
    private static int creditItem(Player p, int slot, QuestTemplate q, int entry, int count, int[] added) {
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

    static void clearQuestSlot(Player p, int slot) {
        p.questLogId[slot] = 0;
        p.questLogState[slot] = 0;
        p.questLogCounts[slot][0] = 0;
        p.questLogCounts[slot][1] = 0;
        p.questLogCounts[slot][2] = 0;
        p.questLogCounts[slot][3] = 0;
        p.questLogItemCount[slot][0] = 0;
        p.questLogItemCount[slot][1] = 0;
        p.questExpiry[slot] = 0;
        p.questLogItemCount[slot][2] = 0;
        p.questLogItemCount[slot][3] = 0;
    }

    private void sendLogUpdate(Player p, int slot, BiConsumer<Integer, byte[]> send) {
        int base = UpdateFields.PLAYER_QUEST_LOG_1_1 + slot * 4;
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, base, base + 1, base + 2));
        send.accept(upd.opcode(), upd.payload());
    }

    /** Mirror questLog* arrays into PLAYER_QUEST_LOG_* before create-self / VALUES. */
    public static void syncQuestLogFields(Player p) {
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            writeLogField(p, slot);
        }
    }

    static void writeLogField(Player p, int slot) {
        writeQuestLogFields(p, slot);
        mirrorQuestProgress(p, slot);
    }

    /** Packed PLAYER_QUEST_LOG fields. Does not touch companions. */
    private static void writeQuestLogFields(Player p, int slot) {
        int base = UpdateFields.PLAYER_QUEST_LOG_1_1 + slot * 4;
        p.setInt(base, p.questLogId[slot]);
        p.setInt(base + 1, p.questLogState[slot]);
        int packed = (p.questLogCounts[slot][0] & 0xFF)
                | ((p.questLogCounts[slot][1] & 0xFF) << 8)
                | ((p.questLogCounts[slot][2] & 0xFF) << 16)
                | ((p.questLogCounts[slot][3] & 0xFF) << 24);
        p.setInt(base + 2, packed);
        p.setInt(base + 3, 0);
    }

    /** The companion character's log slot keeps the owner's counts, items, and state. */
    private static void mirrorQuestProgress(Player owner, int slot) {
        int questId = owner.questLogId[slot];
        if (questId <= 0) {
            return;
        }
        for (Companion c : owner.companions) {
            if (c == null) {
                continue;
            }
            Player snap = c.snapshot();
            int dest = -1;
            for (int i = 0; i < snap.questLogId.length; i++) {
                if (snap.questLogId[i] == questId) {
                    dest = i;
                    break;
                }
            }
            if (dest < 0) {
                continue;
            }
            copyQuestProgress(owner, slot, snap, dest);
            owner.saveCompanionProgress(snap);
        }
    }

    private static void copyQuestProgress(Player from, int fromSlot, Player to, int toSlot) {
        to.questLogState[toSlot] = from.questLogState[fromSlot];
        to.questExpiry[toSlot] = from.questExpiry[fromSlot];
        System.arraycopy(from.questLogCounts[fromSlot], 0, to.questLogCounts[toSlot], 0, 4);
        System.arraycopy(from.questLogItemCount[fromSlot], 0, to.questLogItemCount[toSlot], 0, 4);
        writeQuestLogFields(to, toSlot);
    }

    byte[] encodeOfferReward(long guid, QuestTemplate q) {
        int choices = q.rewChoiceItemsCount();
        int items = q.rewItemsCount();
        WowBuffer b = new WowBuffer(64 + q.title().length() + choices * 12 + items * 12);
        b.putU64(guid);
        b.putU32(q.id());
        b.putCString(q.displayTitle());
        b.putCString("");
        b.putU32(1);
        b.putU32(0);
        b.putU32(0);
        b.putU32(choices);
        for (int i = 0; i < choices; i++) {
            int id = q.rewChoiceItemId(i);
            b.putU32(id);
            b.putU32(q.rewChoiceItemCount(i));
            b.putU32(displayId(id));
        }
        b.putU32(items);
        if (items > 0) {
            b.putU32(q.rewItemId1());
            b.putU32(q.rewItemCount1());
            b.putU32(displayId(q.rewItemId1()));
        }
        b.putU32(q.rewMoney());
        b.putU32(0);
        b.putU32(0x08);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        return b.array();
    }

    private int displayId(int itemId) {
        ItemTemplate t = mgr.item(itemId);
        return t == null ? 0 : t.displayId;
    }

    /** GossipDef.cpp writes GetQuestLevel. A stored 0 falls back to MinLevel. */
    static int shownQuestLevel(QuestTemplate q) {
        return q.questLevel() != 0 ? q.questLevel() : q.minLevel();
    }

    byte[] encodeDetails(long guid, QuestTemplate q) {
        int choices = q.rewChoiceItemsCount();
        int items = q.rewItemsCount();
        WowBuffer b = new WowBuffer(96 + choices * 12 + items * 12
                + q.title().length() + q.details().length() + q.objectives().length());
        b.putU64(guid);
        b.putU32(q.id());
        b.putCString(q.displayTitle());
        b.putCString(q.details());
        b.putCString(q.objectives());
        b.putU32(1);
        b.putU32(0);
        b.putU32(choices);
        for (int i = 0; i < choices; i++) {
            int id = q.rewChoiceItemId(i);
            b.putU32(id);
            b.putU32(q.rewChoiceItemCount(i));
            b.putU32(displayId(id));
        }
        b.putU32(items);
        for (int i = 0; i < items; i++) {
            b.putU32(q.rewItemId1());
            b.putU32(q.rewItemCount1());
            b.putU32(displayId(q.rewItemId1()));
        }
        b.putU32(q.rewMoney());
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        return b.array();
    }

    static byte[] encodeQuestComplete(QuestTemplate q, int xp, int money, int honor) {
        int items = q.rewItemId1() > 0 ? 1 : 0;
        WowBuffer b = new WowBuffer(24 + items * 8);
        b.putU32(q.id());
        b.putU32(0x03);
        b.putU32(xp);
        b.putU32(money);
        b.putU32(honor);
        b.putU32(items);
        if (items > 0) {
            b.putU32(q.rewItemId1());
            b.putU32(q.rewItemCount1());
        }
        return b.array();
    }
}
