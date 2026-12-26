package org.tbc.world.entity;

/** How much a unit may still lose before the Seed of Corruption on it goes off. */
public final class Seed {
    private final int spell;
    private int left;
    private boolean resting;

    public Seed(int spell, int left) {
        this.spell = spell;
        this.left = left;
    }

    public int spell() {
        return spell;
    }

    /** What happens to the unit meanwhile does not count. */
    public void rest(boolean now) {
        resting = now;
    }

    void hurt(int damage) {
        left -= resting ? 0 : damage;
    }

    public boolean ripe() {
        return left <= 0;
    }
}
