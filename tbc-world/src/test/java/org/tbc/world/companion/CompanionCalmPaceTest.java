package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.MovementInfo;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** docs/features/calm-pace.md: companions keep step with their player. */
class CompanionCalmPaceTest {
    private static final float BEHIND = 6f;

    /** How far its place is when the client of the player tells where it is. */
    private static float usual(float pace) {
        return pace / 2 + 1;
    }

    /** TP-SL34-1041: at the speed of the player, and faster only when it is behind. */
    @Test
    void aCompanionKeepsStep() {
        Player owner = new Player();
        owner.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD;
        assertEquals(7f, CompanionBehavior.followSpeed(owner, usual(7f)), 0.001f);
        assertEquals(8.4f, CompanionBehavior.followSpeed(owner, BEHIND), 0.001f);
        owner.footPace(4.75f / 7f);
        assertEquals(4.75f, CompanionBehavior.followSpeed(owner, usual(4.75f)), 0.001f);
        assertEquals(7f, CompanionBehavior.followSpeed(owner, BEHIND), 0.001f);
        owner.movement.moveFlags = MovementInfo.MOVEFLAG_BACKWARD;
        assertEquals(4.5f, CompanionBehavior.followSpeed(owner, usual(4.5f)), 0.001f);
        owner.movement.moveFlags |= MovementInfo.MOVEFLAG_SWIMMING;
        assertEquals(2.5f, CompanionBehavior.followSpeed(owner, usual(2.5f)), 0.001f);
        owner.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD | MovementInfo.MOVEFLAG_WALK_MODE;
        assertEquals(2.5f, CompanionBehavior.followSpeed(owner, BEHIND), 0.001f);
        owner.movement.moveFlags = 0;
        assertEquals(2.5f, CompanionBehavior.followSpeed(owner, 1f), 0.001f);
    }
}
