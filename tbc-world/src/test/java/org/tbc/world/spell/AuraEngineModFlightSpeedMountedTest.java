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
 * TP-SL26-309 — SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED (207).
 * CMaNGOS HandleAuraModIncreaseFlightSpeed → SetCanFly + UpdateSpeed(MOVE_FLIGHT) when mounted.
 */
class AuraEngineModFlightSpeedMountedTest {
    private static final SpellInfo MOUNTED_FLIGHT = new SpellInfo(
            999207, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED, 0, 0, 100, 100, 0f);

    @Test
    void applyAuraWhenMountedShouldSetCanFlyAndRaiseFlightSpeed() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        target.mount(12345, true);
        victim.last.clear();
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED));
        eng.apply(new Player(), target, MOUNTED_FLIGHT);
        assertTrue(target.hasAura(999207));
        WowBuffer fly = new WowBuffer(victim.last.get(Opcodes.SMSG_MOVE_SET_CAN_FLY));
        assertEquals(target.guid, fly.getPackedGuid());
        WowBuffer speed = new WowBuffer(victim.last.get(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE));
        assertEquals(target.guid, speed.getPackedGuid());
        speed.getU32();
        assertEquals(Speeds.BASE_FLIGHT_SPEED * 2.0f, speed.getFloat(), 0.001f);
        assertEquals(Speeds.BASE_FLIGHT_SPEED * 2.0f, target.speeds.flightSpeed(), 0.001f);
    }

    @Test
    void unapplyWhenMountedShouldUnsetCanFlyAndRestoreFlightSpeed() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        target.mount(12345, true);
        SpellEngine eng = new SpellEngine();
        eng.apply(new Player(), target, MOUNTED_FLIGHT);
        victim.last.clear();
        eng.auras().unapply(target, MOUNTED_FLIGHT);
        WowBuffer fly = new WowBuffer(victim.last.get(Opcodes.SMSG_MOVE_UNSET_CAN_FLY));
        assertEquals(target.guid, fly.getPackedGuid());
        WowBuffer speed = new WowBuffer(victim.last.get(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE));
        assertEquals(target.guid, speed.getPackedGuid());
        speed.getU32();
        assertEquals(Speeds.BASE_FLIGHT_SPEED, speed.getFloat(), 0.001f);
    }

    @Test
    void applyWhenDismountedShouldSetCanFlyButLeaveFlightSpeedBase() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        victim.last.clear();
        new SpellEngine().apply(new Player(), target, MOUNTED_FLIGHT);
        assertTrue(victim.last.containsKey(Opcodes.SMSG_MOVE_SET_CAN_FLY));
        assertEquals(Speeds.BASE_FLIGHT_SPEED, target.speeds.flightSpeed(), 0.001f);
        assertEquals(100, target.speeds.flightSpeedMountedPct());
    }

    @Test
    void applyWhenZeroOrMissingShouldNoOp() {
        new AuraEngine().apply(null, MOUNTED_FLIGHT);
        new AuraEngine().unapply(null, MOUNTED_FLIGHT);
        Player p = new Player();
        new AuraEngine().apply(p, new SpellInfo(
                999314, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED,
                0, 0, 0, 0, 0f));
        assertEquals(0, p.speeds.flightSpeedMountedPct());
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
