package org.tbc.world.content;

import java.util.List;
import java.util.Map;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.pvp.Honor;

/**
 * The windows of a quest giver. CMaNGOS GossipDef.cpp; what the client reads: client-re/notes/p5-quest.md.
 *
 * <p>Changes when: the client shows something else in such a window, or reads it in another way.
 * <p>Works with: {@link QuestDesk} and {@link QuestGiver} (open them), {@link QuestTemplate} and {@link QuestPage}
 * (texts and rewards), {@link QuestRewards} (what the giver asks for).
 */
final class QuestWindows {
    /** The client divides the honor in these windows by ten. */
    private static final int HONOR_SCALE = 10;
    private static final int DETAILS_EMOTES = 4;

    private final ObjectMgr mgr;

    QuestWindows(ObjectMgr mgr) {
        this.mgr = mgr;
    }

    /** SMSG_QUESTGIVER_QUEST_DETAILS: accept or decline. */
    byte[] details(long guid, Player p, QuestTemplate q) {
        QuestPage page = mgr.questBook.page(q);
        QuestPage.Rewards rewards = page.rewards();
        QuestExtras extra = mgr.questExtras.get(q.id());
        boolean hidden = extra != null && extra.hidesRewards();
        WowBuffer b = new WowBuffer(256);
        b.putU64(guid);
        b.putU32(q.id());
        b.putCString(q.displayTitle());
        b.putCString(q.details());
        b.putCString(q.objectives());
        b.putU32(1);
        b.putU32(page.terms().players());
        stacks(b, hidden ? List.of() : rewards.choices());
        stacks(b, hidden ? List.of() : rewards.items());
        b.putU32(hidden ? 0 : q.rewMoney());
        b.putU32(honor(p, rewards));
        b.putU32(rewards.spell());
        b.putU32(rewards.cast());
        b.putU32(rewards.title());
        List<QuestPage.Emote> emotes = page.words().details();
        b.putU32(emotes.isEmpty() ? 0 : DETAILS_EMOTES);
        for (QuestPage.Emote e : emotes) {
            b.putU32(e.id());
            b.putU32(e.delay());
        }
        return b.array();
    }

    /** SMSG_QUESTGIVER_QUEST_LIST: more than one quest at an object. A row is a quest and its mark. */
    byte[] list(long guid, Map<QuestTemplate, Integer> rows) {
        WowBuffer b = new WowBuffer(128);
        b.putU64(guid);
        b.putCString("");
        b.putU32(0);
        b.putU32(0);
        b.putU8(rows.size());
        rows.forEach((q, mark) -> {
            b.putU32(q.id());
            b.putU32(mark);
            b.putU32(QuestGiver.shownQuestLevel(q));
            b.putCString(q.displayTitle());
        });
        return b.array();
    }

    /** SMSG_QUESTGIVER_REQUEST_ITEMS: what the giver still waits for, or what the player is about to hand over. */
    byte[] request(long guid, QuestTemplate q, boolean ready) {
        QuestPage page = mgr.questBook.page(q);
        QuestPage.Emote emote = ready ? page.words().finished() : page.words().unfinished();
        WowBuffer b = new WowBuffer(128);
        b.putU64(guid);
        b.putU32(q.id());
        b.putCString(q.displayTitle());
        b.putCString(page.words().request());
        b.putU32(emote.delay());
        b.putU32(emote.id());
        b.putU32(1);
        b.putU32(page.terms().players());
        b.putU32(Math.max(0, -q.rewMoney()));
        stacks(b, QuestRewards.asked(q));
        b.putU32(ready ? 0x03 : 0);
        b.putU32(0x04);
        b.putU32(0x08);
        b.putU32(0x10);
        return b.array();
    }

    /** SMSG_QUESTGIVER_OFFER_REWARD: choose a reward and finish. */
    byte[] offer(long guid, Player p, QuestTemplate q) {
        QuestPage page = mgr.questBook.page(q);
        QuestPage.Rewards rewards = page.rewards();
        WowBuffer b = new WowBuffer(256);
        b.putU64(guid);
        b.putU32(q.id());
        b.putCString(q.displayTitle());
        b.putCString(page.words().offer());
        b.putU32(1);
        b.putU32(page.terms().players());
        List<QuestPage.Emote> emotes = page.words().offerEmotes();
        b.putU32(emotes.size());
        for (QuestPage.Emote e : emotes) {
            b.putU32(e.delay());
            b.putU32(e.id());
        }
        stacks(b, rewards.choices());
        stacks(b, rewards.items());
        b.putU32(q.rewMoney());
        b.putU32(honor(p, rewards));
        b.putU32(0x08);
        b.putU32(rewards.spell());
        b.putU32(rewards.cast());
        b.putU32(rewards.title());
        return b.array();
    }

    /** SMSG_QUESTGIVER_QUEST_COMPLETE. */
    byte[] complete(Player p, QuestTemplate q, int xp, int money) {
        QuestPage.Rewards rewards = mgr.questBook.page(q).rewards();
        WowBuffer b = new WowBuffer(64);
        b.putU32(q.id());
        b.putU32(0x03);
        b.putU32(xp);
        b.putU32(money);
        b.putU32(honor(p, rewards));
        b.putU32(rewards.items().size());
        for (QuestPage.Stack s : rewards.items()) {
            b.putU32(s.item());
            b.putU32(s.count());
        }
        return b.array();
    }

    private static int honor(Player p, QuestPage.Rewards rewards) {
        return HONOR_SCALE * Honor.ofKills(p.level, rewards.honorKills());
    }

    private void stacks(WowBuffer b, List<QuestPage.Stack> stacks) {
        b.putU32(stacks.size());
        for (QuestPage.Stack s : stacks) {
            ItemTemplate t = mgr.item(s.item());
            b.putU32(s.item());
            b.putU32(s.count());
            b.putU32(t == null ? 0 : t.displayId);
        }
    }
}
