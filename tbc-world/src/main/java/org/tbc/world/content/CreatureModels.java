package org.tbc.world.content;

import java.util.HashMap;
import java.util.Map;

/** Per-entry spawn data outside the main creature_template query: model info, display chances, unit flags. */
public final class CreatureModels {
    /** creature_model_info modelid → combat_reach. */
    public final Map<Integer, Float> combatReach = new HashMap<>();
    /** creature_template DisplayIdProbability1-4 by entry; absent = old ModelId schema (even pick). */
    public final Map<Integer, int[]> displayChances = new HashMap<>();
    /** creature_model_info modelid → modelid_other_gender (non-zero only). */
    public final Map<Integer, Integer> otherGender = new HashMap<>();
    /** creature_template UnitFlags by entry (non-zero only). */
    public final Map<Integer, Integer> unitFlags = new HashMap<>();
    /** creature_template StaticFlags1 by entry (non-zero only). */
    public final Map<Integer, Integer> staticFlags = new HashMap<>();
    /** creature_template DynamicFlags by entry (non-zero only). */
    public final Map<Integer, Integer> dynamicFlags = new HashMap<>();
}
