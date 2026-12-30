package org.tbc.world.content;

import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

import static org.tbc.world.content.Content.*;

/**
 * The quest log as the client sees it: writes what a player remembers of a quest into the fields of the log, and keeps
 * the log of the companions equal to it.
 *
 * <p>Changes when: a slot of the log is laid out in another way, or keeps something else.
 * <p>Works with: {@link Player} (whose log it is), {@link Companion} (follows the log of the owner), {@link UpdateBuilder}
 * (sends the changed fields).
 */
public final class QuestLogFields {
    /** Log slot fields after a change of state. */
    static void sendLogSlot(Player p, int slot, BiConsumer<Integer, byte[]> send) {
        writeLogField(p, slot);
        sendLogUpdate(p, slot, send);
    }

    static void clearQuestSlot(Player p, int slot) {
        p.questLogId[slot] = 0;
        p.questLogState[slot] = 0;
        p.questLogCounts[slot][0] = 0;
        p.questLogCounts[slot][1] = 0;
        p.questLogCounts[slot][2] = 0;
        p.questLogCounts[slot][3] = 0;
        p.questLogEvent[slot] = false;
        p.questLogItemCount[slot][0] = 0;
        p.questLogItemCount[slot][1] = 0;
        p.questExpiry[slot] = 0;
        p.questLogItemCount[slot][2] = 0;
        p.questLogItemCount[slot][3] = 0;
    }

    static void sendLogUpdate(Player p, int slot, BiConsumer<Integer, byte[]> send) {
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

    static void copyQuestProgress(Player from, int fromSlot, Player to, int toSlot) {
        to.questLogState[toSlot] = from.questLogState[fromSlot];
        to.questLogEvent[toSlot] = from.questLogEvent[fromSlot];
        to.questExpiry[toSlot] = from.questExpiry[fromSlot];
        System.arraycopy(from.questLogCounts[fromSlot], 0, to.questLogCounts[toSlot], 0, 4);
        System.arraycopy(from.questLogItemCount[fromSlot], 0, to.questLogItemCount[toSlot], 0, 4);
        writeQuestLogFields(to, toSlot);
    }

    private QuestLogFields() {
    }
}
