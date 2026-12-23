package org.tbc.world.entity;

/**
 * Running total of the heals that landed on a unit, overhealing included. CMaNGOS Unit::DealHeal
 * logs the full amount, while the health bar only shows what fitted. A cast compares the total
 * before and after itself.
 */
public final class HealsTaken {
    private int total;
    private int crits;

    public void add(int amount, boolean critical) {
        total += amount;
        if (critical) {
            crits++;
        }
    }

    public Mark mark() {
        return new Mark(total, crits);
    }

    public int since(Mark mark) {
        return total - mark.total;
    }

    public boolean critSince(Mark mark) {
        return crits != mark.crits;
    }

    public record Mark(int total, int crits) {
    }
}
