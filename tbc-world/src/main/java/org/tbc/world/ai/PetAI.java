package org.tbc.world.ai;

/**
 * The brain of a pet that a player commands. It never starts a fight by itself; its orders are carried out by
 * {@code PetCombat}.
 */
public final class PetAI implements UnitAI {
    @Override
    public String aiName() {
        return "PetAI";
    }

    @Override
    public boolean aggroOnSight() {
        return false;
    }
}
