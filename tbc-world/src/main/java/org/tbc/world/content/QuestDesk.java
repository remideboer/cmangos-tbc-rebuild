package org.tbc.world.content;

import static org.tbc.world.content.Content.QUEST_STATE_FAIL;
import static org.tbc.world.content.Content.slotOf;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellReagents;

/**
 * The conversation at the end of a quest. CMaNGOS QuestHandler.cpp and Player::SendPreparedQuest.
 *
 * <p>Changes when: the course of handing in a quest changes. The windows are in {@link QuestWindows}, the reward
 * itself in {@link QuestRewards}.
 * <p>Works with: {@link QuestGiver} and {@link QuestTurnIn} (its callers), {@link QuestRewards} (can the player pay, and does the reward
 * fit), {@link QuestTerms} (the next quest), {@link QuestWindows} (what the client shows), {@link SpellReagents}
 * (takes the items).
 */
final class QuestDesk {
    private final ObjectMgr mgr;
    private final QuestGiver quests;
    private final QuestTerms terms;
    private final QuestWindows windows;
    private final QuestRewards rewards;

    QuestDesk(ObjectMgr mgr, QuestGiver quests, QuestTerms terms, QuestWindows windows, QuestRewards rewards) {
        this.mgr = mgr;
        this.quests = quests;
        this.terms = terms;
        this.windows = windows;
        this.rewards = rewards;
    }

    /** Done in the log, or one that needs no place in the log. */
    boolean done(Player p, QuestTemplate q) {
        int slot = slotOf(p, q.id());
        return slot < 0 ? terms.atOnce(p, q)
                : p.questLogState[slot] != QUEST_STATE_FAIL && quests.objectives.readyToTurnIn(p, slot, q);
    }

    /**
     * A click on a quest at the end of it: what the giver waits for, or at once the reward when there is nothing to hand
     * over or to say. Also at once when companions carry a part of the items: the client counts only the bags of the
     * player and would keep the button Continue of the first window grey (Wow.exe 0x4dc7c0).
     */
    void ask(Player p, long guid, QuestTemplate q, BiConsumer<Integer, byte[]> send) {
        if (slotOf(p, q.id()) < 0 && !terms.atOnce(p, q)) {
            return;
        }
        boolean ready = done(p, q) && QuestRewards.payable(p, q);
        boolean silent = mgr.questBook.page(q).words().request().isEmpty();
        if (ready && (silent || QuestRewards.asked(q).isEmpty() || QuestRewards.needsCompanions(p, q))) {
            offer(p, guid, q, send);
        } else {
            send.accept(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS, windows.request(guid, q, ready));
        }
    }

    void offer(Player p, long guid, QuestTemplate q, BiConsumer<Integer, byte[]> send) {
        if (done(p, q)) {
            send.accept(Opcodes.SMSG_QUESTGIVER_OFFER_REWARD, windows.offer(guid, p, q));
        }
    }

    /** False with the reason in the client: something is missing, the bags are full, or there may be only one of the reward. */
    boolean settles(Player p, long guid, QuestTemplate q, int choice, BiConsumer<Integer, byte[]> send) {
        if (!QuestRewards.payable(p, q)) {
            send.accept(Opcodes.SMSG_QUESTGIVER_REQUEST_ITEMS, windows.request(guid, q, false));
            return false;
        }
        int refusal = rewards.refusal(p, q, choice);
        if (refusal != 0) {
            send.accept(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE, Content.encodeEquipErr(refusal));
            offer(p, guid, q, send);
            return false;
        }
        return true;
    }

    /** The mark above the giver after a change; an item has none. */
    void mark(Player p, GameMap map, long giver, BiConsumer<Integer, byte[]> send) {
        Creature c = map.creatures.get(giver);
        GameObject go = map.gameObjects.get(giver);
        if (c != null) {
            quests.marks.sendQuestGiverStatus(p, c, send);
        } else if (go != null) {
            quests.marks.sendQuestGiverStatus(p, go.guid, quests.marks.goDialogStatus(p, go.entry), send);
        }
    }

    /** An item that starts a quest goes, unless the quest asks for it. */
    void spend(Player p, GameMap map, long giver, QuestTemplate q, BiConsumer<Integer, byte[]> send) {
        Item started = map.creatures.containsKey(giver) || map.gameObjects.containsKey(giver) ? null
                : p.items.get(Guid.low(giver));
        if (started != null && started.entry != q.srcItemId()
                && QuestRewards.asked(q).stream().noneMatch(s -> s.item() == started.entry)) {
            SpellReagents.takeOne(p, started, send);
        }
    }

    /** The giver goes on with the next quest of the chain. {@code offered}: the quests that this giver has. */
    void next(Player p, long guid, QuestTemplate q, List<Integer> offered, BiConsumer<Integer, byte[]> send) {
        int id = mgr.questBook.page(q).terms().nextInChain();
        QuestTemplate next = offered != null && offered.contains(id) ? mgr.quest(id) : null;
        if (next != null && slotOf(p, id) < 0 && terms.mayTake(p, next, true)) {
            send.accept(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, windows.details(guid, p, next));
        }
    }

    /** An object that ends or starts quests: the window of the only one, or a list. */
    boolean open(Player p, long guid, List<Integer> ends, List<Integer> starts, BiConsumer<Integer, byte[]> send) {
        Map<QuestTemplate, Integer> rows = new LinkedHashMap<>();
        for (QuestTemplate q : known(ends)) {
            if (slotOf(p, q.id()) >= 0 || terms.atOnce(p, q)) {
                rows.put(q, terms.row(p, q, done(p, q)));
            }
        }
        for (QuestTemplate q : known(starts)) {
            if (slotOf(p, q.id()) < 0 && terms.mayTake(p, q, true)) {
                rows.putIfAbsent(q, terms.row(p, q, false));
            }
        }
        if (rows.size() > 1) {
            send.accept(Opcodes.SMSG_QUESTGIVER_QUEST_LIST, windows.list(guid, rows));
            return true;
        }
        rows.forEach((q, mark) -> {
            if (mark == Content.DIALOG_STATUS_AVAILABLE) {
                send.accept(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, windows.details(guid, p, q));
            } else {
                ask(p, guid, q, send);
            }
        });
        return !rows.isEmpty();
    }

    private List<QuestTemplate> known(List<Integer> ids) {
        return ids == null ? List.of() : ids.stream().map(mgr::quest).filter(java.util.Objects::nonNull).toList();
    }
}
