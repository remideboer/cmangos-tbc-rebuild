package org.tbc.world.dbscript;

/**
 * One condition from the database, such as "has this quest", or a combination of two others (CMaNGOS ConditionEntry).
 * {@link Conditions} checks them.
 */
public record Condition(int id, int type, int value1, int value2, int value3, int value4, int flags) {
    public static final int NOT = -3;
    public static final int OR = -2;
    public static final int AND = -1;
    public static final int NONE = 0;
    public static final int AURA = 1;
    public static final int ITEM = 2;
    public static final int ITEM_EQUIPPED = 3;
    public static final int AREA = 4;
    public static final int REPUTATION_AT_LEAST = 5;
    public static final int TEAM = 6;
    public static final int SKILL = 7;
    public static final int QUEST_REWARDED = 8;
    public static final int QUEST_TAKEN = 9;
    public static final int ARGENT_DAWN_COMMISSION = 10;
    public static final int ACTIVE_GAME_EVENT = 12;
    public static final int RACE_CLASS = 14;
    public static final int LEVEL = 15;
    public static final int SPELL = 17;
    public static final int QUEST_NONE = 22;
    public static final int ITEM_WITH_BANK = 23;
    public static final int SKILL_BELOW = 29;
    public static final int REPUTATION_AT_MOST = 30;
    public static final int LAST_WAYPOINT = 33;
    public static final int GENDER = 35;
    public static final int DEAD_OR_AWAY = 36;
    public static final int CREATURE_IN_RANGE = 37;
    public static final int SPAWN_COUNT = 39;
    /** value1 = variable of the map, value2 = comparison, value3 = the number to compare with. */
    public static final int WORLDSTATE = 42;
    public static final int IS_IN_COMBAT = 43;

    public static final int FLAG_REVERSE = 1;
    public static final int FLAG_SWAP_TARGETS = 2;

    public boolean reversed() {
        return (flags & FLAG_REVERSE) != 0;
    }

    public boolean swapsTargets() {
        return (flags & FLAG_SWAP_TARGETS) != 0;
    }
}
