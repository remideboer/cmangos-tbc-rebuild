package org.tbc.world.ai;

/** The brain of a helper that a player does not command. It never starts a fight by itself. */
public final class GuardianAI implements UnitAI {
    @Override
    public String aiName() {
        return "GuardianAI";
    }

    @Override
    public boolean aggroOnSight() {
        return false;
    }
}
