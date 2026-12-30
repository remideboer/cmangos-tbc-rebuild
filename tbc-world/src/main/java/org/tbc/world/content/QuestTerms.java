package org.tbc.world.content;

import static org.tbc.world.content.Content.slotOf;

import org.tbc.world.CrossFaction;
import org.tbc.world.Deviation;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.classless.HeroClassUnlock;
import org.tbc.world.entity.Player;

/**
 * Who may take a quest, and the mark above its giver. CMaNGOS Player::CanTakeQuest and getDialogStatus. The level only
 * counts without {@link Deviation#QUESTS_WITHOUT_LEVEL}: on this server everybody takes every quest that is there for
 * them.
 *
 * <p>Changes when: another condition decides who may take a quest, or a mark means something else.
 * <p>Works with: {@link QuestGiver} and {@link QuestDesk} (ask it), {@link QuestExtras} and {@link QuestPage} (the
 * conditions), {@link Deviation} (a setting that ignores levels), {@link CrossFaction} (quests of the other side),
 * {@link HeroClassUnlock} (quests for a Hero only).
 */
final class QuestTerms {
    /** PLAYER_MAX_DAILY_QUESTS. */
    private static final int DAILIES = 25;
    /** Quests that show the way to each other in a circle would never end. */
    private static final int LEADS = 5;
    /** A grey mark: the level is still too low. */
    static final int DIALOG_STATUS_UNAVAILABLE = 1;
    /** CMaNGOS Quests.HighLevelHideDiff: from this many levels below a quest its giver has a grey mark. */
    private static final int SEEN_AHEAD = 7;

    private final ObjectMgr mgr;

    QuestTerms(ObjectMgr mgr) {
        this.mgr = mgr;
    }

    /**
     * @param own false for a companion that does the quest with its owner: it only needs the quest before, the
     *            reputation and a day without this daily
     */
    boolean mayTake(Player p, QuestTemplate q, boolean own) {
        return (!own || level(p, q, 0)) && fits(p, q, own, 0);
    }

    /** Player::SatisfyQuestLevel, for who is {@code ahead} levels further. */
    private static boolean level(Player p, QuestTemplate q, int ahead) {
        return Deviation.QUESTS_WITHOUT_LEVEL.on() || p.level + ahead >= q.minLevel();
    }

    /** Everything but the level. */
    private boolean fits(Player p, QuestTemplate q, boolean own, int depth) {
        if (p.rewardedQuests.contains(q.id()) && !repeatable(q.id())
                || HeroClassUnlock.isHeroOnly(q.id()) && !ClasslessCharacterPolicy.isClassless(p)
                || !known(p, q)) {
            return false;
        }
        if (!own) {
            return q.prevQuestId() == 0 || passed(p, Math.abs(q.prevQuestId()), q.prevQuestId() < 0);
        }
        QuestPage.Terms t = mgr.questBook.page(q).terms();
        return ofRace(p, q) && ofClass(p, t) && p.skills.skillValue(t.skill()) >= t.skillValue()
                && (t.condition() == 0 || mgr.questBook.conditions.met(p, t.condition()))
                && (t.events().isEmpty() || t.events().stream().anyMatch(mgr.questBook.activeEvent::test))
                && alone(p, q.id(), t) && opened(p, q, t) && inOrder(p, q.id(), t) && leads(p, t, depth);
    }

    boolean repeatable(int quest) {
        QuestExtras extra = mgr.questExtras.get(quest);
        return extra != null && extra.repeatable();
    }

    /** Done today, and only the day keeps it closed. */
    boolean onceADay(Player p, int quest) {
        return p.dailyQuestDone.contains(quest) && !repeatable(quest);
    }

    private boolean daily(int quest) {
        QuestExtras extra = mgr.questExtras.get(quest);
        return extra != null && extra.isDaily();
    }

    /** Reputation, and the quests of today. */
    private boolean known(Player p, QuestTemplate q) {
        QuestExtras extra = mgr.questExtras.get(q.id());
        if (extra != null) {
            if (extra.isDaily() && (p.dailyQuestDone.contains(q.id()) || p.dailyQuestDone.size() >= DAILIES)) {
                return false;
            }
            if (extra.reqRepFaction() > 0 && p.reputationStanding(extra.reqRepFaction()) < extra.reqRepValue()) {
                return false;
            }
        }
        return ReputationGains.mayTake(p, q.id());
    }

    private static boolean ofRace(Player p, QuestTemplate q) {
        return q.requiredRaces() == 0 || p.race > 0 && (q.requiredRaces() & 1 << p.race - 1) != 0
                || CrossFaction.allowsOtherTeamQuest(p, q.requiredRaces());
    }

    /** A Hero has no class, and may take the quests of all of them. */
    private static boolean ofClass(Player p, QuestPage.Terms t) {
        return t.classes() == 0 || ClasslessCharacterPolicy.isClassless(p) || (t.classes() & 1 << p.clazz - 1) != 0;
    }

    /** Of a group that excludes each other, no other is taken, done, or done today. */
    private boolean alone(Player p, int quest, QuestPage.Terms t) {
        return t.group() <= 0 || mgr.questBook.group(t.group()).stream()
                .noneMatch(other -> other != quest && (begun(p, other) || p.dailyQuestDone.contains(other)));
    }

    /** In the log, or done for good. */
    private boolean begun(Player p, int quest) {
        return slotOf(p, quest) >= 0 || p.rewardedQuests.contains(quest) && !repeatable(quest);
    }

    /** One of the quests that open this one is done, or is in the log where that is enough. */
    private boolean opened(Player p, QuestTemplate q, QuestPage.Terms t) {
        boolean any = false;
        if (q.prevQuestId() != 0 && !shows(q.prevQuestId())) {
            any = true;
            if (opens(p, q, q.prevQuestId())) {
                return true;
            }
        }
        for (int opener : mgr.questBook.openersOf(q.id())) {
            any = true;
            if (opens(p, q, opener)) {
                return true;
            }
        }
        return !any;
    }

    /** The quest before only shows the way, so nobody needs it. */
    private boolean shows(int opener) {
        QuestTemplate before = mgr.quest(Math.abs(opener));
        return before != null && mgr.questBook.page(before).terms().leadsTo() != 0;
    }

    private boolean opens(Player p, QuestTemplate q, int opener) {
        int id = Math.abs(opener);
        if (!passed(p, id, opener < 0)) {
            return false;
        }
        QuestTemplate before = mgr.quest(id);
        QuestPage.Terms terms = before == null ? QuestPage.Terms.NONE : mgr.questBook.page(before).terms();
        if (terms.group() >= 0 || q.prevQuestId() != 0 && terms.next() != Math.abs(q.prevQuestId())) {
            return true;
        }
        return mgr.questBook.group(terms.group()).stream().allMatch(other -> passed(p, other, opener < 0));
    }

    private static boolean passed(Player p, int quest, boolean active) {
        return active ? slotOf(p, quest) >= 0 : p.rewardedQuests.contains(quest);
    }

    /** Not when the next one of the chain is taken, nor while the one before is still open. */
    private boolean inOrder(Player p, int quest, QuestPage.Terms t) {
        return (t.nextInChain() == 0 || !begun(p, t.nextInChain()))
                && mgr.questBook.chainBefore(quest).stream().noneMatch(before -> slotOf(p, before) >= 0)
                && mgr.questBook.leadingTo(quest).stream().noneMatch(before -> slotOf(p, before) >= 0);
    }

    /** A quest that only shows the way is there as long as the quest at the end is. */
    private boolean leads(Player p, QuestPage.Terms t, int depth) {
        QuestTemplate end = t.leadsTo() == 0 || depth >= LEADS ? null : mgr.quest(t.leadsTo());
        return end == null || slotOf(p, end.id()) < 0 && level(p, end, 0) && fits(p, end, true, depth + 1);
    }

    /** Taken and handed in at once, without a place in the log. */
    boolean atOnce(Player p, QuestTemplate q) {
        return mgr.questBook.page(q).terms().atOnce() && slotOf(p, q.id()) < 0 && mayTake(p, q, true);
    }

    /** The mark for a quest that is ready to be handed in. */
    int ready(QuestTemplate q) {
        return repeatable(q.id()) && !daily(q.id()) ? Content.DIALOG_STATUS_REWARD_REP : Content.DIALOG_STATUS_REWARD;
    }

    /** The mark for a quest that is not in the log. */
    int open(Player p, QuestTemplate q, boolean involved) {
        boolean atOnce = mgr.questBook.page(q).terms().atOnce();
        if (involved && !atOnce || !level(p, q, SEEN_AHEAD) || !fits(p, q, true, 0)) {
            return Content.DIALOG_STATUS_NONE;
        }
        if (!level(p, q, 0)) {
            return DIALOG_STATUS_UNAVAILABLE;
        }
        if (daily(q.id())) {
            return Content.DIALOG_STATUS_AVAILABLE_REP;
        }
        return atOnce && (!involved || repeatable(q.id())) ? Content.DIALOG_STATUS_REWARD_REP
                : Content.DIALOG_STATUS_AVAILABLE;
    }

    /** The row in a menu: a click on a quest that is handed in at once goes to the end of it. */
    int row(Player p, QuestTemplate q, boolean ready) {
        if (slotOf(p, q.id()) >= 0) {
            return ready ? Content.DIALOG_STATUS_REWARD_REP : Content.DIALOG_STATUS_INCOMPLETE;
        }
        return mgr.questBook.page(q).terms().atOnce() ? Content.DIALOG_STATUS_REWARD_REP : Content.DIALOG_STATUS_AVAILABLE;
    }
}
