package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization before Extract Class of DuelComplete / forfeit off World. */
class DuelServiceTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @Test
    void completeWonWhenNoOpponentShouldNoOp() {
        World world = World.inMemory();
        Combat combat = new Combat(MeleeTable.alwaysHit(), () -> 0.0);
        Player loser = new Player();
        loser.name = "Loser";
        DuelService.completeWon(world, combat, loser);
        assertNull(loser.duel.duelOpponent);
    }

    @Test
    void completeWonWhenOpponentPresentShouldSendCompleteAndClearDuel() {
        World world = World.inMemory();
        Combat combat = new Combat(MeleeTable.alwaysHit(), () -> 0.0);
        Sink sink = new Sink();
        WorldSession session = new WorldSession(sink, ACC.id());
        session.injectAccount(ACC);
        Player loser = new Player();
        loser.name = "Loser";
        loser.guid = 1;
        loser.session = session;
        Player winner = new Player();
        winner.name = "Winner";
        winner.guid = 2;
        loser.duel.duelOpponent = winner;
        winner.duel.duelOpponent = loser;
        world.map(0, 0).add(loser);
        world.map(0, 0).add(winner);
        DuelService.completeWon(world, combat, loser);
        assertTrue(sink.ops.contains(Opcodes.SMSG_DUEL_COMPLETE));
        assertTrue(sink.ops.contains(Opcodes.SMSG_DUEL_WINNER));
        assertNull(loser.duel.duelOpponent);
    }

    @Test
    void forfeitWhenSessionPresentShouldClearDuel() {
        World world = World.inMemory();
        Sink sink = login(world);
        Player forfeiter = sink.session.player();
        Player winner = new Player();
        winner.name = "Win";
        winner.guid = forfeiter.guid + 1;
        forfeiter.duel.duelOpponent = winner;
        winner.duel.duelOpponent = forfeiter;
        world.map(forfeiter.mapId, forfeiter.instanceId).add(winner);
        sink.ops.clear();
        DuelService.forfeit(world, forfeiter);
        assertNull(forfeiter.duel.duelOpponent);
        assertTrue(sink.ops.contains(Opcodes.SMSG_DUEL_COMPLETE)
                || sink.ops.contains(Opcodes.SMSG_DUEL_WINNER));
        assertFalse(forfeiter.inCombat && forfeiter.duel.duelOpponent != null);
    }

    private static Sink login(World world) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Dueler", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        org.tbc.common.WowBuffer g = new org.tbc.common.WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
        }

        @Override
        public void close() {
        }
    }
}
