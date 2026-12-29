package org.tbc.world.tester;

import java.util.List;
import java.util.Map;

/**
 * One ready-made character of a test account, as written in {@code content/testers/*.yaml}.
 *
 * @param login account name in capitals; {@code TESTER} unless the file says otherwise
 * @param tests rows of the test list this character is for (shown in the log only)
 * @param npc   creature template entry to stand in front of; 0 = use {@code place}
 * @param xp    XP already earned in the level
 * @param skills value per profession, or of a weapon or defense that has to be below the maximum of the level
 * @param bar   spell ids for the main action bar, left to right
 * @param untrained knows only the weapons of its creation, not those of a weapon master
 * @param untaught knows only the spells of its creation and {@code spells}, nothing of its class trainer or class quests
 */
public record TestCharacter(String login, String name, String tests, int race, int clazz, int gender, int level,
                            int npc, float distance, Place place, int zone,
                            List<Integer> spells, List<Integer> bar,
                            List<Stack> items, int ammo, int money, int xp,
                            List<Integer> questsActive, List<Integer> questsComplete,
                            List<Integer> questsRewarded, Map<Integer, Integer> skills, boolean untrained,
                            boolean untaught) {

    public record Place(int map, float x, float y, float z, float o) {}

    /** {@code durability}: points left on the item, or {@link #WHOLE}. {@code property}: "of the Bear" and the like, 0 rolls one.
     * {@code carried}: in the backpack instead of worn. */
    public record Stack(int id, int count, int durability, int property, boolean carried) {
        static final int WHOLE = -1;
    }
}
