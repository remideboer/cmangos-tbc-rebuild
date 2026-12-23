package org.tbc.world.ecology;

import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.function.IntPredicate;

/**
 * Who is missing from a habitat, and how long until the next one returns. No world, no clock of its own:
 * the caller says how much time passed. The clock only runs while somebody is missing.
 */
public final class HabitatPopulation {
    private final HabitatSpec spec;
    private final TreeSet<Integer> missing = new TreeSet<>();
    private long nextInMs;

    public HabitatPopulation(HabitatSpec spec) {
        this.spec = spec;
        this.nextInMs = spec.recoveryMs();
    }

    /** Back from storage. Spawns that left the habitat are dropped. */
    public void restore(Collection<Integer> wasMissing, long wasNextInMs) {
        missing.clear();
        wasMissing.stream().filter(spec.spawns()::contains).forEach(missing::add);
        nextInMs = missing.isEmpty() ? spec.recoveryMs() : Math.clamp(wasNextInMs, 0, spec.recoveryMs());
    }

    /** @return false when it was already missing or does not live here */
    public boolean died(int spawn) {
        return spec.spawns().contains(spawn) && missing.add(spawn);
    }

    /** Time passes. A return that is due waits at 0 until {@link #recover} finds a place. */
    public void advance(long ms) {
        if (!missing.isEmpty()) {
            nextInMs = Math.max(0, nextInMs - Math.max(0, ms));
        }
    }

    public boolean due() {
        return !missing.isEmpty() && nextInMs == 0;
    }

    /** The first missing spawn that may return now, or 0. The clock starts again for the next one. */
    public int recover(IntPredicate mayReturn) {
        for (int spawn : missing) {
            if (mayReturn.test(spawn)) {
                missing.remove(spawn);
                nextInMs = spec.recoveryMs();
                return spawn;
            }
        }
        return 0;
    }

    /** Time that passed while the world was off: whole intervals bring one back each. */
    public void catchUp(long ms) {
        long left = Math.max(0, ms);
        while (!missing.isEmpty() && left >= nextInMs) {
            left -= nextInMs;
            recover(spawn -> true);
        }
        advance(left);
    }

    public HabitatSpec spec() {
        return spec;
    }

    public List<Integer> missing() {
        return List.copyOf(missing);
    }

    public boolean isMissing(int spawn) {
        return missing.contains(spawn);
    }

    public int alive() {
        return spec.spawns().size() - missing.size();
    }

    public long nextInMs() {
        return nextInMs;
    }
}
