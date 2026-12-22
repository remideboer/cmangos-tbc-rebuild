package org.tbc.world.content;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntUnaryOperator;

/**
 * Display choice at spawn (cMaNGOS Creature::ChooseDisplayId + ObjectMgr::GetCreatureModelRandomGender).
 * Slots DisplayId1-4 with DisplayIdProbability1-4: weighted roll over the non-zero slots. Without
 * probabilities (old ModelId1-4 schema) or with all weights 0: an even pick over the non-zero slots.
 * Then a 50% chance for creature_model_info.modelid_other_gender.
 */
public final class CreatureDisplayPicker {
    /** n → a value in [0, n). */
    static final IntUnaryOperator RANDOM = n -> ThreadLocalRandom.current().nextInt(n);

    private CreatureDisplayPicker() {
    }

    public static int[] displays(CreatureTemplate t) {
        return new int[] {t.display(), t.display2(), t.display3(), t.display4()};
    }

    /** Display for one spawn; 0 only when no slot is set. */
    public static int choose(int[] displays, int[] chances, Map<Integer, Integer> otherGender, IntUnaryOperator rnd) {
        int base = chooseSlot(displays, chances, rnd);
        if (base == 0 || otherGender == null) {
            return base;
        }
        Integer other = otherGender.get(base);
        if (other != null && other != 0 && other != base && rnd.applyAsInt(2) == 0) {
            return other;
        }
        return base;
    }

    static int chooseSlot(int[] displays, int[] chances, IntUnaryOperator rnd) {
        int total = 0;
        int set = 0;
        for (int i = 0; i < displays.length; i++) {
            if (displays[i] != 0) {
                set++;
                total += weight(chances, i);
            }
        }
        if (set == 0) {
            return 0;
        }
        if (total <= 0) {
            int pick = rnd.applyAsInt(set);
            for (int d : displays) {
                if (d != 0 && pick-- == 0) {
                    return d;
                }
            }
        }
        int roll = rnd.applyAsInt(total);
        for (int i = 0; i < displays.length; i++) {
            if (displays[i] != 0) {
                int w = weight(chances, i);
                if (roll < w) {
                    return displays[i];
                }
                roll -= w;
            }
        }
        return 0;
    }

    /** Every display {@link #choose} can return. Empty = the entry has no usable display. */
    public static Set<Integer> candidates(int[] displays, int[] chances, Map<Integer, Integer> otherGender) {
        Set<Integer> out = new LinkedHashSet<>();
        int total = 0;
        for (int i = 0; i < displays.length; i++) {
            if (displays[i] != 0) {
                total += weight(chances, i);
            }
        }
        for (int i = 0; i < displays.length; i++) {
            if (displays[i] != 0 && (total <= 0 || weight(chances, i) > 0)) {
                out.add(displays[i]);
                Integer other = otherGender == null ? null : otherGender.get(displays[i]);
                if (other != null && other != 0) {
                    out.add(other);
                }
            }
        }
        return out;
    }

    private static int weight(int[] chances, int i) {
        return chances == null || i >= chances.length ? 0 : Math.max(0, chances[i]);
    }
}
