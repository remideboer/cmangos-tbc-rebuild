package org.tbc.world.instance;

import org.tbc.world.ai.UnitAI;

/** An NPC of a dungeon scene: it hits back, but starts no fight. */
final class DefensiveAI implements UnitAI {
    @Override
    public String aiName() {
        return "ScriptedAI";
    }

    @Override
    public boolean aggroOnSight() {
        return false;
    }
}
