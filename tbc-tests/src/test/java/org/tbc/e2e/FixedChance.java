package org.tbc.e2e;

import java.lang.reflect.Field;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The world takes every chance from {@link ThreadLocalRandom}, which cannot be seeded by its own methods. With a fixed start a
 * rehearsal goes the same way every time, so that a red one is a finding and not bad luck.
 */
final class FixedChance {
    private FixedChance() {}

    /** From here on this thread draws the same numbers after the same name. */
    static void from(String name) {
        ThreadLocalRandom.current(); // the first use of a thread picks a seed of its own
        try {
            Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) field.get(null);
            unsafe.putLong(Thread.currentThread(), unsafe.objectFieldOffset(Thread.class.getDeclaredField("threadLocalRandomSeed")),
                    0x9E3779B97F4A7C15L * (name.hashCode() + 1L));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("this Java keeps the seed of a thread somewhere else", e);
        }
    }
}
