package org.tbc.world.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A follow body blocked by geometry (bridge rail, slot over water) recovers to the owner. */
class CompanionFollowStuckTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @AfterEach
    void reset() {
        CompanionConfig.reset();
    }

    @Test
    void blockedFollowShouldStopOnceThenPlaceTheBodyAtTheOwnerAfterTheStuckWindow() {
        World world = World.inMemory();
        List<byte[]> moves = new ArrayList<>();
        Player owner = login(world, moves);
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Companion c = owner.companion;
        Creature body = c.worldBody();
        body.relocate(owner.x + 20f, owner.y, owner.z - 6f, 0f);
        moves.clear();

        CompanionBehavior.stopFollowAtGeometry(world, owner, body, c);
        assertTrue(c.followBlocked);
        assertEquals(1, moves.size(), "one stop to the client");
        world.advanceMs(1000);
        CompanionBehavior.stopFollowAtGeometry(world, owner, body, c);
        assertEquals(1, moves.size(), "no spam while blocked");
        assertEquals(owner.x + 20f, body.x, 1e-3);

        world.advanceMs(CompanionBehavior.FOLLOW_STUCK_MS);
        CompanionBehavior.stopFollowAtGeometry(world, owner, body, c);
        assertEquals(owner.x, body.x, 1e-3);
        assertEquals(owner.z, body.z, 1e-3);
        assertFalse(c.followBlocked);
        assertEquals(2, moves.size(), "stop spline from the new position");
    }

    @Test
    void unstickShouldWaitInCombatAndNextToTheOwner() {
        World world = World.inMemory();
        Player owner = login(world, new ArrayList<>());
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Companion c = owner.companion;
        Creature body = c.worldBody();

        body.relocate(owner.x + 2f, owner.y, owner.z, 0f);
        assertFalse(CompanionBehavior.unstickToOwner(world, owner, body, c), "close enough");
        body.relocate(owner.x + 20f, owner.y, owner.z, 0f);
        body.inCombat = true;
        assertFalse(CompanionBehavior.unstickToOwner(world, owner, body, c), "not during a fight");
        body.inCombat = false;
        assertTrue(CompanionBehavior.unstickToOwner(world, owner, body, c));
    }

    private static Player login(World world, List<byte[]> moves) {
        WorldSession s = new WorldSession(new PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
                if (opcode == Opcodes.SMSG_MONSTER_MOVE) {
                    moves.add(payload);
                }
            }

            @Override
            public void close() {
            }
        }, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        return s.player();
    }
}
