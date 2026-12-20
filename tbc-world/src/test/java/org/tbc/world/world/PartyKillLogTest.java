package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CMaNGOS Unit::Kill — SMSG_PARTYKILLLOG two raw GUIDs to the responsible player. */
class PartyKillLogTest {
    private static final World.Account ACC =
            new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @Test
    void meleeKillWhenCreatureDiesShouldSendPartyKillLogRawGuids() {
        World world = World.inMemory();
        Sink sink = login(world);
        Player hunter = sink.session.player();
        Creature prey = world.objectMgr.spawnCreature(6, hunter.mapId, hunter.x + 2f, hunter.y, hunter.z,
                hunter.o, world.scripts);
        world.map(hunter.mapId, hunter.instanceId).add(prey);
        prey.relocate(hunter.x + 2f, hunter.y, hunter.z, hunter.o + (float) Math.PI);
        prey.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1);
        prey.setHealth(1);
        hunter.relocate(hunter.x, hunter.y, hunter.z, 0f);
        world.map(hunter.mapId, hunter.instanceId).reindex(prey, prey.x, prey.y);

        sink.clear();
        WowBuffer sel = new WowBuffer(8);
        sel.putU64(prey.guid);
        sink.session.handle(world, Opcodes.CMSG_SET_SELECTION, sel.array());
        WowBuffer atk = new WowBuffer(8);
        atk.putU64(prey.guid);
        sink.session.handle(world, Opcodes.CMSG_ATTACKSWING, atk.array());

        for (int i = 0; i < 80 && prey.alive(); i++) {
            world.advanceMs(50);
            sink.session.tick(world, 50);
            world.tick(50);
        }

        assertFalse(prey.alive(), "melee must kill 1 HP prey");
        assertTrue(sink.saw(Opcodes.SMSG_PARTYKILLLOG), "must send SMSG_PARTYKILLLOG");
        WowBuffer log = new WowBuffer(sink.last(Opcodes.SMSG_PARTYKILLLOG));
        assertEquals(hunter.guid, log.getU64());
        assertEquals(prey.guid, log.getU64());
        assertEquals(0, log.remaining());
        assertEquals(16, sink.last(Opcodes.SMSG_PARTYKILLLOG).length);
    }

    private static Sink login(World world) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Hunt", 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        world.addSession(s);
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> payloads = new ArrayList<>();
        WorldSession session;

        void clear() {
            ops.clear();
            payloads.clear();
        }

        boolean saw(int opcode) {
            return ops.contains(opcode);
        }

        byte[] last(int opcode) {
            for (int i = ops.size() - 1; i >= 0; i--) {
                if (ops.get(i) == opcode) {
                    return payloads.get(i);
                }
            }
            return new byte[0];
        }

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            payloads.add(payload == null ? new byte[0] : payload);
        }

        @Override
        public void close() {
        }
    }
}
