package org.tbc.e2e;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class FixedChanceTest {
    @Test
    void theSameNameGivesTheSameNumbers() {
        List<Integer> first = draw("6.249");
        ThreadLocalRandom.current().nextInt();
        assertEquals(first, draw("6.249"));
        assertNotEquals(first, draw("3.8"));
    }

    private static List<Integer> draw(String name) {
        FixedChance.from(name);
        return Stream.generate(() -> ThreadLocalRandom.current().nextInt(1000)).limit(20).toList();
    }
}
