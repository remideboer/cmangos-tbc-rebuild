package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.IntUnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Display choice at spawn: 1-4 slots, probabilities, empty slots, other-gender model. */
class CreatureDisplayPickerTest {
    private static final Map<Integer, Integer> NO_GENDER = Map.of();

    private static Set<Integer> roll(int[] displays, int[] chances, Map<Integer, Integer> gender, int times) {
        Random r = new Random(42);
        IntUnaryOperator rnd = r::nextInt;
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < times; i++) {
            int d = CreatureDisplayPicker.choose(displays, chances, gender, rnd);
            assertTrue(d != 0, "picked 0");
            seen.add(d);
        }
        return seen;
    }

    @Test
    void chooseWhenOneSlotShouldAlwaysPickIt() {
        assertEquals(Set.of(617), roll(new int[] {617, 0, 0, 0}, new int[] {100, 0, 0, 0}, NO_GENDER, 200));
        assertEquals(Set.of(617), roll(new int[] {617, 0, 0, 0}, null, NO_GENDER, 200));
    }

    @Test
    void chooseWhenFourSlotsWithProbabilitiesShouldPickEachWeightedSlot() {
        int[] d = {11, 22, 33, 44};
        assertEquals(Set.of(11, 22, 33, 44), roll(d, new int[] {25, 25, 25, 25}, NO_GENDER, 2000));
    }

    @Test
    void chooseWhenSlotHasZeroProbabilityShouldNeverPickIt() {
        // Defias Cutpurse: 2361 / 2362 with 0 / 100
        assertEquals(Set.of(2362), roll(new int[] {2361, 2362, 0, 0}, new int[] {0, 100, 0, 0}, NO_GENDER, 500));
    }

    @Test
    void chooseWhenEmptySlotsBetweenShouldOnlyPickSetSlots() {
        Set<Integer> seen = roll(new int[] {0, 5, 0, 7}, new int[] {50, 50, 0, 50}, NO_GENDER, 2000);
        assertEquals(Set.of(5, 7), seen);
    }

    @Test
    void chooseWhenNoProbabilitiesShouldPickEvenlyFromSetSlots() {
        Set<Integer> seen = roll(new int[] {3, 0, 4, 0}, null, NO_GENDER, 500);
        assertEquals(Set.of(3, 4), seen);
        assertEquals(Set.of(3, 4), roll(new int[] {3, 0, 4, 0}, new int[] {0, 0, 0, 0}, NO_GENDER, 500));
    }

    @Test
    void chooseWhenOtherGenderModelShouldPickBothModels() {
        Set<Integer> seen = roll(new int[] {2361, 2362, 0, 0}, new int[] {0, 100, 0, 0}, Map.of(2362, 2361), 500);
        assertEquals(Set.of(2361, 2362), seen);
    }

    @Test
    void chooseWhenNoSlotSetShouldReturnZero() {
        assertEquals(0, CreatureDisplayPicker.choose(new int[] {0, 0, 0, 0}, null, NO_GENDER, n -> 0));
    }

    @Test
    void chosenDisplayShouldAlwaysComeFromTheCandidateSet() {
        Random r = new Random(7);
        for (int i = 0; i < 500; i++) {
            int[] d = new int[4];
            int[] p = new int[4];
            for (int s = 0; s < 4; s++) {
                d[s] = r.nextInt(3) == 0 ? 0 : 1 + r.nextInt(20);
                p[s] = r.nextInt(3) == 0 ? 0 : r.nextInt(100);
            }
            Map<Integer, Integer> g = Map.of(1, 21, 2, 22);
            Set<Integer> cands = CreatureDisplayPicker.candidates(d, p, g);
            int pick = CreatureDisplayPicker.choose(d, p, g, r::nextInt);
            if (cands.isEmpty()) {
                assertEquals(0, pick);
            } else {
                assertTrue(cands.contains(pick), pick + " not in " + cands);
            }
        }
    }

    @Test
    void invalidEntriesShouldListEntriesWithoutAPickableOrKnownDisplay() {
        Map<Integer, CreatureTemplate> templates = Map.of(
                1, new CreatureTemplate(1, "ok", 617, 7, 100, 1, 0, "", "", 0),
                2, new CreatureTemplate(2, "none", 0, 7, 100, 1, 0, "", "", 0),
                3, new CreatureTemplate(3, "unknown model", 99999, 7, 100, 1, 0, "", "", 0));
        assertEquals(List.of(2), CreatureDisplayCheck.invalidEntries(templates, Map.of(), NO_GENDER, null));
        assertEquals(List.of(2, 3), CreatureDisplayCheck.invalidEntries(templates, Map.of(), NO_GENDER, Set.of(617)));
    }
}
