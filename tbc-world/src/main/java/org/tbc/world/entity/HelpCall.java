package org.tbc.world.entity;

import java.util.List;

/** How far a creature is with bringing its friends into the fight it is in. */
public final class HelpCall {
    /** When its fight began, 0 outside a fight. */
    public long sinceMs;
    /** It was called itself, or its group already is on the way: it does not call again. */
    public boolean quiet;
    /** The friends that heard it when it was attacked, until they are asked to come. */
    public List<Creature> heard = List.of();
    public boolean called;
    public long nextLookMs;
    /** The one it walks behind (creature_linking), the way that one last went, and when it walks on. */
    public Creature leader;
    public float leaderHeading = Float.NaN;
    public long nextWalkMs;

    public void fightOver() {
        sinceMs = 0;
        quiet = false;
        called = false;
        heard = List.of();
    }
}
