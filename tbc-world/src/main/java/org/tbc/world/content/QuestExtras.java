package org.tbc.world.content;

import java.util.List;

/**
 * Columns beyond the kill/item row: spell, explore, reputation, timer, daily, escort point. {@code laterSpells} are the
 * spells for the second to fourth creature or object.
 */
public record QuestExtras(int reqSpell1, int specialFlags, int questFlags, int limitSeconds,
                          int pointMapId, float pointX, float pointY,
                          int reqRepFaction, int reqRepValue, int rewRepFaction, int rewRepValue,
                          List<Integer> laterSpells) {
    public static final int EXPLORE = 0x002;
    /** QuestDef.h QUEST_FLAGS_SHARABLE — Player::CanShareQuest. */
    public static final int SHARABLE = 0x00000008;
    public static final int DAILY = 0x1000;
    /** QUEST_FLAGS_HIDDEN_REWARDS: the reward shows only at the end. */
    private static final int HIDDEN_REWARDS = 0x200;
    private static final int REPEATABLE = 0x001;

    public QuestExtras(int reqSpell1, int specialFlags, int questFlags, int limitSeconds,
                       int pointMapId, float pointX, float pointY,
                       int reqRepFaction, int reqRepValue, int rewRepFaction, int rewRepValue) {
        this(reqSpell1, specialFlags, questFlags, limitSeconds, pointMapId, pointX, pointY,
                reqRepFaction, reqRepValue, rewRepFaction, rewRepValue, List.of(0, 0, 0));
    }

    /** ReqSpellCast1 to 4: the spell that objective {@code i} asks for, 0 for a kill or a click. */
    public int cast(int i) {
        return i == 0 ? reqSpell1 : laterSpells.get(i - 1);
    }

    public static QuestExtras explore() {
        return new QuestExtras(0, EXPLORE, 0, 0, 0, 0f, 0f, 0, 0, 0, 0);
    }

    public static QuestExtras spell(int spellId) {
        return new QuestExtras(spellId, 0, 0, 0, 0, 0f, 0f, 0, 0, 0, 0);
    }

    public static QuestExtras reputation(int rewFaction, int rewValue, int reqFaction, int reqValue) {
        return new QuestExtras(0, 0, 0, 0, 0, 0f, 0f, reqFaction, reqValue, rewFaction, rewValue);
    }

    public static QuestExtras point(int mapId, float x, float y) {
        return new QuestExtras(0, 0, 0, 0, mapId, x, y, 0, 0, 0, 0);
    }

    public static QuestExtras limit(int seconds) {
        return new QuestExtras(0, 0, 0, seconds, 0, 0f, 0f, 0, 0, 0, 0);
    }

    public static QuestExtras daily() {
        return new QuestExtras(0, 0, DAILY, 0, 0, 0f, 0f, 0, 0, 0, 0);
    }

    public boolean exploreOrEvent() {
        return (specialFlags & EXPLORE) != 0;
    }

    public boolean repeatable() {
        return (specialFlags & REPEATABLE) != 0;
    }

    public boolean hidesRewards() {
        return (questFlags & HIDDEN_REWARDS) != 0;
    }

    public boolean isDaily() {
        return (questFlags & DAILY) != 0;
    }
}
