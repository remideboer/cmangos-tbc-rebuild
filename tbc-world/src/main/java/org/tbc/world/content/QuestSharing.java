package org.tbc.world.content;

import static org.tbc.world.content.Content.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.WorldSession;

/**
 * Companions take part in the quests of their owner: they take what the owner takes, drop what the owner drops, and one
 * can be offered a quest (HandlePushQuestToParty).
 *
 * <p>Changes when: companions follow the quests of their owner in another way.
 * <p>Works with: {@link QuestTerms} (may the companion take it), {@link QuestLogFields} (copies the progress),
 * {@link QuestItems} (room for what the giver hands over), {@link QuestGiver} (puts the quest in the log).
 */
class QuestSharing {
    private final ObjectMgr mgr;
    private final QuestGiver quests;

    QuestSharing(ObjectMgr mgr, QuestGiver quests) {
        this.mgr = mgr;
        this.quests = quests;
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
        if (taken == null || !quests.terms.mayTake(dest, taken, false)) {
            return PARTY_MSG_CANT_TAKE;
        }
        if (freeSlot(dest) < 0) {
            return PARTY_MSG_LOG_FULL;
        }
        int give = QuestItems.sourceItemsToGive(dest, taken);
        if (give > 0 && !ItemStore.hasRoomForNewItem(dest, mgr.items, taken.srcItemId(), give)) {
            return PARTY_MSG_CANT_TAKE;
        }
        BiConsumer<Integer, byte[]> quiet = (op, bytes) -> { };
        quests.addAcceptedQuest(dest, taken, nextItemGuid, quiet);
        int slot = slotOf(dest, questId);
        if (quests.objectives.objectivesMet(dest, slot, taken)) {
            quests.objectives.markQuestObjectivesComplete(dest, null, slot, questId, quiet);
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

    void copyAcceptedQuest(Player owner, QuestTemplate taken, LongSupplier nextItemGuid,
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
                    QuestLogFields.copyQuestProgress(owner, ownerSlot, snap, existing);
                    persist.accept(snap);
                }
                continue;
            }
            if (!quests.terms.mayTake(snap, taken, false) || freeSlot(snap) < 0) {
                continue;
            }
            int give = QuestItems.sourceItemsToGive(snap, taken);
            if (give > 0 && !ItemStore.hasRoomForNewItem(snap, mgr.items, taken.srcItemId(), give)) {
                continue;
            }
            quests.addAcceptedQuest(snap, taken, nextItemGuid, quiet);
            int slot = slotOf(snap, taken.id());
            if (ownerSlot >= 0) {
                QuestLogFields.copyQuestProgress(owner, ownerSlot, snap, slot);
            }
            if (quests.objectives.objectivesMet(snap, slot, taken)) {
                quests.objectives.markQuestObjectivesComplete(snap, null, slot, taken.id(), quiet);
            }
            if (announce) {
                send.accept(Opcodes.SMSG_MESSAGECHAT, WorldSession.chatPacket(
                        0, 0, 0, 0, snap.name + " accepts " + taken.title() + ".", 0));
            }
            persist.accept(snap);
        }
    }

    void abandonCompanions(Player owner, int questId, QuestTemplate abandoned,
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
            QuestLogFields.clearQuestSlot(snap, slot);
            writeLogField(snap, slot);
            if (abandoned != null && abandoned.sourceItemCount() > 0) {
                quests.items.destroyItemCount(snap, abandoned.srcItemId(), abandoned.sourceItemCount(), quiet);
            }
            if (abandoned != null) {
                send.accept(Opcodes.SMSG_MESSAGECHAT, WorldSession.chatPacket(
                        0, 0, 0, 0, snap.name + " abandons " + abandoned.title() + ".", 0));
            }
            persist.accept(snap);
        }
    }
}
