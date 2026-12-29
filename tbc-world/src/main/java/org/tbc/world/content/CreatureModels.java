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
    /** creature_template UnitClass by entry. */
    public final Map<Integer, Integer> unitClasses = new HashMap<>();
    /** creature_template StaticFlags1 by entry (non-zero only). */
    public final Map<Integer, Integer> staticFlags = new HashMap<>();
    /** creature_template InteractionPauseTimer where it is not -1: how long it stands still for a talk, 0 for not at all. */
    public final Map<Integer, Integer> talkPauseMs = new HashMap<>();
    /** creature_template DynamicFlags by entry (non-zero only). */
    public final Map<Integer, Integer> dynamicFlags = new HashMap<>();
    /** creature_addon and creature_template_addon: pose, mount, emote and auras. */
    public final CreatureAddons addons = new CreatureAddons();
    /** Magic resistances and the school of white blows. */
    public final CreatureElements elements = new CreatureElements();
    /** Names for demons. */
    public final PetNames petNames = new PetNames();
    /** Armor by entry, before {@link #armorRate} (non-zero only). */
    public final Map<Integer, Integer> armor = new HashMap<>();
    /** mangosd.conf Rate.Creature.Armor: 1 is the CMaNGOS value, 0 takes armor off every creature. */
    public float armorRate = 1f;

    /** A config rate; anything that is not a number of 0 or more counts as 1. */
    public static float rate(String text) {
        try {
            float rate = Float.parseFloat(text.trim());
            return rate >= 0f && Float.isFinite(rate) ? rate : 1f;
        } catch (NumberFormatException e) {
            return 1f;
        }
    }

    int armorOf(int entry) {
        return Math.round(armor.getOrDefault(entry, 0) * armorRate);
    }
}
