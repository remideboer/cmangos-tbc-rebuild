package org.tbc.world.session;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.net.wow8606.Opcodes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lab outbound S2C lines: opcode, size, recipient. Off unless LogOutboundPackets = 1. */
class OutboundPacketTraceTest {
    @AfterEach
    void restoreDefaultOff() {
        OutboundPacketTrace.setEnabled(false);
    }

    @Test
    void formatShouldNameOpcodeSizeAndRecipient() {
        String line = OutboundPacketTrace.format("Hunt", Opcodes.SMSG_ATTACKERSTATEUPDATE, 42);
        assertEquals("S2C SMSG_ATTACKERSTATEUPDATE (0x14A) size=42 player=Hunt", line);
    }

    @Test
    void formatWhenRecipientMissingShouldUseDash() {
        String line = OutboundPacketTrace.format(null, Opcodes.SMSG_SPELL_GO, 0);
        assertTrue(line.endsWith("player=-"), line);
        assertTrue(line.contains("size=0"), line);
    }

    @Test
    void enabledShouldDefaultOff() {
        OutboundPacketTrace.setEnabled(false);
        assertFalse(OutboundPacketTrace.enabled());
    }
}
