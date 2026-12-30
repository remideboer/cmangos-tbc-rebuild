package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.gm.GmMode;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL04-040..042: MovementHandler.cpp HandleMoverRelocation, a player below the world. */
class FallOutOfWorldTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account OTHER = new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86");
    private static final float X = -8950f;
    private static final float Y = -190f;
    /** Northshire, WorldSafeLocs 105: the nearest one. */
    private static final float GRAVE_X = -8935.33f;
    private static final float GRAVE_Y = -188.646f;
    private static final float GRAVE_Z = 80.4165f;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = enter(ACC, "Faller");
        p = client.session().player();
        p.zoneId = 12;
        client.clear();
    }

    /** TP-SL04-040 */
    @Test
    void fallingBelowTheWorldKillsAndBringsTheGhostToTheGraveyard() {
        int health = p.maxHealth();
        client.heartbeat(world, X, Y, -500.1f, 0f);

        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_ENVIRONMENTALDAMAGELOG));
        assertEquals(p.guid, log.getU64());
        assertEquals(2, log.getU8(), "the client knows a fall, not the void");
        assertEquals(health, log.getU32());
        assertEquals(0, log.getU32());
        assertEquals(0, log.getU32());
        assertEquals(0, log.remaining());
        assertTrue(p.ghost);
        assertAtTheGraveyard();
        assertReleaseLocation();
        assertEquals(1, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(X, p.corpse.x, 0.01f);
        assertEquals(0, p.deathTimerEndsAtMs, "no second release after six minutes");
        assertFalse(client.saw(Opcodes.SMSG_DURABILITY_DAMAGE_DEATH), "the void costs no durability");
    }

    /** TP-SL04-040 */
    @Test
    void exactlyAtTheLimitNothingHappens() {
        client.heartbeat(world, X, Y, -500f, 0f);
        assertTrue(p.alive());
        assertFalse(client.saw(Opcodes.SMSG_ENVIRONMENTALDAMAGELOG));
        assertFalse(client.saw(Opcodes.MSG_MOVE_TELEPORT_ACK));
    }

    /** TP-SL04-040: the client goes on falling until it has read the teleport. */
    @Test
    void theNextFallingPacketDoesNotKillAgain() {
        client.heartbeat(world, X, Y, -501f, 0f);
        var corpse = p.corpse;
        client.heartbeat(world, X, Y, -510f, 0f);
        assertEquals(1, Collections.frequency(client.opcodes, Opcodes.SMSG_ENVIRONMENTALDAMAGELOG));
        assertSame(corpse, p.corpse);
        assertAtTheGraveyard();
    }

    /** TP-SL04-041 */
    @Test
    void aGhostThatFallsComesBackToTheGraveyard() {
        DeathHandler.killPlayer(client.session(), world);
        client.handle(world, Opcodes.CMSG_REPOP_REQUEST, new byte[0]);
        assertTrue(p.ghost);
        var corpse = p.corpse;
        client.clear();

        client.heartbeat(world, X, Y, -600f, 0f);
        assertAtTheGraveyard();
        assertReleaseLocation();
        assertTrue(p.ghost);
        assertSame(corpse, p.corpse);
        assertFalse(client.saw(Opcodes.SMSG_ENVIRONMENTALDAMAGELOG));
    }

    /** TP-SL04-041: only the body moves, the player still has to release. */
    @Test
    void aBodyThatFallsLiesAtTheGraveyard() {
        DeathHandler.killPlayer(client.session(), world);
        client.clear();
        client.heartbeat(world, X, Y, -600f, 0f);
        assertAtTheGraveyard();
        assertFalse(p.alive());
        assertFalse(p.ghost);
        assertEquals(0, p.deathTimerEndsAtMs);
        client.handle(world, Opcodes.CMSG_REPOP_REQUEST, new byte[0]);
        assertTrue(p.ghost);
        assertNotNull(p.corpse);
    }

    /** TP-SL04-042 */
    @Test
    void aGameMasterIsMovedAlive() {
        GmMode.set(world, p, true);
        int health = p.health();
        client.clear();
        client.heartbeat(world, X, Y, -600f, 0f);
        assertAtTheGraveyard();
        assertEquals(health, p.health());
        assertFalse(p.ghost);
        assertFalse(client.saw(Opcodes.SMSG_ENVIRONMENTALDAMAGELOG));
        assertFalse(client.saw(Opcodes.SMSG_DEATH_RELEASE_LOC), "only for the dead");
    }

    /** TP-SL04-042: the acknowledgement of a knock back carries a position too. */
    @Test
    void anAcknowledgementBelowTheWorldCountsAsWell() {
        WowBuffer ack = new WowBuffer(64);
        ack.putU64(p.guid);
        ack.putU32(1);
        ack.putU32(0);
        ack.putU8(0);
        ack.putU32(0);
        ack.putFloat(X);
        ack.putFloat(Y);
        ack.putFloat(-700f);
        ack.putFloat(0f);
        ack.putU32(0);
        client.handle(world, Opcodes.CMSG_MOVE_KNOCK_BACK_ACK, ack.array());
        assertTrue(p.ghost);
        assertAtTheGraveyard();
    }

    /** TP-SL04-042: others see the damage and not a step under the ground; enemies let go. */
    @Test
    void othersSeeTheFallAndEnemiesLetGo() {
        WowClientDouble witness = enter(OTHER, "Witness");
        witness.session().player().relocate(p.x + 5, p.y, p.z, 0f);
        Creature kobold = world.objectMgr.spawnCreature(6, p.mapId, p.x + 2, p.y, p.z, 0f, world.scripts);
        world.map(p.mapId, p.instanceId).add(kobold);
        world.engage(kobold, p);
        assertEquals(p.guid, kobold.victim);
        witness.clear();

        client.heartbeat(world, p.x, p.y, -600f, 0f);
        assertTrue(witness.saw(Opcodes.SMSG_ENVIRONMENTALDAMAGELOG));
        assertFalse(witness.saw(Opcodes.MSG_MOVE_HEARTBEAT));
        assertEquals(0, kobold.victim);
    }

    private void assertAtTheGraveyard() {
        assertEquals(GRAVE_X, p.x, 0.01f);
        assertEquals(GRAVE_Y, p.y, 0.01f);
        assertEquals(GRAVE_Z, p.z, 0.01f);
        assertTrue(client.saw(Opcodes.MSG_MOVE_TELEPORT_ACK));
        byte[] move = client.payload(Opcodes.MSG_MOVE_TELEPORT_ACK);
        int at = WowClientDouble.skipPackedGuid(move, 0) + 4 + 4 + 1 + 4;
        assertEquals(GRAVE_X, WowClientDouble.floatle(move, at), 0.01f);
        assertEquals(GRAVE_Z, WowClientDouble.floatle(move, at + 8), 0.01f);
    }

    private void assertReleaseLocation() {
        byte[] loc = client.payload(Opcodes.SMSG_DEATH_RELEASE_LOC);
        assertEquals(0, WowClientDouble.u32le(loc, 0));
        assertEquals(GRAVE_X, WowClientDouble.floatle(loc, 4), 0.01f);
    }

    private WowClientDouble enter(Account account, String name) {
        WowClientDouble c = new WowClientDouble();
        c.connect(account);
        c.login(world, world.characters.create(account.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        return c;
    }
}
