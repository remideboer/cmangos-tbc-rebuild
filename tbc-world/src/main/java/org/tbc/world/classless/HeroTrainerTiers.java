package org.tbc.world.classless;

import java.util.Map;
import java.util.TreeMap;

/** The highest trainer tier a Hero bought, per trainer class. Empty for ordinary classes. */
public final class HeroTrainerTiers {
    private final Map<Integer, Integer> byClass = new TreeMap<>();

    /** 0 when nothing was bought for this class. */
    public int bought(int trainerClass) {
        return byClass.getOrDefault(trainerClass, 0);
    }

    public void open(int trainerClass, int tier) {
        byClass.merge(trainerClass, tier, Math::max);
    }

    public Map<Integer, Integer> all() {
        return Map.copyOf(byClass);
    }

    public void replaceWith(Map<Integer, Integer> tiers) {
        byClass.clear();
        byClass.putAll(tiers);
    }
}
