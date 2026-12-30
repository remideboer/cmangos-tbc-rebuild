package org.tbc.bdd.clientpath;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pilot client-path choreography for TP-SL17-026 — after same-map teleport S2C the
 * 8606 client answers MSG_MOVE_TELEPORT_ACK (raw guid + counter + time, no MovementInfo).
 */
class ClientPathRunnerTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @Test
    void loadWhenTeleportAckPathThenIdAndUiVisibleMatchExport() {
        ClientPath path = ClientPathLoader.load("client-paths/teleport-ack-same-map.path");
        assertEquals("teleport-ack-same-map", path.id());
        assertEquals("TP-SL17-026", path.tp());
        assertFalse(path.uiVisible());
        assertTrue(path.reactsTo(Opcodes.MSG_MOVE_TELEPORT_ACK));
        assertTrue(path.reactsTo(Opcodes.SMSG_NEW_WORLD));
    }

    @Test
    void loadWhenResourceMissingShouldThrow() {
        assertThrows(IllegalArgumentException.class,
                () -> ClientPathLoader.load("client-paths/does-not-exist.path"));
    }

    @Test
    void tpSl17TeleportAckPathWhenRepopThenGhostStaysAtSpiritHealer() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(
                ACC.id(), "Betpath", 10, ClasslessConfig.CLASS_CLASSLESS,
                0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();
        p.relocate(10381.6f, -6399.23f, 38.5306f, 3.74096f);
        p.setHealth(0);
        client.clear();
        WowBuffer repop = new WowBuffer(1);
        repop.putU8(0);
        client.handle(world, Opcodes.CMSG_REPOP_REQUEST, repop.array());
        assertTrue(client.saw(Opcodes.MSG_MOVE_TELEPORT_ACK));

        ClientPath path = ClientPathLoader.load("client-paths/teleport-ack-same-map.path");
        int sent = ClientPathRunner.react(client, world, path);
        assertTrue(sent >= 1, "client path should send at least teleport ACK");
        assertEquals(10458.5f, p.x, 0.5f);
        assertEquals(-6364.61f, p.y, 0.5f);
        assertEquals(39.7907f, p.z, 0.5f);
    }
}
