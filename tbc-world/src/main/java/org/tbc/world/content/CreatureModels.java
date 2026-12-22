package org.tbc.world.content;

import java.util.HashMap;
import java.util.Map;

/** Model data for spawns: creature_model_info and the template display probabilities. */
public final class CreatureModels {
    /** creature_model_info modelid → combat_reach. */
    public final Map<Integer, Float> combatReach = new HashMap<>();
    /** creature_template DisplayIdProbability1-4 by entry; absent = old ModelId schema (even pick). */
    public final Map<Integer, int[]> displayChances = new HashMap<>();
    /** creature_model_info modelid → modelid_other_gender (non-zero only). */
    public final Map<Integer, Integer> otherGender = new HashMap<>();
}
