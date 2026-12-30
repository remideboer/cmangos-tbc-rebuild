package org.tbc.world.spell;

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
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CMaNGOS Spell::SendSpellStart → SendMessageToSet. Nearby must see player SMSG_SPELL_START. */
class SpellStartBroadcastTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account WATCH =
            new Account(2, "WATCH", new byte[40], 3, 1, "Win", "x86");

    @Test
    void castHuntersMarkWhenNearbyShouldReceiveSpellStartFromCaster() {
        World world = World.inMemory();
        Sink casterSink = login(world, ACC, "Hunt", 3, Player.CLASS_HUNTER);
        Player hunter = casterSink.session.player();
        hunter.spells.add(SpellEngine.HUNTERS_MARK);
        hunter.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER1, 2000);
        hunter.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);

        Sink watch = login(world, WATCH, "Watch", 1, 1);
        Player watcher = watch.session.player();
        float ox = watcher.x;
        float oy = watcher.y;
        watcher.relocate(hunter.x + 2f, hunter.y, hunter.z, hunter.o);
        world.map(hunter.mapId, hunter.instanceId).reindex(watcher, ox, oy);

        Creature prey = world.objectMgr.spawnCreature(6, hunter.mapId, hunter.x + 2f, hunter.y, hunter.z,
                hunter.o, world.scripts);
        world.map(hunter.mapId, hunter.instanceId).add(prey);

        casterSink.clear();
        watch.clear();
        WowBuffer cast = new WowBuffer(24);
        cast.putU32(SpellEngine.HUNTERS_MARK);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.UNIT);
        cast.putPackedGuid(prey.guid);
        casterSink.session.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());

        assertTrue(casterSink.saw(Opcodes.SMSG_SPELL_START), "caster must see SMSG_SPELL_START");
        assertTrue(watch.saw(Opcodes.SMSG_SPELL_START), "nearby must see SMSG_SPELL_START");
        WowBuffer start = new WowBuffer(watch.last(Opcodes.SMSG_SPELL_START));
        assertEquals(hunter.guid, start.getPackedGuid());
        assertEquals(hunter.guid, start.getPackedGuid());
        assertEquals(SpellEngine.HUNTERS_MARK, start.getU32());
    }

    private static Sink login(World world, Account acc, String name, int race, int clazz) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(acc);
        Player created = world.characters.create(acc.id(), name, race, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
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
