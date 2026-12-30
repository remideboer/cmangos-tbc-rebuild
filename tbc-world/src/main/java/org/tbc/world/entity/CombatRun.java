package org.tbc.world.entity;

/** What {@code RunInCombat} remembers of one player between two steps of the world. docs/features/run-in-combat.md */
public final class CombatRun {
    /** What the client still has to be told. */
    public enum Change {
        NONE, RUN, WALK
    }

    /** The checkbox in the game. */
    public boolean wanted = true;
    public boolean fighting;
    public Change next = Change.NONE;
    /** It runs because of the fight, and walks again after it. */
    public boolean walkedBefore;
}
