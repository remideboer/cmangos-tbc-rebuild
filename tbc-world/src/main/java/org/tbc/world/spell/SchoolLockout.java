package org.tbc.world.spell;

/** WorldObject::m_lockoutMap: the schools a unit cannot cast from after an interrupt, each until its own time. */
public final class SchoolLockout {
    private static final int SCHOOLS = 7;
    private final long[] untilMs = new long[SCHOOLS];

    /** A lockout that still runs stays as it is, also when the new one would last longer. */
    public void lock(int schoolMask, int durationMs, long nowMs) {
        for (int i = 0; i < SCHOOLS; i++) {
            if ((schoolMask & 1 << i) != 0 && untilMs[i] <= nowMs) {
                untilMs[i] = nowMs + durationMs;
            }
        }
    }

    public boolean blocks(int schoolMask, long nowMs) {
        for (int i = 0; i < SCHOOLS; i++) {
            if ((schoolMask & 1 << i) != 0 && untilMs[i] > nowMs) {
                return true;
            }
        }
        return false;
    }
}
