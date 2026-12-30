package org.tbc.world.ai;

/** The brain of a creature that does nothing: it neither attacks nor strikes back. */
public final class NullCreatureAI implements UnitAI {
    @Override
    public String aiName() {
        return "NullAI";
    }

    @Override
    public boolean meleeEnabled() {
        return false;
    }
}
