package org.tbc.world.ai;

/** The brain of a totem, which stands still and never strikes. Its spells are up to {@code TotemCombat}. */
public final class TotemAI implements UnitAI {
    @Override
    public String aiName() {
        return "TotemAI";
    }

    @Override
    public boolean meleeEnabled() {
        return false;
    }
}
