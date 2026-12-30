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
 * TP-SL26-313 — SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING (211).
 * CMaNGOS UpdateSpeed(MOVE_FLIGHT) mounted GetMaxPositiveAuraModifier non_stack_bonus.
 */
class AuraEngineModFlightSpeedMountedNotStackingTest {
    private static final SpellInfo NOT_STACK = new SpellInfo(
            999211, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING, 0, 0, 100, 100, 0f);

    @Test
    void applyAuraWhenMountedNotStackingShouldRaiseMountedFlightSpeed() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        target.mount(12345, true);
        victim.last.clear();
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING));
        eng.apply(new Player(), target, NOT_STACK);
        assertTrue(target.hasAura(999211));
        WowBuffer pkt = new WowBuffer(victim.last.get(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE));
        assertEquals(target.guid, pkt.getPackedGuid());
        pkt.getU32();
        assertEquals(Speeds.BASE_FLIGHT_SPEED * 2.0f, pkt.getFloat(), 0.001f);
    }

    @Test
    void unapplyWhenMountedNotStackingShouldRestoreBase() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        target.mount(12345, true);
        SpellEngine eng = new SpellEngine();
        eng.apply(new Player(), target, NOT_STACK);
        victim.last.clear();
        eng.auras().unapply(target, NOT_STACK);
        WowBuffer pkt = new WowBuffer(victim.last.get(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE));
        pkt.getPackedGuid();
        pkt.getU32();
        assertEquals(Speeds.BASE_FLIGHT_SPEED, pkt.getFloat(), 0.001f);
    }

    @Test
    void applyWhenDismountedShouldStoreButNotChangeFlightSpeed() {
        Player player = new Player();
        new SpellEngine().apply(player, player, NOT_STACK);
        assertEquals(100, player.speeds.flightSpeedMountedNotStackingPct());
        assertEquals(Speeds.BASE_FLIGHT_SPEED, player.speeds.flightSpeed(), 0.001f);
    }

    @Test
    void applyWhenZeroOrMissingShouldNoOp() {
        new AuraEngine().apply(null, NOT_STACK);
        new AuraEngine().unapply(null, NOT_STACK);
        Player p = new Player();
        new AuraEngine().apply(p, new SpellInfo(
                999318, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING,
                0, 0, 0, 0, 0f));
        assertEquals(0, p.speeds.flightSpeedMountedNotStackingPct());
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
