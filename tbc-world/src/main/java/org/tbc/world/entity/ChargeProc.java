package org.tbc.world.entity;

/** What a unit remembers while it carries an aura that acts when it is hurt, such as Prayer of Mending. */
public final class ChargeProc {
    private final int amount;
    private int hurt;
    private boolean fresh = true;

    public ChargeProc(int amount) {
        this.amount = amount;
    }

    /** What the spell was worth when it was cast. */
    public int amount() {
        return amount;
    }

    void hurt(int damage) {
        hurt += damage;
    }

    /** Health lost to others since the last call. */
    public int takeHurt() {
        int damage = hurt;
        hurt = 0;
        return damage;
    }

    /** True once: the aura has just been put here. */
    public boolean takeFresh() {
        boolean first = fresh;
        fresh = false;
        return first;
    }
}
