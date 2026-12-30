package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.ai.EventAi;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.TaxiHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellEngine;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A periodic-damage tick that drops a chasing creature to 0 health is a real death:
 * decay timer, MonsterMoveStop, and no later facing spline.
 */
class DotCorpseDeathTest {
    private static final int DOT = 900_701;

    @Test
    void tickWhenDotKillsChasingCreatureShouldStopAndNotFaceLater() {
        World world = World.inMemory();
        List<byte[]> moves = new ArrayList<>();
        PacketSink sink = new PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
                if (opcode == Opcodes.SMSG_MONSTER_MOVE) {
                    moves.add(payload);
                }
            }

            @Override
            public void close() {
            }
        };
        Player watcher = new Player();
        watcher.guid = 7;
        watcher.relocate(0, 0, 0, 0);
        watcher.session = new WorldSession(sink, 1);
        world.map(0, 0).add(watcher);

        Creature c = world.objectMgr.spawnCreature(6, 0, 2, 0, 0, 0, world.scripts);
        c.setHealth(10);
        c.inCombat = true;
        c.victim = watcher.guid;
        c.motion.moveChase(watcher);
        world.map(0, 0).add(c);

        world.spells.catalog.putTemplate(DOT, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE,
                0, 0, 50, 50, 30f,
                0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        c.auras.add(new Unit.Aura(DOT, 10_000, 1, 0, 60_000, 1_000, 1, watcher.guid));

        world.tick(50);

        assertEquals(0, c.health());
        assertTrue(c.corpseExpireAtMs > 0, "DoT death sets the decay timer");
        assertTrue(moves.stream().anyMatch(DotCorpseDeathTest::isStop), "MonsterMoveStop is broadcast");
        float facing = c.o;
        watcher.relocate(8, 4, 0, 0);
        assertNull(c.motion.update(c, 200, world.surfaces()));
        assertEquals(facing, c.o, 0.001f);
    }

    @Test
    void applyWhenScriptDieShouldNotifyTheDeathHook() {
        EventAi ai = new EventAi();
        Creature c = new Creature();
        c.setHealth(10);
        boolean[] called = {false};
        ai.whenKilled(dead -> called[0] = dead == c);
        ai.apply(EventAi.Action.die(), c);
        assertEquals(0, c.health());
        assertTrue(called[0]);
    }

    private static boolean isStop(byte[] payload) {
        return payload != null && payload.length > 0
                && (payload[payload.length - 1] & 0xFF) == TaxiHandler.MONSTER_MOVE_STOP;
    }
}
