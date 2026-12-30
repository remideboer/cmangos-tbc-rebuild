package org.tbc.world.content;

/**
 * What a quest asks and gives, as {@code quest_template} has it. Texts, rewards and terms that came later are in
 * {@link QuestPage} and {@link QuestExtras}.
 *
 * <p>Changes when: a quest needs a field that nearly every reader uses.
 * <p>Works with: {@link QuestLoader} (fills it), {@link QuestGiver} and {@link QuestQuery} (read it).
 */
public record QuestTemplate(int id, String title, int minLevel, int type, int rewMoney, String details, String objectives,
                           int reqCreatureOrGOId1, int reqCreatureOrGOCount1, int reqItemId1, int reqItemCount1,
                           int questLevel, int rewMoneyMaxLevel, int rewItemId1, int rewItemCount1,
                           int rewChoiceItemId1, int rewChoiceItemCount1, int rewChoiceItemId2, int rewChoiceItemCount2,
                           int reqCreatureOrGOId2, int reqCreatureOrGOCount2,
                           int reqCreatureOrGOId3, int reqCreatureOrGOCount3,
                           int reqCreatureOrGOId4, int reqCreatureOrGOCount4,
                           int reqItemId2, int reqItemCount2, int reqItemId3, int reqItemCount3,
                           int reqItemId4, int reqItemCount4, int prevQuestId, int requiredRaces, int zoneOrSort,
                           int srcItemId, int srcItemCount) {
    public QuestTemplate(int id, String title, int minLevel, int type) {
        this(id, title, minLevel, type, 0, "", "", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public QuestTemplate(int id, String title, int minLevel, int type, int rewMoney, String details, String objectives) {
        this(id, title, minLevel, type, rewMoney, details, objectives, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public QuestTemplate(int id, String title, int minLevel, int type, int rewMoney, String details, String objectives,
                         int reqCreatureOrGOId1, int reqCreatureOrGOCount1) {
        this(id, title, minLevel, type, rewMoney, details, objectives, reqCreatureOrGOId1, reqCreatureOrGOCount1,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public QuestTemplate(int id, String title, int minLevel, int type, int rewMoney, String details, String objectives,
                         int reqCreatureOrGOId1, int reqCreatureOrGOCount1, int reqItemId1, int reqItemCount1) {
        this(id, title, minLevel, type, rewMoney, details, objectives, reqCreatureOrGOId1, reqCreatureOrGOCount1,
                reqItemId1, reqItemCount1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public QuestTemplate(int id, String title, int minLevel, int type, int rewMoney, String details, String objectives,
                         int reqCreatureOrGOId1, int reqCreatureOrGOCount1, int reqItemId1, int reqItemCount1,
                         int questLevel, int rewMoneyMaxLevel, int rewItemId1, int rewItemCount1) {
        this(id, title, minLevel, type, rewMoney, details, objectives, reqCreatureOrGOId1, reqCreatureOrGOCount1,
                reqItemId1, reqItemCount1, questLevel, rewMoneyMaxLevel, rewItemId1, rewItemCount1, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public QuestTemplate(int id, String title, int minLevel, int type, int rewMoney, String details, String objectives,
                         int reqCreatureOrGOId1, int reqCreatureOrGOCount1, int reqItemId1, int reqItemCount1,
                         int questLevel, int rewMoneyMaxLevel, int rewItemId1, int rewItemCount1,
                         int rewChoiceItemId1, int rewChoiceItemCount1, int rewChoiceItemId2, int rewChoiceItemCount2) {
        this(id, title, minLevel, type, rewMoney, details, objectives, reqCreatureOrGOId1, reqCreatureOrGOCount1,
                reqItemId1, reqItemCount1, questLevel, rewMoneyMaxLevel, rewItemId1, rewItemCount1,
                rewChoiceItemId1, rewChoiceItemCount1, rewChoiceItemId2, rewChoiceItemCount2,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public QuestTemplate(int id, String title, int minLevel, int type, int rewMoney, String details, String objectives,
                         int reqCreatureOrGOId1, int reqCreatureOrGOCount1, int reqItemId1, int reqItemCount1,
                         int questLevel, int rewMoneyMaxLevel, int rewItemId1, int rewItemCount1,
                         int rewChoiceItemId1, int rewChoiceItemCount1, int rewChoiceItemId2, int rewChoiceItemCount2,
                         int reqCreatureOrGOId2, int reqCreatureOrGOCount2,
                         int reqCreatureOrGOId3, int reqCreatureOrGOCount3,
                         int reqCreatureOrGOId4, int reqCreatureOrGOCount4,
                         int reqItemId2, int reqItemCount2, int reqItemId3, int reqItemCount3,
                         int reqItemId4, int reqItemCount4, int prevQuestId, int requiredRaces) {
        this(id, title, minLevel, type, rewMoney, details, objectives, reqCreatureOrGOId1, reqCreatureOrGOCount1,
                reqItemId1, reqItemCount1, questLevel, rewMoneyMaxLevel, rewItemId1, rewItemCount1,
                rewChoiceItemId1, rewChoiceItemCount1, rewChoiceItemId2, rewChoiceItemCount2,
                reqCreatureOrGOId2, reqCreatureOrGOCount2, reqCreatureOrGOId3, reqCreatureOrGOCount3,
                reqCreatureOrGOId4, reqCreatureOrGOCount4, reqItemId2, reqItemCount2, reqItemId3, reqItemCount3,
                reqItemId4, reqItemCount4, prevQuestId, requiredRaces, 0, 0, 0);
    }

    /** Wire title. A positive shown level is prefixed; a negative quest level is left as stored. */
    public String displayTitle() {
        int level = questLevel != 0 ? questLevel : minLevel;
        if (level <= 0) {
            return title;
        }
        return "[" + level + "] " + title;
    }

    int rewChoiceItemId(int index) {
        return switch (index) {
            case 0 -> rewChoiceItemId1;
            case 1 -> rewChoiceItemId2;
            default -> 0;
        };
    }

    int rewChoiceItemCount(int index) {
        return switch (index) {
            case 0 -> rewChoiceItemCount1;
            case 1 -> rewChoiceItemCount2;
            default -> 0;
        };
    }

    int rewChoiceItemsCount() {
        int n = 0;
        if (rewChoiceItemId1 > 0) {
            n++;
        }
        if (rewChoiceItemId2 > 0) {
            n++;
        }
        return n;
    }

    int rewItemsCount() {
        return rewItemId1 > 0 ? 1 : 0;
    }

    public int reqCreatureOrGOId(int index) {
        return switch (index) {
            case 0 -> reqCreatureOrGOId1;
            case 1 -> reqCreatureOrGOId2;
            case 2 -> reqCreatureOrGOId3;
            case 3 -> reqCreatureOrGOId4;
            default -> 0;
        };
    }

    public int reqCreatureOrGOCount(int index) {
        return switch (index) {
            case 0 -> reqCreatureOrGOCount1;
            case 1 -> reqCreatureOrGOCount2;
            case 2 -> reqCreatureOrGOCount3;
            case 3 -> reqCreatureOrGOCount4;
            default -> 0;
        };
    }

    public int reqItemId(int index) {
        return switch (index) {
            case 0 -> reqItemId1;
            case 1 -> reqItemId2;
            case 2 -> reqItemId3;
            case 3 -> reqItemId4;
            default -> 0;
        };
    }

    /** CMaNGOS ObjectMgr: SrcItemId set and SrcItemCount 0 is stored as 1. */
    public int sourceItemCount() {
        if (srcItemId <= 0) {
            return 0;
        }
        return srcItemCount > 0 ? srcItemCount : 1;
    }

    public int reqItemCount(int index) {
        return switch (index) {
            case 0 -> reqItemCount1;
            case 1 -> reqItemCount2;
            case 2 -> reqItemCount3;
            case 3 -> reqItemCount4;
            default -> 0;
        };
    }
}
