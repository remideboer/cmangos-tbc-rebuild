package org.tbc.world.ai;

/**
 * The brain of a guard: attacks enemies on sight and fights hand to hand. All of it is the default of {@link UnitAI}.
 */
public final class GuardAI implements UnitAI {
    @Override
    public String aiName() {
        return "GuardAI";
    }
}
