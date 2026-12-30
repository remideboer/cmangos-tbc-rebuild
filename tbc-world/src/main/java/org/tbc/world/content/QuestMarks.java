package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import static org.tbc.world.content.Content.*;

/**
 * The marks above who gives or ends a quest, such as the exclamation mark and the question mark (CMaNGOS QuestHandler.cpp
 * getDialogStatus, GossipDef.cpp SendQuestGiverStatus).
 *
 * <p>Changes when: another mark belongs to a state of a quest, or the client asks for the marks in another way.
 * <p>Works with: {@link QuestTerms} (which mark an open quest gets), {@link QuestObjectives} (whether a quest is done),
 * {@link ObjectMgr} (who gives and ends what).
 */
class QuestMarks {
    private final ObjectMgr mgr;
    private final QuestGiver quests;

    QuestMarks(ObjectMgr mgr, QuestGiver quests) {
        this.mgr = mgr;
        this.quests = quests;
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

    void sendQuestGiverStatus(Player p, long guid, int status, BiConsumer<Integer, byte[]> send) {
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

    int goDialogStatus(Player p, int entry) {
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
            if (quests.objectives.readyToTurnIn(p, slot, q)) {
                return involved ? quests.terms.ready(q) : DIALOG_STATUS_NONE;
            }
            return DIALOG_STATUS_INCOMPLETE;
        }
        return quests.terms.open(p, q, involved);
    }
}
