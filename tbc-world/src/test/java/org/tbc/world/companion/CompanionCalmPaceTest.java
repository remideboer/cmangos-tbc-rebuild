package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.MovementInfo;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** docs/features/calm-pace.md: companions keep step with their player. */
class CompanionCalmPaceTest {
    private static final float NEAR = 1f;
    private static final float BEHIND = 6f;

    /** TP-SL34-1041: next to the player at its speed, at full speed to catch up, and as before when it hurries. */
    @Test
    void aCompanionKeepsStep() {
        Player owner = new Player();
        owner.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD;
        assertEquals(7f, CompanionBehavior.followSpeed(owner, NEAR), 0.001f);
        owner.footPace(4.75f / 7f);
        assertEquals(4.75f, CompanionBehavior.followSpeed(owner, NEAR), 0.001f);
        assertEquals(7f, CompanionBehavior.followSpeed(owner, BEHIND), 0.001f);
        owner.movement.moveFlags |= MovementInfo.MOVEFLAG_WALK_MODE;
        assertEquals(2.5f, CompanionBehavior.followSpeed(owner, NEAR), 0.001f);
    }
}
