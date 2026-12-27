package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-791 (D-53): the server measures an auto attack as the client measures an ability, height included. */
class SlopeReachTest extends NpcScriptFixture {
    private Creature foe;

    @BeforeEach
    void foeUpTheSlope() {
        world.addSession(client.session());
        foe = npc(PACK, 4f);
    }

    @Test
    void aFoeUpTheSlopeIsOutOfRangeForAnAutoAttackToo() {
        foe.relocate(foe.x, foe.y, p.z + 4f, foe.o);
        client.attackSwing(world, foe.guid);
        assertTrue(client.saw(Opcodes.SMSG_ATTACKSWING_NOTINRANGE));
        client.session().tick(world, 100);
        assertEquals(HEALTH, foe.health());
        assertTrue(packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).isEmpty());
    }

    @Test
    void aFoeOnAGentleSlopeIsHit() {
        foe.relocate(foe.x, foe.y, p.z + 2f, foe.o);
        client.attackSwing(world, foe.guid);
        assertFalse(client.saw(Opcodes.SMSG_ATTACKSWING_NOTINRANGE));
        client.session().tick(world, 100);
        assertFalse(packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).isEmpty());
    }
}
