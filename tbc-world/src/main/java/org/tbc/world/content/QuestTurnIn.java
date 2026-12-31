package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.classless.HeroClassUnlock;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Experience;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.ChatHandler;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import static org.tbc.world.content.Content.*;

/**
 * Handing in a quest: the player, and every companion who has the quest, gets the experience, the money and the items
 * (CMaNGOS Player::RewardQuest).
 *
 * <p>Changes when: the reward of a quest changes, or who gets it. What the giver says is in {@link QuestDesk}.
 * <p>Works with: {@link QuestDesk} (whether the player may hand it in), {@link QuestRewards} (what there is to get),
 * {@link QuestItems} (takes and gives the items), {@link QuestXp} (how much experience), {@link ReputationGains}
 * (standing).
 */
class QuestTurnIn {
    private final ObjectMgr mgr;
    private final QuestGiver quests;

    QuestTurnIn(ObjectMgr mgr, QuestGiver quests) {
        this.mgr = mgr;
        this.quests = quests;
    }

    public boolean completeQuest(Player p, GameMap map, WowBuffer in, LongSupplier nextItemGuid,
                                 BiConsumer<Integer, byte[]> send) {
        return completeQuest(p, map, in, nextItemGuid, send, player -> { });
    }

    /** HandleQuestgiverChooseRewardOpcode. True when the player got the reward. */
    public boolean completeQuest(Player p, GameMap map, WowBuffer in, LongSupplier nextItemGuid,
                                 BiConsumer<Integer, byte[]> send, Consumer<Player> persist) {
        if (in.remaining() < 12) {
            return false;
        }
        long guid = in.getU64();
        int questId = in.getU32();
        int reward = 0;
        if (in.remaining() >= 4) {
            reward = in.getU32();
        }
        if (Integer.compareUnsigned(reward, QUEST_REWARD_CHOICES_COUNT) >= 0) {
            return false;
        }
        long giver = quests.resolveQuestGiverGuid(p, map, guid, questId, false);
        QuestTemplate q = giver == 0 ? null : mgr.quest(questId);
        if (q == null) {
            return false;
        }
        int slot = slotOf(p, questId);
        if (slot >= 0 && QuestItems.hasCompanion(p)) {
            quests.objectives.adjustQuestReqItemCount(p, slot, q);
        }
        if (!quests.desk.done(p, q) || !quests.desk.settles(p, giver, q, reward, send)) {
            return false;
        }
        int[] granted = rewardTurnIn(p, slot, q, reward, nextItemGuid, send, true);
        send.accept(Opcodes.SMSG_QUESTGIVER_QUEST_COMPLETE, quests.windows.complete(p, q, granted[0], granted[1]));
        quests.marks.questGiverStatusMultiple(p, map, send);
        quests.sharing.copyAcceptedQuest(p, q, nextItemGuid, send, persist, false);
        rewardSharedCompanions(p, q, nextItemGuid, send, persist);
        quests.desk.next(p, giver, q, offeredBy(map, giver), send);
        return true;
    }

    private List<Integer> offeredBy(GameMap map, long giver) {
        Creature c = creature(map, giver);
        return c != null ? mgr.questGivers.get(c.entry) : mgr.goQuestGivers.get(map.gameObjects.get(giver).entry);
    }

    /**
     * Owner turn-in also finishes the quest on each companion who accepted it.
     * Companion objectives are not required. One without the quest may have paid with its items: that is saved as well.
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
                if (snap.dirty) {
                    persist.accept(snap);
                }
                continue;
            }
            rewardTurnIn(snap, slot, q, quests.rewards.bestChoice(snap, q), nextItemGuid, quiet, false);
            ownerSend.accept(Opcodes.SMSG_MESSAGECHAT, ChatHandler.chatPacket(
                    0, 0, 0, 0, snap.name + " completes " + q.title() + ".", 0));
            persist.accept(snap);
        }
    }

    /** Player::RewardQuest. Returns xp, then copper granted, for SMSG_QUESTGIVER_QUEST_COMPLETE. */
    private int[] rewardTurnIn(Player p, int slot, QuestTemplate q, int reward, LongSupplier nextItemGuid,
                               BiConsumer<Integer, byte[]> send, boolean takeItems) {
        int questId = q.id();
        if (takeItems) {
            if (QuestItems.hasCompanion(p)) {
                quests.items.consumeSharedQuestItems(p, q, send);
            } else {
                for (int i = 0; i < 4; i++) {
                    int reqId = q.reqItemId(i);
                    if (reqId > 0) {
                        quests.items.destroyItemCount(p, reqId, q.reqItemCount(i), send);
                    }
                }
            }
        }
        quests.rewards.leftovers(q).forEach(s -> quests.items.destroyItemCount(p, s.item(), s.count(), send));
        send.accept(Opcodes.SMSG_QUESTUPDATE_COMPLETE, u32(questId));
        int xp;
        int money = q.rewMoney();
        int shown = QuestGiver.shownQuestLevel(q);
        if (p.level < Experience.MAX_LEVEL) {
            xp = QuestXp.xpValue(p.level, shown, q.rewMoneyMaxLevel());
            int[] changed = p.experience.giveXp(xp, null);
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
        for (QuestPage.Stack s : quests.rewards.given(q, reward)) {
            quests.items.storeRewardItem(p, s.item(), s.count(), nextItemGuid, send);
        }
        p.rewardedQuests.add(questId);
        int rewSpell = mgr.questRewSpell.getOrDefault(questId, 0);
        learnQuestRewardSpell(p, rewSpell, send);
        if (questId == HeroClassUnlock.QUEST_HEROS_FIRST_LESSON) {
            learnQuestRewardSpell(p, org.tbc.world.spell.SpellEngine.SPELL_BATTLE_STANCE, send);
        }
        QuestExtras extra = mgr.questExtras.get(questId);
        ReputationGains.quest(p, questId, extra, send);
        org.tbc.world.CrossFaction.penalizeHarm(p, q, mgr, send);
        if (extra != null && extra.isDaily()) {
            p.dailyQuestDone.add(questId);
        }
        if (slot >= 0) {
            QuestLogFields.clearQuestSlot(p, slot);
            QuestLogFields.sendLogSlot(p, slot, send);
        }
        quests.objectives.reputationCheck(p, send);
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
}
