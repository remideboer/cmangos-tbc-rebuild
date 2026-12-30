package org.tbc.world.content;

import static org.tbc.world.content.Content.*;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import org.tbc.common.WowBuffer;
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
 * What a player asks of who gives quests: reading one, taking it, dropping it, and going to the end of it (CMaNGOS
 * QuestHandler.cpp). It is a class of its own behind {@link Content}, and holds the classes that do the rest.
 *
 * <p>Changes when: the course of taking or dropping a quest changes. Who may take one is in {@link QuestTerms}.
 * <p>Works with: {@link QuestObjectives} (the progress), {@link QuestMarks} (the marks above who gives one),
 * {@link QuestTurnIn} (the reward), {@link QuestSharing} (companions take part), {@link QuestDesk} (what the giver says
 * at the end).
 */
final class QuestGiver {

    private final ObjectMgr mgr;
    private final NpcAccess npcs;
    final QuestTerms terms;
    final QuestWindows windows;
    final QuestRewards rewards;
    final QuestDesk desk;
    final QuestMarks marks;
    final QuestObjectives objectives;
    final QuestItems items;
    final QuestTurnIn turnIn;
    final QuestSharing sharing;

    QuestGiver(ObjectMgr mgr) {
        this(mgr, new NpcAccess(mgr));
    }

    QuestGiver(ObjectMgr mgr, NpcAccess npcs) {
        this.mgr = mgr;
        this.npcs = npcs;
        this.terms = new QuestTerms(mgr);
        this.windows = new QuestWindows(mgr);
        this.rewards = new QuestRewards(mgr);
        this.marks = new QuestMarks(mgr, this);
        this.objectives = new QuestObjectives(mgr, this);
        this.items = new QuestItems(mgr);
        this.turnIn = new QuestTurnIn(mgr, this);
        this.sharing = new QuestSharing(mgr, this);
        this.desk = new QuestDesk(mgr, this, terms, windows, rewards);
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
        send.accept(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, windows.details(giverGuid, p, q));
    }

    /** HandleQuestgiverRequestRewardOpcode: on from what the giver asked to the reward. */
    public void requestReward(Player p, GameMap map, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        atTheEnd(p, map, in, (guid, q) -> desk.offer(p, guid, q, send));
    }

    /** HandleQuestgiverCompleteQuest: a click on a quest that is in the log. */
    public void askItems(Player p, GameMap map, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        atTheEnd(p, map, in, (guid, q) -> desk.ask(p, guid, q, send));
    }

    private void atTheEnd(Player p, GameMap map, WowBuffer in, BiConsumer<Long, QuestTemplate> then) {
        if (in.remaining() < 12) {
            return;
        }
        long guid = in.getU64();
        int questId = in.getU32();
        long giverGuid = resolveQuestGiverGuid(p, map, guid, questId, false);
        QuestTemplate q = giverGuid == 0 ? null : mgr.quest(questId);
        if (q != null) {
            then.accept(giverGuid, q);
        }
    }

    boolean canTake(Player p, QuestTemplate q) {
        return terms.mayTake(p, q, true);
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
        long giver = giverOf(p, map, guid, questId);
        QuestTemplate taken = giver == 0 ? null : mgr.quest(questId);
        if (taken == null || !canTake(p, taken)) {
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
        int need = QuestItems.sourceItemsToGive(p, taken);
        if (need > 0 && !ItemStore.hasRoomForNewItem(p, mgr.items, taken.srcItemId(), need)) {
            send.accept(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE, encodeEquipErr(50));
            return;
        }
        desk.spend(p, map, giver, taken, send);
        addAcceptedQuest(p, taken, nextItemGuid, send);
        send.accept(Opcodes.SMSG_GOSSIP_COMPLETE, new byte[0]);
        if (objectives.objectivesMet(p, slot, taken)) {
            objectives.markQuestObjectivesComplete(p, map, slot, questId, send);
        } else {
            desk.mark(p, map, giver, send);
        }
        sharing.copyOwnerQuests(p, nextItemGuid, send, persist);
    }

    /** WorldSession::CanInteractWithQuestGiver. */
    private boolean mayAsk(Player p, GameMap map, long guid) {
        return npcs.find(p, map, guid, UNIT_NPC_FLAG_QUESTGIVER) != null;
    }

    /** The creature, object or item that starts this quest, 0 when it does not. */
    private long giverOf(Player p, GameMap map, long guid, int questId) {
        Creature c = creature(map, guid);
        if (c != null) {
            return mayAsk(p, map, guid) && gives(c.entry, questId) ? c.guid : 0;
        }
        GameObject go = map.gameObjects.get(guid);
        if (go != null) {
            return p.distance2d(go) <= INTERACT_RANGE && goGives(go.entry, questId) ? go.guid : 0;
        }
        return itemQuestGiver(p, guid, questId, true);
    }

    /** Player::AddQuest log write plus source items. Caller already checked the slot and bags. */
    void addAcceptedQuest(Player p, QuestTemplate taken, LongSupplier nextItemGuid,
                                  BiConsumer<Integer, byte[]> send) {
        int slot = freeSlot(p);
        QuestLogFields.clearQuestSlot(p, slot);
        p.questLogId[slot] = taken.id();
        ReputationGains.taken(p, taken.id(), send);
        QuestExtras extra = mgr.questExtras.get(taken.id());
        if (extra != null && extra.limitSeconds() > 0) {
            p.questExpiry[slot] = System.currentTimeMillis() + extra.limitSeconds() * 1000L;
        }
        int need = QuestItems.sourceItemsToGive(p, taken);
        if (need > 0) {
            items.storeRewardItem(p, taken.srcItemId(), need, nextItemGuid, send);
            int[] added = new int[1];
            int objective = QuestObjectives.creditItem(p, slot, taken, taken.srcItemId(), need, added);
            if (objective >= 0) {
                WowBuffer pkt = new WowBuffer(8);
                pkt.putU32(taken.reqItemId(objective));
                pkt.putU32(added[0]);
                send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_ITEM, pkt.array());
            }
        }
        objectives.adjustQuestReqItemCount(p, slot, taken);
        writeLogField(p, slot);
        QuestLogFields.sendLogUpdate(p, slot, send);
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
        QuestLogFields.clearQuestSlot(p, slot);
        writeLogField(p, slot);
        int base = UpdateFields.PLAYER_QUEST_LOG_1_1 + slot * 4;
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, base, base + 1, base + 2));
        send.accept(upd.opcode(), upd.payload());
        if (abandoned != null && abandoned.sourceItemCount() > 0) {
            items.destroyItemCount(p, abandoned.srcItemId(), abandoned.sourceItemCount(), send);
        }
        if (questId > 0) {
            sharing.abandonCompanions(p, questId, abandoned, send, persist);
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
    long resolveQuestGiverGuid(Player p, GameMap map, long guid, int questId, boolean offer) {
        Creature c = creature(map, guid);
        if (c != null) {
            if (!mayAsk(p, map, guid) || !questNpcRelated(c.entry, questId, offer, false)) {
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
        boolean credited = objectives.credits.count(p, map, -go.entry, go.guid, 0, true, send);
        return desk.open(p, go.guid, mgr.goQuestInvolved.get(go.entry), mgr.goQuestGivers.get(go.entry), send) || credited;
    }

    public void resetDailies(Player p) {
        p.rewardedQuests.removeIf(quest -> terms.onceADay(p, quest));
        p.dailyQuestDone.clear();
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

    /** GossipDef.cpp writes GetQuestLevel. A stored 0 falls back to MinLevel. */
    static int shownQuestLevel(QuestTemplate q) {
        return q.questLevel() != 0 ? q.questLevel() : q.minLevel();
    }
}
