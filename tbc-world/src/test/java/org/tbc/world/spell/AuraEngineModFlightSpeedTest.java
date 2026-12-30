package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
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
 * TP-SL26-308 — SPELL_AURA_MOD_FLIGHT_SPEED (206).
 * CMaNGOS HandleAuraModIncreaseFlightSpeed → UpdateSpeed(MOVE_FLIGHT) unmounted GetTotalAuraModifier.
 */
class AuraEngineModFlightSpeedTest {
    private static final SpellInfo FLIGHT = new SpellInfo(
            999206, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED, 0, 0, 100, 100, 0f);

    @Test
    void applyAuraWhenModFlightSpeedOnPlayerShouldSendForceFlightSpeedChange() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        assertTrue(new SpellEngine().auras().knownAura(AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED));
        new SpellEngine().apply(new Player(), target, FLIGHT);
        WowBuffer pkt = new WowBuffer(victim.last.get(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE));
        assertEquals(target.guid, pkt.getPackedGuid());
        assertEquals(0, pkt.getU32());
        assertEquals(Speeds.BASE_FLIGHT_SPEED * 2.0f, pkt.getFloat(), 0.001f);
        assertEquals(Speeds.BASE_FLIGHT_SPEED * 2.0f, target.speeds.flightSpeed(), 0.001f);
    }

    @Test
    void unapplyWhenModFlightSpeedOnPlayerShouldRestoreForceFlightSpeed() {
        World world = World.inMemory();
        Sink victim = login(world, "Victim");
        Player target = victim.session.player();
        SpellEngine eng = new SpellEngine();
        eng.apply(new Player(), target, FLIGHT);
        victim.last.clear();
        eng.auras().unapply(target, FLIGHT);
        WowBuffer pkt = new WowBuffer(victim.last.get(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE));
        assertEquals(target.guid, pkt.getPackedGuid());
        assertEquals(1, pkt.getU32());
        assertEquals(Speeds.BASE_FLIGHT_SPEED, pkt.getFloat(), 0.001f);
    }

    @Test
    void applyAuraWhenModFlightSpeedOnCreatureShouldSendSplineSetFlightSpeed() {
        Creature mob = new Creature();
        mob.guid = 0xF130000000000010L;
        Map<Integer, byte[]> last = new HashMap<>();
        mob.messageToSet = (opcode, payload) -> last.put(opcode, payload);
        new SpellEngine().apply(new Player(), mob, FLIGHT);
        WowBuffer pkt = new WowBuffer(last.get(Opcodes.SMSG_SPLINE_SET_FLIGHT_SPEED));
        assertEquals(mob.guid, pkt.getPackedGuid());
        assertEquals(Speeds.BASE_FLIGHT_SPEED * 2.0f, pkt.getFloat(), 0.001f);
    }

    @Test
    void applyWhenMountedShouldStoreButNotChangeFlightSpeed() {
        Player player = new Player();
        player.setHealth(100);
        player.mount(12345, true);
        new SpellEngine().apply(player, player, FLIGHT);
        assertEquals(100, player.speeds.flightSpeedPct());
        assertEquals(Speeds.BASE_FLIGHT_SPEED, player.speeds.flightSpeed(), 0.001f);
    }

    @Test
    void applyWhenTargetMissingOrZeroAmountShouldNoOp() {
        new AuraEngine().apply(null, FLIGHT);
        new AuraEngine().unapply(null, FLIGHT);
        Player p = new Player();
        new AuraEngine().apply(p, new SpellInfo(
                999313, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED,
                0, 0, 0, 0, 0f));
        assertEquals(Speeds.BASE_FLIGHT_SPEED, p.speeds.flightSpeed(), 0.001f);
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
