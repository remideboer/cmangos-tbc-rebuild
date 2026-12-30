package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Speeds;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-311 — SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING (209).
 * CMaNGOS UpdateSpeed(MOVE_FLIGHT) mounted GetTotalAuraMultiplier.
 */
class AuraEngineModFlightSpeedMountedStackingTest {
    private static final SpellInfo STACKING = new SpellInfo(
            999209, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING, 0, 0, 50, 50, 0f);

    @Test
    void applyAuraWhenMountedStackingShouldMultiplyMountedFlightSpeed() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        target.mount(12345, true);
        victim.last.clear();
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING));
        eng.apply(new Player(), target, STACKING);
        assertTrue(target.hasAura(999209));
        WowBuffer pkt = new WowBuffer(victim.last.get(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE));
        assertEquals(target.guid, pkt.getPackedGuid());
        pkt.getU32();
        assertEquals(Speeds.BASE_FLIGHT_SPEED * 1.5f, pkt.getFloat(), 0.001f);
    }

    @Test
    void unapplyWhenMountedStackingShouldRestoreBase() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        target.mount(12345, true);
        SpellEngine eng = new SpellEngine();
        eng.apply(new Player(), target, STACKING);
        victim.last.clear();
        eng.auras().unapply(target, STACKING);
        WowBuffer pkt = new WowBuffer(victim.last.get(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE));
        pkt.getPackedGuid();
        pkt.getU32();
        assertEquals(Speeds.BASE_FLIGHT_SPEED, pkt.getFloat(), 0.001f);
    }

    @Test
    void applyWhenDismountedShouldStoreButNotChangeFlightSpeed() {
        Player player = new Player();
        new SpellEngine().apply(player, player, STACKING);
        assertEquals(1.5f, player.speeds.flightSpeedMountedStackingMultiplier(), 0.001f);
        assertEquals(Speeds.BASE_FLIGHT_SPEED, player.speeds.flightSpeed(), 0.001f);
    }

    @Test
    void applyWhenZeroOrMissingShouldNoOp() {
        new AuraEngine().apply(null, STACKING);
        new AuraEngine().unapply(null, STACKING);
        Player p = new Player();
        new AuraEngine().apply(p, new SpellInfo(
                999316, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, p.speeds.flightSpeedMountedStackingMultiplier(), 0.001f);
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86"));
        Player created = world.characters.create(1, name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.last.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
