package org.tbc.world.content;

import java.util.List;

/**
 * What quest_template says about a quest next to the objectives in {@link QuestTemplate}: everything it gives, what the
 * giver says, and who may take it.
 */
public record QuestPage(Rewards rewards, Words words, Terms terms) {
    /** Quest::IsAutoComplete: handed in without ever being in the log. */
    private static final int METHOD_AT_ONCE = 0;
    private static final int METHOD_USUAL = 2;

    public record Stack(int item, int count) {}

    public record Emote(int delay, int id) {
        public static final Emote NONE = new Emote(0, 0);
    }

    /**
     * @param spell the spell that the client shows
     * @param cast the spell that is cast instead, 0 for the shown one
     * @param honorKills honor, in kills of the player's own level
     */
    public record Rewards(List<Stack> items, List<Stack> choices, int spell, int cast, int honorKills, int title,
                          int mail, int mailDelaySecs) {
        public static final Rewards NONE = new Rewards(List.of(), List.of(), 0, 0, 0, 0, 0, 0);

        /** The spell that the player receives, 0 for none. */
        public int received() {
            return cast != 0 ? cast : spell;
        }
    }

    /** @param objectives for each objective the line in the log, empty for the usual one */
    public record Words(String offer, String request, String end, List<String> objectives, List<Emote> details,
                        List<Emote> offerEmotes, Emote unfinished, Emote finished) {
        public static final Words NONE = new Words("", "", "", List.of("", "", "", ""), List.of(), List.of(), Emote.NONE,
                Emote.NONE);

        Words with(String request, String offer) {
            return new Words(offer, request, end, objectives, details, offerEmotes, unfinished, finished);
        }
    }

    /**
     * @param group quests of one positive group exclude each other; of a negative one, all are needed for what follows
     * @param next the quest that this one opens, negative when it is enough to have this one
     * @param nextInChain the quest that the giver offers right after this one
     * @param leadsTo the quest to which this one only shows the way
     * @param sources items handed out on the way, which go with the quest
     * @param events the quest is there only during one of these game events
     */
    public record Terms(int method, int classes, int skill, int skillValue, int condition, int group, int next,
                        int nextInChain, int leadsTo, int players, List<Stack> sources, List<Integer> events) {
        public static final Terms NONE = new Terms(METHOD_USUAL, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of());

        public boolean atOnce() {
            return method == METHOD_AT_ONCE;
        }
    }

    /** The page of a quest that is not in quest_template: one of our own, or one of a test. */
    static QuestPage of(QuestTemplate q) {
        return new QuestPage(new Rewards(stacks(q.rewItemId1(), q.rewItemCount1()),
                stacks(q.rewChoiceItemId1(), q.rewChoiceItemCount1(), q.rewChoiceItemId2(), q.rewChoiceItemCount2()),
                0, 0, 0, 0, 0, 0), Words.NONE, Terms.NONE);
    }

    /** Pairs of item and count, without the empty ones. */
    static List<Stack> stacks(int... pairs) {
        List<Stack> out = new java.util.ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            if (pairs[i] > 0) {
                out.add(new Stack(pairs[i], pairs[i + 1]));
            }
        }
        return List.copyOf(out);
    }
}
