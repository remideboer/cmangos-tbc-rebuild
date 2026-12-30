package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CMaNGOS Unit::SendEnergizeSpellLog — packed victim, packed caster, spell, powerType, amount. */
class SpellEnergizeLogTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    /** Blood Elf Arcane Torrent — SpellBuiltinSeed EFFECT_ENERGIZE. */
    private static final int ARCANE_TORRENT = 28730;

    @Test
    void castArcaneTorrentWhenManaMissingShouldSendEnergizeLog() {
        World world = World.inMemory();
        Sink sink = login(world);
        Player hunter = sink.session.player();
        hunter.spells.add(ARCANE_TORRENT);
        hunter.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        hunter.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        sink.clear();

        WowBuffer cast = new WowBuffer(16);
        cast.putU32(ARCANE_TORRENT);
        cast.putU8(1);
        cast.putU32(0);
        sink.session.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());

        assertTrue(sink.saw(Opcodes.SMSG_SPELLENERGIZELOG), "must send SMSG_SPELLENERGIZELOG");
        WowBuffer log = new WowBuffer(sink.last(Opcodes.SMSG_SPELLENERGIZELOG));
        assertEquals(hunter.guid, log.getPackedGuid());
        assertEquals(hunter.guid, log.getPackedGuid());
        assertEquals(ARCANE_TORRENT, log.getU32());
        assertEquals(Player.POWER_MANA, log.getU32());
        assertEquals(10, log.getU32());
        assertEquals(0, log.remaining());
        assertEquals(10, hunter.power());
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
