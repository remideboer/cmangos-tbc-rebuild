package org.tbc.world.content;

import java.util.List;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.pvp.Honor;

/** SMSG_QUEST_QUERY_RESPONSE: what the quest log and the tracker of the client show. */
public final class QuestQuery {
    private static final int METHOD = 2;
    private static final int REWARDS = 4;
    private static final int CHOICES = 6;
    private static final int OBJECTIVES = 4;
    private static final int OBJECT = 0x80000000;

    private QuestQuery() {}

    public static byte[] encode(ObjectMgr mgr, QuestTemplate t, Player asks) {
        QuestPage page = mgr.questBook.page(t);
        QuestPage.Rewards rewards = page.rewards();
        QuestExtras extra = mgr.questExtras.get(t.id());
        boolean hidden = extra != null && extra.hidesRewards();
        int shown = QuestGiver.shownQuestLevel(t);
        WowBuffer out = new WowBuffer(512);
        out.putU32(t.id());
        out.putU32(METHOD);
        out.putU32(shown);
        out.putU32(t.zoneOrSort());
        out.putU32(t.type());
        out.putU32(page.terms().players());
        var demand = mgr.factions.reputations.demandOf(t.id());
        out.putU32(demand.goal());
        out.putU32(demand.goalValue());
        out.putU32(0);
        out.putU32(0);
        out.putU32(page.terms().nextInChain());
        out.putU32(hidden ? 0 : t.rewMoney());
        out.putU32(asks == null ? t.rewMoneyMaxLevel()
                : QuestXp.queryRewMoneyMaxLevel(asks.level, shown, t.rewMoneyMaxLevel()));
        out.putU32(rewards.spell());
        out.putU32(rewards.cast());
        out.putU32(asks == null ? 0 : Honor.ofKills(asks.level, rewards.honorKills()));
        out.putU32(t.srcItemId());
        out.putU32(extra == null ? 0 : extra.questFlags());
        out.putU32(rewards.title());
        stacks(out, hidden ? List.of() : rewards.items(), REWARDS);
        stacks(out, hidden ? List.of() : rewards.choices(), CHOICES);
        out.putU32(extra == null ? 0 : extra.pointMapId());
        out.putFloat(extra == null ? 0 : extra.pointX());
        out.putFloat(extra == null ? 0 : extra.pointY());
        out.putU32(0);
        out.putCString(t.displayTitle());
        out.putCString(t.objectives());
        out.putCString(t.details());
        out.putCString(page.words().end());
        for (int i = 0; i < OBJECTIVES; i++) {
            int target = t.reqCreatureOrGOId(i);
            out.putU32(target < 0 ? -target | OBJECT : target);
            out.putU32(t.reqCreatureOrGOCount(i));
            out.putU32(t.reqItemId(i));
            out.putU32(t.reqItemCount(i));
        }
        page.words().objectives().forEach(out::putCString);
        return out.array();
    }

    private static void stacks(WowBuffer out, List<QuestPage.Stack> stacks, int places) {
        for (int i = 0; i < places; i++) {
            out.putU32(i < stacks.size() ? stacks.get(i).item() : 0);
            out.putU32(i < stacks.size() ? stacks.get(i).count() : 0);
        }
    }
}
