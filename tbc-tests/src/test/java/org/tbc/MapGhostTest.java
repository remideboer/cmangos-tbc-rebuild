package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-190: who logged out is gone, also after a charge, and a fault with one player leaves the others alone. */
class MapGhostTest extends NpcScriptFixture {
    private static final int CHARGE = 990_901;
    private static final World.Account OTHER = new World.Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86");

    /** The map counts in squares of 100 yards. The charge ends in the next one. */
    @Test
    void aPlayerWhoChargedAndLoggedOutIsGoneForWhoComesNext() {
        toTheEdge(p, client);
        Creature foe = npc(MONSTER, 20f);
        spell(CHARGE, SpellEngine.EFFECT_CHARGE, 0, 1);
        p.spells.add(CHARGE);
        client.castSpell(world, CHARGE, 2, foe.guid);
        assertTrue(p.x > 0, "the charge crossed the edge");
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        client.session().logout(world, false);

        WowClientDouble next = enter(OTHER, "Next", 1);
        Player second = next.session().player();
        toTheEdge(second, next);

        assertEquals(0, map.nearbyPlayers(second, 90).size());
        assertDoesNotThrow(() -> next.heartbeat(world, second.x + 1, second.y, second.z, second.o));
    }

    @Test
    void aWalkAndAWordReachTheOthersPastSomeoneWithoutAConnection() {
        WowClientDouble mute = enter(OTHER, "Mute", 1);
        WowClientDouble friend = enter(new World.Account(3, "THIRD", new byte[40], 3, 1, "Win", "x86"), "Friend", 1);
        mute.session().player().session = null;
        friend.clear();

        client.heartbeat(world, p.x + 1, p.y, p.z, p.o);
        client.say(world, "hello");

        assertTrue(friend.saw(Opcodes.MSG_MOVE_HEARTBEAT));
        assertTrue(friend.saw(Opcodes.SMSG_MESSAGECHAT));
    }

    /** A packet that breaks the server costs its sender that packet, not the turn of everyone else. */
    @Test
    void aFaultOfOnePlayerLeavesTheTickOfTheOthersWhole() {
        WowClientDouble other = enter(OTHER, "Other", 1);
        WorldSession broken = new WorldSession(new PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
                throw new IllegalStateException("broken");
            }

            @Override
            public void close() {
            }
        }, 1);
        broken.injectAccount(ACC);
        world.addSession(broken);
        world.addSession(other.session());
        broken.queue(Opcodes.CMSG_PING, new byte[8]);
        other.session().queue(Opcodes.CMSG_QUERY_TIME, new byte[0]);

        assertThrows(RuntimeException.class, () -> world.tick(50), "the fault still reaches the log");

        assertTrue(other.saw(Opcodes.SMSG_QUERY_TIME_RESPONSE));
    }

    private void toTheEdge(Player who, WowClientDouble c) {
        c.heartbeat(world, -10f, who.y, who.z, 0f);
    }
}
