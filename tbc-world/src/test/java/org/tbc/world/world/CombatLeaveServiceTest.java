package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization: duel opponent blocks leave; empty map is a no-op. */
class CombatLeaveServiceTest {
    @Test
    void dropWithoutHostilesWhenDuelOpponentShouldKeepCombatFlag() {
        World world = World.inMemory();
        Combat combat = new Combat(MeleeTable.alwaysHit(), () -> 0.0);
        GameMap map = world.map(0, 0);
        Player a = new Player();
        Player b = new Player();
        a.duel.duelOpponent = b;
        a.inCombat = true;
        a.setInt(UpdateFields.UNIT_FIELD_FLAGS, 0);
        map.add(a);
        CombatLeaveService.dropWithoutHostiles(world, List.of(map), combat);
        assertTrue(a.inCombat);
    }

    @Test
    void dropWithoutHostilesWhenNotInCombatShouldSendNoAttackStop() {
        World world = World.inMemory();
        Combat combat = new Combat(MeleeTable.alwaysHit(), () -> 0.0);
        GameMap map = world.map(0, 0);
        Sink sink = new Sink();
        Player p = new Player();
        p.guid = 1;
        p.inCombat = false;
        p.victim = 2;
        p.session = new WorldSession(sink, 1);
        p.relocate(0, 0, 0, 0);
        map.add(p);
        Creature wolf = new Creature();
        wolf.guid = 2;
        wolf.applyTemplate(6, "Wolf", 1, 7, 10, 1);
        wolf.relocate(10, 0, 0, 0);
        map.add(wolf);
        CombatLeaveService.dropWithoutHostiles(world, List.of(map), combat);
        assertFalse(p.inCombat);
        assertFalse(sink.ops.contains(Opcodes.SMSG_ATTACKSTOP));
    }

    @Test
    void dropWithoutHostilesWhenNoPlayersShouldNoOp() {
        World world = World.inMemory();
        Combat combat = new Combat(MeleeTable.alwaysHit(), () -> 0.0);
        CombatLeaveService.dropWithoutHostiles(world, List.of(), combat);
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
        }

        @Override
        public void close() {
        }
    }
}
